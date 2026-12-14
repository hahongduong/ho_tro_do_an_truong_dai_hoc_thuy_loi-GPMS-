package com.example.tlu_gpms_system.features.report.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.file.DocumentFileValidator;
import com.example.tlu_gpms_system.common.utils.pdf_scanner.PlagiarismPrecheckResult;
import com.example.tlu_gpms_system.common.utils.pdf_scanner.PlagiarismReportDto;
import com.example.tlu_gpms_system.common.utils.pdf_scanner.PlagiarismReportExtractorService;
import com.example.tlu_gpms_system.common.utils.pdf_scanner.StudentIdCheckStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.report.dto.response.PlagiarismPrecheckResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisFinalReportResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisProgressReportResponse;
import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReport;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReportHistory;
import com.example.tlu_gpms_system.features.report.entity.ThesisProgressReport;
import com.example.tlu_gpms_system.features.report.mapper.ThesisReportMapping;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportHistoryRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisProgressReportRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class ThesisReportServiceImplTest {

    @Mock
    private ThesisProgressReportRepository thesisProgressReportRepository;
    @Mock
    private ThesisFinalReportRepository thesisFinalReportRepository;
    @Mock
    private ThesisFinalReportHistoryRepository thesisFinalReportHistoryRepository;
    @Spy
    private ThesisReportMapping thesisReportMapping = new ThesisReportMapping() {
    };
    @Mock
    private ThesisTopicService thesisTopicService;
    @Mock
    private AuthenticationService authenticationService;
    @Mock
    private TeacherService teacherService;
    @Mock
    private SemesterService semesterService;
    @Mock
    private DeadlineCheckService deadlineCheckService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private CloudinaryFunction cloudinaryFunction;
    @Mock
    private PlagiarismReportExtractorService plagiarismReportExtractorService;

    @InjectMocks
    private ThesisReportServiceImpl thesisReportService;

    private static final String VALID_PDF_NAME = "64KTPM1_2251172401_NguyenVanAn.pdf";
    private static final String VALID_DOCX_NAME = "64KTPM1_2251172401_NguyenVanAn.docx";
    private static final String VALID_DOC_NAME = "64KTPM1_2251172401_NguyenVanAn.doc";

    private Semester ongoingSemester;
    private Semester completedSemester;
    private Account studentAccount;
    private Student student;
    private Account mainSupervisorAccount;
    private Teacher mainSupervisor;
    private Account coSupervisorAccount;
    private Teacher coSupervisor;
    private Account otherTeacherAccount;
    private Teacher otherTeacher;
    private ThesisTopic stage3Topic;
    private SemesterDeadline openDeadline;
    private SemesterDeadline extendedDeadline;
    private SemesterDeadline completedDeadline;

    @BeforeEach
    void setUp() {
        ongoingSemester = Semester.builder()
                .id(1L)
                .publicId(UUID.randomUUID())
                .name("Học kỳ 1 năm học 2025-2026")
                .status(SemesterStatus.ONGOING)
                .build();

        completedSemester = Semester.builder()
                .id(2L)
                .publicId(UUID.randomUUID())
                .name("Học kỳ 2 năm học 2024-2025")
                .status(SemesterStatus.COMPLETED)
                .build();

        studentAccount = Account.builder()
                .id(10L)
                .email("an.nv@gmail.com")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .status(true)
                .build();

        student = Student.builder()
                .id(100L)
                .publicId(UUID.randomUUID())
                .studentCode("2251172401")
                .batch("K64")
                .className("64KTPM1")
                .account(studentAccount)
                .build();

        mainSupervisorAccount = Account.builder()
                .id(20L)
                .email("tuan.tm@tlu.edu.vn")
                .firstName("Trần Minh")
                .lastName("Tuấn")
                .status(true)
                .build();

        mainSupervisor = Teacher.builder()
                .id(200L)
                .publicId(UUID.randomUUID())
                .teacherCode("GV001")
                .organization("Trường Đại học Thủy lợi")
                .account(mainSupervisorAccount)
                .build();

        coSupervisorAccount = Account.builder()
                .id(21L)
                .email("hoa.lt@tlu.edu.vn")
                .firstName("Lê Thị")
                .lastName("Hoa")
                .status(true)
                .build();

        coSupervisor = Teacher.builder()
                .id(201L)
                .publicId(UUID.randomUUID())
                .teacherCode("GV002")
                .organization("Trường Đại học Thủy lợi")
                .account(coSupervisorAccount)
                .build();

        otherTeacherAccount = Account.builder()
                .id(22L)
                .email("bao.pq@tlu.edu.vn")
                .firstName("Phạm Quốc")
                .lastName("Bảo")
                .status(true)
                .build();

        otherTeacher = Teacher.builder()
                .id(202L)
                .publicId(UUID.randomUUID())
                .teacherCode("GV003")
                .organization("Trường Đại học Thủy lợi")
                .account(otherTeacherAccount)
                .build();

        stage3Topic = ThesisTopic.builder()
                .id(300L)
                .publicId(UUID.randomUUID())
                .name("Hệ thống quản lý đồ án tốt nghiệp")
                .student(student)
                .lecturer(mainSupervisor)
                .coLecturer(coSupervisor)
                .semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        DeadlineTemplate reportTemplate = DeadlineTemplate.builder()
                .id(1L)
                .code("NOP_BAO_CAO_VA_PHIEU_THEO_DOI")
                .name("Nộp báo cáo và phiếu theo dõi tiến độ")
                .build();

        LocalDateTime now = LocalDateTime.now();
        openDeadline = SemesterDeadline.builder()
                .id(400L)
                .semester(ongoingSemester)
                .template(reportTemplate)
                .startDate(now.minusDays(5))
                .endDate(now.plusDays(5))
                .status(DeadlineStatus.IN_PROGRESS)
                .build();

        extendedDeadline = SemesterDeadline.builder()
                .id(401L)
                .semester(ongoingSemester)
                .template(reportTemplate)
                .startDate(now.minusDays(10))
                .endDate(now.plusDays(3))
                .status(DeadlineStatus.EXTENDED)
                .build();

        completedDeadline = SemesterDeadline.builder()
                .id(402L)
                .semester(ongoingSemester)
                .template(reportTemplate)
                .startDate(now.minusDays(15))
                .endDate(now.minusDays(1))
                .status(DeadlineStatus.COMPLETED)
                .build();
    }

    // Tạo file tài liệu hợp lệ hoặc tùy chỉnh dung lượng để kiểm thử giá trị biên
    private MultipartFile createFile(String filename, long sizeBytes) {
        return new SizedMockMultipartFile("file", filename, "application/octet-stream", sizeBytes);
    }

    private ThesisFinalReport buildFinalReport(Long id, ThesisTopic topic, FinalReportStatus status, SemesterDeadline deadline) {
        return ThesisFinalReport.builder()
                .id(id)
                .publicId(UUID.randomUUID())
                .thesisTopic(topic)
                .supervisor(topic.getLecturer())
                .deadline(deadline)
                .finalReportFile("https://res.cloudinary.com/gpms/final-report.pdf")
                .status(status)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build();
    }

    private static final class SizedMockMultipartFile extends MockMultipartFile {
        private final long customSize;

        SizedMockMultipartFile(String name, String originalFilename, String contentType, long customSize) {
            super(name, originalFilename, contentType, customSize == 0 ? new byte[0] : new byte[]{1});
            this.customSize = customSize;
        }

        @Override
        public boolean isEmpty() {
            return customSize == 0;
        }

        @Override
        public long getSize() {
            return customSize;
        }
    }

    // ===== submitProgressReport =====

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC001", method = "submitProgressReport", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of topic \"Hệ thống quản lý đồ án tốt nghiệp\" for student Nguyễn Văn An in Học kỳ 1 năm học 2025-2026; the topic is in progress with approved outline; the report deadline is open; no progress report has been submitted yet",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"  Sinh viên bám sát tiến độ  \"",
            returns = "A new progress report is saved with the uploaded file URL, supervisor Trần Minh Tuấn, and trimmed note \"Sinh viên bám sát tiến độ\"",
            log = "\"GVHD đã nộp phiếu theo dõi tiến độ.\"")
    void UTC001_submitProgressReport_firstTimeValid_saveProgressReportAndNotify() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        String uploadedUrl = "https://res.cloudinary.com/gpms/progress-1.pdf";

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());

        thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "  Sinh viên bám sát tiến độ  ");

        ArgumentCaptor<ThesisProgressReport> captor = ArgumentCaptor.forClass(ThesisProgressReport.class);
        verify(thesisProgressReportRepository).save(captor.capture());
        ThesisProgressReport saved = captor.getValue();
        assertThat(saved.getThesisTopic()).isEqualTo(stage3Topic);
        assertThat(saved.getSupervisor()).isEqualTo(mainSupervisor);
        assertThat(saved.getProgressFile()).isEqualTo(uploadedUrl);
        assertThat(saved.getSupervisorNote()).isEqualTo("Sinh viên bám sát tiến độ");
        assertThat(saved.getSubmittedAt()).isNotNull();

        verify(notificationService).pushNotification(
                eq("GVHD đã nộp phiếu theo dõi tiến độ."),
                eq(studentAccount)
        );
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC002", method = "submitProgressReport", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn already submitted a progress report for topic \"Hệ thống quản lý đồ án tốt nghiệp\"; the report deadline is in the extended grading period",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "supervisorNote = \"   \"",
            returns = "The existing progress report is updated with the new file URL and empty supervisor note",
            log = "\"GVHD đã nộp phiếu theo dõi tiến độ.\"")
    void UTC002_submitProgressReport_existingReportInExtendedPeriod_updateExistingAndClearBlankNote() {
        MultipartFile file = createFile(VALID_PDF_NAME, 2048L);
        String newUrl = "https://res.cloudinary.com/gpms/progress-2.pdf";
        ThesisProgressReport existing = ThesisProgressReport.builder()
                .id(600L)
                .thesisTopic(stage3Topic)
                .supervisor(mainSupervisor)
                .progressFile("https://res.cloudinary.com/gpms/old-progress.pdf")
                .supervisorNote("Ghi chú cũ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(newUrl);
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.of(existing));

        thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "   ");

        ArgumentCaptor<ThesisProgressReport> captor = ArgumentCaptor.forClass(ThesisProgressReport.class);
        verify(thesisProgressReportRepository).save(captor.capture());
        ThesisProgressReport saved = captor.getValue();
        assertThat(saved.getId()).isEqualTo(600L);
        assertThat(saved.getProgressFile()).isEqualTo(newUrl);
        assertThat(saved.getSupervisorNote()).isNull();
        assertThat(saved.getSubmittedAt()).isNotNull();

        verify(notificationService).pushNotification(
                eq("GVHD đã nộp phiếu theo dõi tiến độ."),
                eq(studentAccount)
        );
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC003", method = "submitProgressReport", type = Type.BOUNDARY,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of topic \"Hệ thống quản lý đồ án tốt nghiệp\"; the topic is in progress with approved outline and the report deadline is open",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = DOCX file \"64KTPM1_2251172401_NguyenVanAn.docx\" (10485759 bytes, 1 byte under 10 MB)\n" +
                    "supervisorNote = null",
            returns = "The DOCX progress report at maximum allowed size is saved without note",
            log = "\"GVHD đã nộp phiếu theo dõi tiến độ.\"")
    void UTC003_submitProgressReport_maxAllowedFileSizeDocx_saveProgressReport() {
        MultipartFile file = createFile(VALID_DOCX_NAME, DocumentFileValidator.MAX_DOCUMENT_FILE_SIZE_BYTES - 1);
        String uploadedUrl = "https://res.cloudinary.com/gpms/progress-max.docx";

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());

        thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, null);

        ArgumentCaptor<ThesisProgressReport> captor = ArgumentCaptor.forClass(ThesisProgressReport.class);
        verify(thesisProgressReportRepository).save(captor.capture());
        assertThat(captor.getValue().getProgressFile()).isEqualTo(uploadedUrl);
        assertThat(captor.getValue().getSupervisorNote()).isNull();
        verify(notificationService).pushNotification(
                eq("GVHD đã nộp phiếu theo dõi tiến độ."),
                eq(studentAccount)
        );
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC004", method = "submitProgressReport", type = Type.ABNORMAL,
            input = "topicPublicId = null\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Không tìm thấy đề tài đồ án")
    void UTC004_submitProgressReport_nullTopicPublicId_throwAppException() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(null, file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy đề tài đồ án")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_TOPIC_NOT_FOUND);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction, notificationService);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC005", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "The logged-in account of Trần Minh Tuấn is locked/inactive",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Tài khoản của bạn đang bị khóa hoặc ngưng hoạt động")
    void UTC005_submitProgressReport_inactiveAccount_throwForbidden() {
        mainSupervisorAccount.setStatus(false);
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản của bạn đang bị khóa hoặc ngưng hoạt động")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC006", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "The logged-in account an.nv@gmail.com does not belong to any lecturer profile",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Tài khoản hiện tại không phải là giảng viên")
    void UTC006_submitProgressReport_accountNotTeacher_throwForbidden() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(teacherService.findTeacherByEmail(studentAccount.getEmail())).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản hiện tại không phải là giảng viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC007", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn is logged in; no thesis topic exists for the requested identifier",
            input = "topicPublicId = non-existent topic identifier\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Không tìm thấy đề tài đồ án")
    void UTC007_submitProgressReport_topicNotFound_throwAppException() {
        UUID missingTopicId = UUID.randomUUID();
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(missingTopicId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(missingTopicId, file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy đề tài đồ án")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_TOPIC_NOT_FOUND);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC008", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Thị Hoa is only the co-supervisor of topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền nộp phiếu theo dõi tiến độ")
    void UTC008_submitProgressReport_coSupervisorOnly_throwForbidden() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(coSupervisorAccount);
        given(teacherService.findTeacherByEmail(coSupervisorAccount.getEmail())).willReturn(Optional.of(coSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền nộp phiếu theo dõi tiến độ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC009", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Lecturer Phạm Quốc Bảo is not the main supervisor of topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Bạn không phải giảng viên hướng dẫn chính của đề tài này")
    void UTC009_submitProgressReport_otherTeacher_throwForbidden() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(otherTeacherAccount);
        given(teacherService.findTeacherByEmail(otherTeacherAccount.getEmail())).willReturn(Optional.of(otherTeacher));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không phải giảng viên hướng dẫn chính của đề tài này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC010", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" has been disqualified",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Đề tài không ở trạng thái đang thực hiện")
    void UTC010_submitProgressReport_topicDisqualified_throwAppException() {
        stage3Topic.setStatus(TopicStatus.DISQUALIFIED);
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài không ở trạng thái đang thực hiện")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NOT_IN_PROGRESS);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC011", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" belongs to Học kỳ 2 năm học 2024-2025 which has already completed",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Học kỳ không còn trong thời gian nộp phiếu theo dõi tiến độ")
    void UTC011_submitProgressReport_semesterCompleted_throwForbidden() {
        stage3Topic.setSemester(completedSemester);
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Học kỳ không còn trong thời gian nộp phiếu theo dõi tiến độ")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC012", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" is still at topic confirmed stage and its outline has not been approved yet",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo")
    void UTC012_submitProgressReport_stageNotOutlineApproved_throwAppException() {
        stage3Topic.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_STAGE_INVALID);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC013", method = "submitProgressReport", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has not configured a report submission deadline (no time limit); lecturer Trần Minh Tuấn is the main supervisor of the in-progress topic with approved outline",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            returns = "The submission is accepted without a time limit: a new progress report is saved with the uploaded file URL and note \"Đạt tiến độ\"",
            log = "\"GVHD đã nộp phiếu theo dõi tiến độ.\"")
    void UTC013_submitProgressReport_deadlineNotConfigured_saveProgressReportWithoutTimeLimit() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        String uploadedUrl = "https://res.cloudinary.com/gpms/progress-1.pdf";
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.empty());
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());

        thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "Đạt tiến độ");

        ArgumentCaptor<ThesisProgressReport> captor = ArgumentCaptor.forClass(ThesisProgressReport.class);
        verify(thesisProgressReportRepository).save(captor.capture());
        ThesisProgressReport saved = captor.getValue();
        assertThat(saved.getProgressFile()).isEqualTo(uploadedUrl);
        assertThat(saved.getSupervisorNote()).isEqualTo("Đạt tiến độ");
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC014", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "The report and progress form deadline for Học kỳ 1 năm học 2025-2026 has already ended",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc")
    void UTC014_submitProgressReport_deadlineClosed_throwAppException() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(completedDeadline));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), file, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PROGRESS_REPORT_DEADLINE_CLOSED);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC015", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of an active topic with an open report deadline",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = empty file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (0 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "File tải lên không được để trống")
    void UTC015_submitProgressReport_emptyFile_throwAppException() {
        MultipartFile emptyFile = createFile(VALID_PDF_NAME, 0L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), emptyFile, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên không được để trống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_EMPTY);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC016", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of an active topic with an open report deadline",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = Excel file \"64KTPM1_2251172401_NguyenVanAn.xlsx\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
    void UTC016_submitProgressReport_invalidFileFormat_throwAppException() {
        MultipartFile xlsxFile = createFile("64KTPM1_2251172401_NguyenVanAn.xlsx", 1024L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), xlsxFile, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_INVALID_FORMAT);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC017", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of an active topic with an open report deadline",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (10485760 bytes, exactly 10 MB)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "File tải lên phải nhỏ hơn 10MB")
    void UTC017_submitProgressReport_fileTooLargeAt10Mb_throwAppException() {
        MultipartFile largeFile = createFile(VALID_PDF_NAME, DocumentFileValidator.MAX_DOCUMENT_FILE_SIZE_BYTES);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), largeFile, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên phải nhỏ hơn 10MB")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_TOO_LARGE);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)
    @Test
    @UnitTestCase(id = "UTC018", method = "submitProgressReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of an active topic with an open report deadline",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"\n" +
                    "file = PDF file \"PhieuTheoDoi.pdf\" (1024 bytes)\n" +
                    "supervisorNote = \"Đạt tiến độ\"",
            exception = "Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)")
    void UTC018_submitProgressReport_invalidFileNameFormat_throwAppException() {
        MultipartFile invalidNameFile = createFile("PhieuTheoDoi.pdf", 1024L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), invalidNameFile, "Đạt tiến độ"))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DOCUMENT_FILE_NAME_INVALID);

        verifyNoInteractions(thesisProgressReportRepository, cloudinaryFunction);
    }

    // ===== submitFinalReport =====

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC019", method = "submitFinalReport", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An has an active topic \"Hệ thống quản lý đồ án tốt nghiệp\" with approved outline in Học kỳ 1 năm học 2025-2026; report submission deadline is open; no final report has been submitted yet",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)",
            returns = "A new final report and a new submission history entry are saved with PENDING status and uploaded file URL",
            log = "\"Sinh viên Nguyễn Văn An đã nộp báo cáo hoàn thiện (Final Report).\"")
    void UTC019_submitFinalReport_firstSubmissionValid_createReportHistoryAndNotify() {
        MultipartFile file = createFile(VALID_PDF_NAME, 2048L);
        String uploadedUrl = "https://res.cloudinary.com/gpms/final-v1.pdf";

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);
        given(thesisFinalReportRepository.save(any(ThesisFinalReport.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        thesisReportService.submitFinalReport(file);

        ArgumentCaptor<ThesisFinalReport> reportCaptor = ArgumentCaptor.forClass(ThesisFinalReport.class);
        verify(thesisFinalReportRepository).save(reportCaptor.capture());
        ThesisFinalReport savedReport = reportCaptor.getValue();
        assertThat(savedReport.getThesisTopic()).isEqualTo(stage3Topic);
        assertThat(savedReport.getSupervisor()).isEqualTo(mainSupervisor);
        assertThat(savedReport.getDeadline()).isEqualTo(openDeadline);
        assertThat(savedReport.getFinalReportFile()).isEqualTo(uploadedUrl);
        assertThat(savedReport.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(savedReport.getSubmittedAt()).isNotNull();

        ArgumentCaptor<ThesisFinalReportHistory> historyCaptor = ArgumentCaptor.forClass(ThesisFinalReportHistory.class);
        verify(thesisFinalReportHistoryRepository).save(historyCaptor.capture());
        ThesisFinalReportHistory savedHistory = historyCaptor.getValue();
        assertThat(savedHistory.getFinalReport()).isEqualTo(savedReport);
        assertThat(savedHistory.getFinalHistoryFile()).isEqualTo(uploadedUrl);
        assertThat(savedHistory.getStatus()).isEqualTo(FinalReportStatus.PENDING);

        verify(notificationService).pushNotification(
                eq("Sinh viên Nguyễn Văn An đã nộp báo cáo hoàn thiện (Final Report)."),
                eq(mainSupervisorAccount)
        );
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC020", method = "submitFinalReport", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An already has a PENDING final report and a matching PENDING history entry in Học kỳ 1 năm học 2025-2026; report submission deadline is open",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (4096 bytes)",
            returns = "The final report and the existing PENDING history entry are overwritten with the new file URL instead of creating a duplicate history entry",
            log = "\"Sinh viên Nguyễn Văn An đã nộp báo cáo hoàn thiện (Final Report).\"")
    void UTC020_submitFinalReport_resubmitWhilePending_updateExistingPendingHistory() {
        MultipartFile file = createFile(VALID_PDF_NAME, 4096L);
        String newUrl = "https://res.cloudinary.com/gpms/final-v2.pdf";
        ThesisFinalReport existingReport = buildFinalReport(500L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        ThesisFinalReportHistory pendingHistory = ThesisFinalReportHistory.builder()
                .id(700L)
                .finalReport(existingReport)
                .finalHistoryFile("https://res.cloudinary.com/gpms/final-v1.pdf")
                .status(FinalReportStatus.PENDING)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.of(existingReport));
        given(cloudinaryFunction.uploadFile(file)).willReturn(newUrl);
        given(thesisFinalReportRepository.save(existingReport)).willReturn(existingReport);
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                500L, FinalReportStatus.PENDING)).willReturn(Optional.of(pendingHistory));

        thesisReportService.submitFinalReport(file);

        assertThat(existingReport.getFinalReportFile()).isEqualTo(newUrl);
        assertThat(existingReport.getStatus()).isEqualTo(FinalReportStatus.PENDING);

        ArgumentCaptor<ThesisFinalReportHistory> historyCaptor = ArgumentCaptor.forClass(ThesisFinalReportHistory.class);
        verify(thesisFinalReportHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getId()).isEqualTo(700L);
        assertThat(historyCaptor.getValue().getFinalHistoryFile()).isEqualTo(newUrl);
        assertThat(historyCaptor.getValue().getSubmittedAt()).isNotNull();

        verify(notificationService).pushNotification(
                eq("Sinh viên Nguyễn Văn An đã nộp báo cáo hoàn thiện (Final Report)."),
                eq(mainSupervisorAccount)
        );
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC021", method = "submitFinalReport", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An has a final report in REQUEST_CHANGES status with previous plagiarism rate 28.0% and supervisor feedback; report submission deadline is open",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (3072 bytes)",
            returns = "Previous review data on the final report is cleared, status returns to PENDING with the new file URL, and a new PENDING history entry is created",
            log = "\"Sinh viên Nguyễn Văn An đã nộp báo cáo hoàn thiện (Final Report).\"")
    void UTC021_submitFinalReport_resubmitAfterRequestChanges_resetOldReviewAndCreateNewHistory() {
        MultipartFile file = createFile(VALID_PDF_NAME, 3072L);
        String newUrl = "https://res.cloudinary.com/gpms/final-revised.pdf";
        ThesisFinalReport existingReport = buildFinalReport(501L, stage3Topic, FinalReportStatus.REQUEST_CHANGES, openDeadline);
        existingReport.setPlagiarismRate(28.0);
        existingReport.setPlagiarismFile("https://res.cloudinary.com/gpms/old-plagiarism.pdf");
        existingReport.setSupervisorFeedback("Cần bổ sung chương thực nghiệm");
        existingReport.setReviewedAt(LocalDateTime.now().minusDays(1));

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.of(existingReport));
        given(cloudinaryFunction.uploadFile(file)).willReturn(newUrl);
        given(thesisFinalReportRepository.save(existingReport)).willReturn(existingReport);

        thesisReportService.submitFinalReport(file);

        assertThat(existingReport.getFinalReportFile()).isEqualTo(newUrl);
        assertThat(existingReport.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(existingReport.getPlagiarismRate()).isNull();
        assertThat(existingReport.getPlagiarismFile()).isNull();
        assertThat(existingReport.getSupervisorFeedback()).isNull();
        assertThat(existingReport.getReviewedAt()).isNull();

        ArgumentCaptor<ThesisFinalReportHistory> historyCaptor = ArgumentCaptor.forClass(ThesisFinalReportHistory.class);
        verify(thesisFinalReportHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getId()).isNull();
        assertThat(historyCaptor.getValue().getFinalHistoryFile()).isEqualTo(newUrl);
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(FinalReportStatus.PENDING);

        verify(notificationService).pushNotification(
                eq("Sinh viên Nguyễn Văn An đã nộp báo cáo hoàn thiện (Final Report)."),
                eq(mainSupervisorAccount)
        );
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC022", method = "submitFinalReport", type = Type.BOUNDARY,
            precondition = "Student Nguyễn Văn An has a PENDING final report without an existing PENDING history entry; report submission deadline is open",
            input = "file = DOC file \"64KTPM1_2251172401_NguyenVanAn.doc\" (10485759 bytes, 1 byte under 10 MB)",
            returns = "The DOC file at maximum allowed size updates the final report and creates a new PENDING history entry",
            log = "\"Sinh viên Nguyễn Văn An đã nộp báo cáo hoàn thiện (Final Report).\"")
    void UTC022_submitFinalReport_maxAllowedDocFileWithoutPendingHistory_saveAndCreateHistory() {
        MultipartFile file = createFile(VALID_DOC_NAME, DocumentFileValidator.MAX_DOCUMENT_FILE_SIZE_BYTES - 1);
        String uploadedUrl = "https://res.cloudinary.com/gpms/final-max.doc";
        ThesisFinalReport existingReport = buildFinalReport(502L, stage3Topic, FinalReportStatus.PENDING, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.of(existingReport));
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);
        given(thesisFinalReportRepository.save(existingReport)).willReturn(existingReport);
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                502L, FinalReportStatus.PENDING)).willReturn(Optional.empty());

        thesisReportService.submitFinalReport(file);

        assertThat(existingReport.getFinalReportFile()).isEqualTo(uploadedUrl);
        ArgumentCaptor<ThesisFinalReportHistory> historyCaptor = ArgumentCaptor.forClass(ThesisFinalReportHistory.class);
        verify(thesisFinalReportHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getFinalHistoryFile()).isEqualTo(uploadedUrl);
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(FinalReportStatus.PENDING);
        verify(notificationService).pushNotification(
                eq("Sinh viên Nguyễn Văn An đã nộp báo cáo hoàn thiện (Final Report)."),
                eq(mainSupervisorAccount)
        );
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC023", method = "submitFinalReport", type = Type.ABNORMAL,
            input = "file = null",
            exception = "File tải lên không được để trống")
    void UTC023_submitFinalReport_nullFile_throwAppException() {
        assertThatThrownBy(() -> thesisReportService.submitFinalReport(null))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên không được để trống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_EMPTY);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction, notificationService);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC024", method = "submitFinalReport", type = Type.ABNORMAL,
            input = "file = ZIP file \"64KTPM1_2251172401_NguyenVanAn.zip\" (1024 bytes)",
            exception = "File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
    void UTC024_submitFinalReport_invalidExtension_throwAppException() {
        MultipartFile zipFile = createFile("64KTPM1_2251172401_NguyenVanAn.zip", 1024L);

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(zipFile))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_INVALID_FORMAT);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC025", method = "submitFinalReport", type = Type.ABNORMAL,
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (10485760 bytes, exactly 10 MB)",
            exception = "File tải lên phải nhỏ hơn 10MB")
    void UTC025_submitFinalReport_fileTooLarge_throwAppException() {
        MultipartFile largeFile = createFile(VALID_PDF_NAME, DocumentFileValidator.MAX_DOCUMENT_FILE_SIZE_BYTES);

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(largeFile))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên phải nhỏ hơn 10MB")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_TOO_LARGE);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC026", method = "submitFinalReport", type = Type.ABNORMAL,
            input = "file = PDF file \"64KTPM1_2251172401.pdf\" (1024 bytes)",
            exception = "Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)")
    void UTC026_submitFinalReport_invalidFileNameMissingPart_throwAppException() {
        MultipartFile badNameFile = createFile("64KTPM1_2251172401.pdf", 1024L);

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(badNameFile))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DOCUMENT_FILE_NAME_INVALID);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC027", method = "submitFinalReport", type = Type.ABNORMAL,
            precondition = "No authenticated user account can be resolved from the current session",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)",
            exception = "Không xác định được tài khoản đăng nhập")
    void UTC027_submitFinalReport_unauthenticatedAccount_throwUnauthorized() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(null);

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Không xác định được tài khoản đăng nhập")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC028", method = "submitFinalReport", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An is logged in; no semester is currently ongoing",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC028_submitFinalReport_noOngoingSemester_throwAppException() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of());

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC029", method = "submitFinalReport", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An is logged in; two semesters are configured as ongoing at the same time",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)",
            exception = "Có nhiều hơn một học kỳ đang diễn ra")
    void UTC029_submitFinalReport_multipleOngoingSemesters_throwAppException() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        Semester anotherOngoing = Semester.builder().id(99L).name("Học kỳ phụ").status(SemesterStatus.ONGOING).build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester, anotherOngoing));

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Có nhiều hơn một học kỳ đang diễn ra")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_CONFIG_INVALID);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC030", method = "submitFinalReport", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An is not enrolled in any thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)",
            exception = "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
    void UTC030_submitFinalReport_studentNotInSemester_throwForbidden() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC031", method = "submitFinalReport", type = Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" of student Nguyễn Văn An has been disqualified",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)",
            exception = "Đề tài không ở trạng thái đang thực hiện")
    void UTC031_submitFinalReport_topicNotInProgress_throwAppException() {
        stage3Topic.setStatus(TopicStatus.DISQUALIFIED);
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài không ở trạng thái đang thực hiện")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NOT_IN_PROGRESS);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC032", method = "submitFinalReport", type = Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" of student Nguyễn Văn An has not had its outline approved yet",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)",
            exception = "Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo")
    void UTC032_submitFinalReport_stageBelowOutlineApproved_throwAppException() {
        stage3Topic.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_STAGE_INVALID);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC033", method = "submitFinalReport", type = Type.ABNORMAL,
            precondition = "Final report of student Nguyễn Văn An has already been APPROVED",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)",
            exception = "Báo cáo đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại")
    void UTC033_submitFinalReport_alreadyApproved_throwAppException() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        ThesisFinalReport approvedReport = buildFinalReport(503L, stage3Topic, FinalReportStatus.APPROVED, openDeadline);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.of(approvedReport));

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Báo cáo đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_ALREADY_FINALIZED);

        verify(thesisFinalReportRepository, never()).save(any());
        verifyNoInteractions(cloudinaryFunction);
    }

    // submitFinalReport(MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC034", method = "submitFinalReport", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An has an eligible topic in Học kỳ 1 năm học 2025-2026; the report deadline is in the EXTENDED grading period (closed for student submission)",
            input = "file = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (1024 bytes)",
            exception = "Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc")
    void UTC034_submitFinalReport_deadlineExtendedForGradingOnly_throwAppException() {
        MultipartFile file = createFile(VALID_PDF_NAME, 1024L);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(file))
                .isInstanceOf(AppException.class)
                .hasMessage("Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED);

        verify(thesisFinalReportRepository, never()).save(any());
        verifyNoInteractions(cloudinaryFunction);
    }

    // ===== reviewFinalReport =====

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC035", method = "reviewFinalReport", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor and has already submitted the progress report for student Nguyễn Văn An (code 2251172401); the final report is PENDING during the open submission period; the plagiarism PDF matches 18.5% and student code 2251172401",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 18.5\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"  Trình bày tốt  \"",
            returns = "The final report and latest PENDING history are updated to APPROVED with plagiarism rate 18.5%, uploaded plagiarism PDF URL, and trimmed feedback \"Trình bày tốt\"; the topic advances to report approved stage",
            log = "\"Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 18.50%. Nhận xét: Trình bày tốt\"")
    void UTC035_reviewFinalReport_approveValid_updateReportHistoryTopicAndNotify() throws IOException {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        String plagiarismUrl = "https://res.cloudinary.com/gpms/plagiarism-18-5.pdf";
        ThesisFinalReport report = buildFinalReport(510L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        ThesisFinalReportHistory pendingHistory = ThesisFinalReportHistory.builder()
                .id(710L)
                .finalReport(report)
                .finalHistoryFile(report.getFinalReportFile())
                .status(FinalReportStatus.PENDING)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(plagiarismReportExtractorService.verifyAndValidateStrict(plagiarismFile, 18.5, "2251172401"))
                .willReturn(new PlagiarismReportDto("64KTPM1_2251172401_NguyenVanAn", "2251172401", 18.5, "80/80", List.of(), "PDFBOX_REGEX"));
        given(cloudinaryFunction.uploadFile(plagiarismFile)).willReturn(plagiarismUrl);
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                510L, FinalReportStatus.PENDING)).willReturn(Optional.of(pendingHistory));

        thesisReportService.reviewFinalReport(
                report.getPublicId(), 18.5, plagiarismFile, FinalReportStatus.APPROVED, "  Trình bày tốt  ");

        verify(plagiarismReportExtractorService).verifyAndValidateStrict(eq(plagiarismFile), eq(18.5), eq("2251172401"));
        verify(thesisFinalReportHistoryRepository).save(pendingHistory);
        assertThat(pendingHistory.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(pendingHistory.getPlagiarismRate()).isEqualTo(18.5);
        assertThat(pendingHistory.getPlagiarismHistoryFile()).isEqualTo(plagiarismUrl);
        assertThat(pendingHistory.getSupervisorFeedback()).isEqualTo("Trình bày tốt");
        assertThat(pendingHistory.getReviewedAt()).isNotNull();

        verify(thesisFinalReportRepository).save(report);
        assertThat(report.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(report.getPlagiarismRate()).isEqualTo(18.5);
        assertThat(report.getPlagiarismFile()).isEqualTo(plagiarismUrl);
        assertThat(report.getSupervisorFeedback()).isEqualTo("Trình bày tốt");

        verify(thesisTopicService).save(stage3Topic);
        assertThat(stage3Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);

        verify(notificationService).pushNotification(
                eq("Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 18.50%. Nhận xét: Trình bày tốt"),
                eq(studentAccount)
        );
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC036", method = "reviewFinalReport", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor and has already submitted the progress report for student Nguyễn Văn An; the final report is PENDING during the open submission period; the plagiarism PDF matches 32.0% and student code 2251172401",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 32.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = REQUEST_CHANGES\n" +
                    "feedback = \"   \"",
            returns = "The final report and latest PENDING history are updated to REQUEST_CHANGES with plagiarism rate 32.0% and no feedback; the topic stage remains unchanged",
            log = "\"Báo cáo Final của bạn cần chỉnh sửa theo góp ý của GVHD. Vui lòng sửa và nộp lại trước hạn. Tỷ lệ đạo văn: 32.00%.\"")
    void UTC036_reviewFinalReport_requestChangesBlankFeedback_updateReportKeepTopicStageAndNotify() throws IOException {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        String plagiarismUrl = "https://res.cloudinary.com/gpms/plagiarism-32.pdf";
        ThesisFinalReport report = buildFinalReport(511L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        ThesisFinalReportHistory pendingHistory = ThesisFinalReportHistory.builder()
                .id(711L)
                .finalReport(report)
                .finalHistoryFile(report.getFinalReportFile())
                .status(FinalReportStatus.PENDING)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(plagiarismReportExtractorService.verifyAndValidateStrict(plagiarismFile, 32.0, "2251172401"))
                .willReturn(new PlagiarismReportDto("64KTPM1_2251172401_NguyenVanAn", "2251172401", 32.0, "80/80", List.of(), "PDFBOX_REGEX"));
        given(cloudinaryFunction.uploadFile(plagiarismFile)).willReturn(plagiarismUrl);
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                511L, FinalReportStatus.PENDING)).willReturn(Optional.of(pendingHistory));

        thesisReportService.reviewFinalReport(
                report.getPublicId(), 32.0, plagiarismFile, FinalReportStatus.REQUEST_CHANGES, "   ");

        verify(thesisFinalReportHistoryRepository).save(pendingHistory);
        assertThat(pendingHistory.getStatus()).isEqualTo(FinalReportStatus.REQUEST_CHANGES);
        assertThat(pendingHistory.getSupervisorFeedback()).isNull();

        verify(thesisFinalReportRepository).save(report);
        assertThat(report.getStatus()).isEqualTo(FinalReportStatus.REQUEST_CHANGES);
        assertThat(report.getSupervisorFeedback()).isNull();

        verify(thesisTopicService, never()).save(any());
        assertThat(stage3Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);

        verify(notificationService).pushNotification(
                eq("Báo cáo Final của bạn cần chỉnh sửa theo góp ý của GVHD. Vui lòng sửa và nộp lại trước hạn. Tỷ lệ đạo văn: 32.00%."),
                eq(studentAccount)
        );
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC037", method = "reviewFinalReport", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor and has already submitted the progress report for student Nguyễn Văn An; the final report is PENDING during the EXTENDED grading period; the plagiarism PDF matches 40.0% and student code 2251172401",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 40.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = REJECTED\n" +
                    "feedback = \"Đạo văn vượt ngưỡng\"",
            returns = "The final report and latest PENDING history are updated to REJECTED; the topic is marked DISQUALIFIED with reason \"Không hoàn thành phê duyệt báo cáo đúng hạn\"",
            log = "\"Báo cáo Final của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này. Tỷ lệ đạo văn: 40.00%. Nhận xét: Đạo văn vượt ngưỡng\"")
    void UTC037_reviewFinalReport_rejectInExtendedPeriod_disqualifyTopicAndNotify() throws IOException {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        String plagiarismUrl = "https://res.cloudinary.com/gpms/plagiarism-40.pdf";
        ThesisFinalReport report = buildFinalReport(512L, stage3Topic, FinalReportStatus.PENDING, extendedDeadline);
        ThesisFinalReportHistory pendingHistory = ThesisFinalReportHistory.builder()
                .id(712L)
                .finalReport(report)
                .finalHistoryFile(report.getFinalReportFile())
                .status(FinalReportStatus.PENDING)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(plagiarismReportExtractorService.verifyAndValidateStrict(plagiarismFile, 40.0, "2251172401"))
                .willReturn(new PlagiarismReportDto("64KTPM1_2251172401_NguyenVanAn", "2251172401", 40.0, "80/80", List.of(), "PDFBOX_REGEX"));
        given(cloudinaryFunction.uploadFile(plagiarismFile)).willReturn(plagiarismUrl);
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                512L, FinalReportStatus.PENDING)).willReturn(Optional.of(pendingHistory));

        thesisReportService.reviewFinalReport(
                report.getPublicId(), 40.0, plagiarismFile, FinalReportStatus.REJECTED, "Đạo văn vượt ngưỡng");

        verify(thesisFinalReportHistoryRepository).save(pendingHistory);
        assertThat(pendingHistory.getStatus()).isEqualTo(FinalReportStatus.REJECTED);

        verify(thesisFinalReportRepository).save(report);
        assertThat(report.getStatus()).isEqualTo(FinalReportStatus.REJECTED);

        verify(thesisTopicService).save(stage3Topic);
        assertThat(stage3Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(stage3Topic.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt báo cáo đúng hạn");

        verify(notificationService).pushNotification(
                eq("Báo cáo Final của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này. Tỷ lệ đạo văn: 40.00%. Nhận xét: Đạo văn vượt ngưỡng"),
                eq(studentAccount)
        );
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC038", method = "reviewFinalReport", type = Type.BOUNDARY,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor and has submitted the progress report; the final report is PENDING during the open submission period; the plagiarism PDF matches 35.0% and student code 2251172401",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 35.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = null",
            returns = "Approval succeeds at the exact 35.0% upper plagiarism threshold and advances the topic to report approved stage",
            log = "\"Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 35.00%.\"")
    void UTC038_reviewFinalReport_approveAtExact35PercentBoundary_succeed() throws IOException {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        String plagiarismUrl = "https://res.cloudinary.com/gpms/plagiarism-35.pdf";
        ThesisFinalReport report = buildFinalReport(513L, stage3Topic, FinalReportStatus.PENDING, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(plagiarismReportExtractorService.verifyAndValidateStrict(plagiarismFile, 35.0, "2251172401"))
                .willReturn(new PlagiarismReportDto("64KTPM1_2251172401_NguyenVanAn", "2251172401", 35.0, "80/80", List.of(), "PDFBOX_REGEX"));
        given(cloudinaryFunction.uploadFile(plagiarismFile)).willReturn(plagiarismUrl);
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                513L, FinalReportStatus.PENDING)).willReturn(Optional.empty());

        thesisReportService.reviewFinalReport(
                report.getPublicId(), 35.0, plagiarismFile, FinalReportStatus.APPROVED, null);

        verify(thesisFinalReportRepository).save(report);
        assertThat(report.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(report.getPlagiarismRate()).isEqualTo(35.0);
        verify(thesisTopicService).save(stage3Topic);
        assertThat(stage3Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
        verify(notificationService).pushNotification(
                eq("Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 35.00%."),
                eq(studentAccount)
        );
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC039", method = "reviewFinalReport", type = Type.BOUNDARY,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor and has submitted the progress report; the final report is PENDING during the open submission period; the plagiarism PDF matches 0.0% and student code 2251172401",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 0.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Xuất sắc\"",
            returns = "Approval succeeds at the exact 0.0% lower plagiarism threshold and advances the topic to report approved stage",
            log = "\"Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 0.00%. Nhận xét: Xuất sắc\"")
    void UTC039_reviewFinalReport_approveAtExact0PercentBoundary_succeed() throws IOException {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        String plagiarismUrl = "https://res.cloudinary.com/gpms/plagiarism-0.pdf";
        ThesisFinalReport report = buildFinalReport(514L, stage3Topic, FinalReportStatus.PENDING, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(plagiarismReportExtractorService.verifyAndValidateStrict(plagiarismFile, 0.0, "2251172401"))
                .willReturn(new PlagiarismReportDto("64KTPM1_2251172401_NguyenVanAn", "2251172401", 0.0, "80/80", List.of(), "PDFBOX_REGEX"));
        given(cloudinaryFunction.uploadFile(plagiarismFile)).willReturn(plagiarismUrl);
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                514L, FinalReportStatus.PENDING)).willReturn(Optional.empty());

        thesisReportService.reviewFinalReport(
                report.getPublicId(), 0.0, plagiarismFile, FinalReportStatus.APPROVED, "Xuất sắc");

        verify(thesisFinalReportRepository).save(report);
        assertThat(report.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(report.getPlagiarismRate()).isEqualTo(0.0);
        verify(thesisTopicService).save(stage3Topic);
        assertThat(stage3Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
        verify(notificationService).pushNotification(
                eq("Báo cáo Final của bạn đã được GVHD phê duyệt ĐẠT. Tỷ lệ đạo văn: 0.00%. Nhận xét: Xuất sắc"),
                eq(studentAccount)
        );
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC040", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 15.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = null\n" +
                    "feedback = \"Đạt\"",
            exception = "Vui lòng chọn kết quả thẩm định báo cáo")
    void UTC040_reviewFinalReport_nullDecision_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                UUID.randomUUID(), 15.0, plagiarismFile, null, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Vui lòng chọn kết quả thẩm định báo cáo")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_DECISION_NULL);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC041", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = null\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Vui lòng nhập tỷ lệ đạo văn")
    void UTC041_reviewFinalReport_nullPlagiarismRate_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                UUID.randomUUID(), null, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Vui lòng nhập tỷ lệ đạo văn")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_RATE_REQUIRED);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC042", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = -0.1\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%")
    void UTC042_reviewFinalReport_negativePlagiarismRate_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                UUID.randomUUID(), -0.1, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_RATE_INVALID);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC043", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 100.1\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = REQUEST_CHANGES\n" +
                    "feedback = \"Sửa lại\"",
            exception = "Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%")
    void UTC043_reviewFinalReport_plagiarismRateOver100_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                UUID.randomUUID(), 100.1, plagiarismFile, FinalReportStatus.REQUEST_CHANGES, "Sửa lại"))
                .isInstanceOf(AppException.class)
                .hasMessage("Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_RATE_INVALID);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC044", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 35.01\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Tỷ lệ trùng lặp trong báo cáo vượt quá ngưỡng cho phép (tối đa 35%). Đồ án không đủ điều kiện duyệt!")
    void UTC044_reviewFinalReport_approveWithPlagiarismRateAbove35_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                UUID.randomUUID(), 35.01, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Tỷ lệ trùng lặp trong báo cáo vượt quá ngưỡng cho phép (tối đa 35%). Đồ án không đủ điều kiện duyệt!")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_RATE_EXCEEDED);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC045", method = "reviewFinalReport", type = Type.ABNORMAL,
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 20.0\n" +
                    "plagiarismFile = TXT file \"64KTPM1_2251172401_NguyenVanAn.txt\" (1024 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
    void UTC045_reviewFinalReport_invalidPlagiarismFileFormat_throwAppException() {
        MultipartFile txtFile = createFile("64KTPM1_2251172401_NguyenVanAn.txt", 1024L);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                UUID.randomUUID(), 20.0, txtFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_INVALID_FORMAT);

        verifyNoInteractions(thesisFinalReportRepository, cloudinaryFunction);
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC046", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn is logged in; no final report exists for the requested identifier",
            input = "finalReportPublicId = non-existent final report identifier\n" +
                    "plagiarismRate = 20.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Không tìm thấy báo cáo Final của đề tài")
    void UTC046_reviewFinalReport_reportNotFound_throwAppException() {
        UUID missingId = UUID.randomUUID();
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(missingId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                missingId, 20.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy báo cáo Final của đề tài")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC047", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Thị Hoa is only the co-supervisor of the topic",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 20.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền thẩm định báo cáo")
    void UTC047_reviewFinalReport_coSupervisorOnly_throwForbidden() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(515L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        given(authenticationService.getAccountInfo()).willReturn(coSupervisorAccount);
        given(teacherService.findTeacherByEmail(coSupervisorAccount.getEmail())).willReturn(Optional.of(coSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 20.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền thẩm định báo cáo")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC048", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "Lecturer Phạm Quốc Bảo is not the main supervisor of the topic",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 20.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Bạn không phải giảng viên hướng dẫn chính của đề tài này")
    void UTC048_reviewFinalReport_otherTeacher_throwForbidden() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(516L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        given(authenticationService.getAccountInfo()).willReturn(otherTeacherAccount);
        given(teacherService.findTeacherByEmail(otherTeacherAccount.getEmail())).willReturn(Optional.of(otherTeacher));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 20.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không phải giảng viên hướng dẫn chính của đề tài này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC049", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "The final report of student Nguyễn Văn An is in REQUEST_CHANGES status, not PENDING",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 20.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Báo cáo không ở trạng thái chờ thẩm định")
    void UTC049_reviewFinalReport_statusNotPending_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(517L, stage3Topic, FinalReportStatus.REQUEST_CHANGES, openDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 20.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Báo cáo không ở trạng thái chờ thẩm định")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_NOT_PENDING);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC050", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "The report deadline for Học kỳ 1 năm học 2025-2026 has not started yet",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 20.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc")
    void UTC050_reviewFinalReport_deadlineNotStarted_throwAppException() {
        SemesterDeadline futureDeadline = SemesterDeadline.builder()
                .id(405L)
                .semester(ongoingSemester)
                .startDate(LocalDateTime.now().plusDays(1))
                .endDate(LocalDateTime.now().plusDays(10))
                .status(DeadlineStatus.NOT_STARTED)
                .build();
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(518L, stage3Topic, FinalReportStatus.PENDING, futureDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 20.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC051", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "The report grading deadline has already passed and is COMPLETED",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 20.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Đã quá thời hạn GVHD thẩm định báo cáo, vui lòng liên hệ Trưởng bộ môn gia hạn")
    void UTC051_reviewFinalReport_gradingDeadlineClosed_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(519L, stage3Topic, FinalReportStatus.PENDING, completedDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 20.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Đã quá thời hạn GVHD thẩm định báo cáo, vui lòng liên hệ Trưởng bộ môn gia hạn")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_GRADING_CLOSED);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC052", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "The report deadline is in the open submission period (not extended)",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 40.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = REJECTED\n" +
                    "feedback = \"Không đạt\"",
            exception = "Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)")
    void UTC052_reviewFinalReport_rejectDuringSubmissionPeriod_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(520L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 40.0, plagiarismFile, FinalReportStatus.REJECTED, "Không đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_DECISION_INVALID_IN_SUBMISSION_PERIOD);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC053", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "The report deadline is in the EXTENDED grading period",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 25.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = REQUEST_CHANGES\n" +
                    "feedback = \"Sửa lại\"",
            exception = "Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)")
    void UTC053_reviewFinalReport_requestChangesDuringExtendedPeriod_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(521L, stage3Topic, FinalReportStatus.PENDING, extendedDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 25.0, plagiarismFile, FinalReportStatus.REQUEST_CHANGES, "Sửa lại"))
                .isInstanceOf(AppException.class)
                .hasMessage("Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_DECISION_INVALID_IN_GRADING_PERIOD);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC054", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn has not submitted the progress report for student Nguyễn Văn An yet",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 18.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "GVHD chưa nộp phiếu theo dõi tiến độ cho đề tài này")
    void UTC054_reviewFinalReport_progressReportNotSubmitted_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(522L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(false);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 18.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("GVHD chưa nộp phiếu theo dõi tiến độ cho đề tài này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PROGRESS_REPORT_NOT_SUBMITTED);

        verify(thesisFinalReportRepository, never()).save(any());
        verifyNoInteractions(cloudinaryFunction);
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC055", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "The progress report has been submitted, but the student profile on the topic has a blank student code",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 18.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Mã sinh viên cần đối chiếu (expectedStudentId) không được để trống!")
    void UTC055_reviewFinalReport_blankStudentCode_throwAppException() {
        student.setStudentCode("   ");
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(523L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 18.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã sinh viên cần đối chiếu (expectedStudentId) không được để trống!")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EXPECTED_STUDENT_ID_REQUIRED);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC056", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "The progress report has been submitted; the uploaded plagiarism PDF is corrupted and cannot be read",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 18.0\n" +
                    "plagiarismFile = corrupted PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
    void UTC056_reviewFinalReport_pdfReadIoException_throwInvalidFormat() throws IOException {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(524L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(plagiarismReportExtractorService.verifyAndValidateStrict(plagiarismFile, 18.0, "2251172401"))
                .willThrow(new IOException("Corrupted PDF"));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 18.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_INVALID_FORMAT);

        verify(thesisFinalReportRepository, never()).save(any());
        verifyNoInteractions(cloudinaryFunction);
    }

    // reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)
    @Test
    @UnitTestCase(id = "UTC057", method = "reviewFinalReport", type = Type.ABNORMAL,
            precondition = "The progress report has been submitted; the plagiarism percentage in the PDF does not match the 18.0% entered by the supervisor",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismRate = 18.0\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)\n" +
                    "decision = APPROVED\n" +
                    "feedback = \"Đạt\"",
            exception = "Số liệu không khớp! Tỷ lệ trùng lặp bạn nhập khác với kết quả trong file báo cáo PDF. Vui lòng kiểm tra lại tài liệu!")
    void UTC057_reviewFinalReport_plagiarismScoreMismatch_propagateAppException() throws IOException {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(525L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(plagiarismReportExtractorService.verifyAndValidateStrict(plagiarismFile, 18.0, "2251172401"))
                .willThrow(new AppException(ErrorCode.PLAGIARISM_SCORE_MISMATCH));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                report.getPublicId(), 18.0, plagiarismFile, FinalReportStatus.APPROVED, "Đạt"))
                .isInstanceOf(AppException.class)
                .hasMessage("Số liệu không khớp! Tỷ lệ trùng lặp bạn nhập khác với kết quả trong file báo cáo PDF. Vui lòng kiểm tra lại tài liệu!")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_SCORE_MISMATCH);

        verify(thesisFinalReportRepository, never()).save(any());
        verifyNoInteractions(cloudinaryFunction);
    }

    // ===== getMyFinalReport =====

    // getMyFinalReport(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC058", method = "getMyFinalReport", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An has a topic, a submitted progress report, a PENDING final report with 1 submission history entry, and an open report deadline in the ongoing Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = null",
            returns = "The student's final report details are returned along with the progress report, 1 submission history item, OPEN deadline status, and review/progress submission permissions disabled")
    void UTC058_getMyFinalReport_defaultOngoingSemesterWithReportAndHistory_returnFullResponse() {
        ThesisProgressReport progressReport = ThesisProgressReport.builder()
                .id(610L)
                .thesisTopic(stage3Topic)
                .supervisor(mainSupervisor)
                .progressFile("https://res.cloudinary.com/gpms/progress.pdf")
                .supervisorNote("Đạt tiến độ")
                .build();
        ThesisFinalReport finalReport = buildFinalReport(530L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        ThesisFinalReportHistory history = ThesisFinalReportHistory.builder()
                .id(730L)
                .finalReport(finalReport)
                .finalHistoryFile(finalReport.getFinalReportFile())
                .status(FinalReportStatus.PENDING)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(progressReport));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(finalReport));
        given(thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(530L))
                .willReturn(List.of(history));

        ThesisFinalReportResponse response = thesisReportService.getMyFinalReport(null);

        assertThat(response).isNotNull();
        assertThat(response.getPublicId()).isEqualTo(finalReport.getPublicId());
        assertThat(response.getStudentName()).isEqualTo("Nguyễn Văn An");
        assertThat(response.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(response.getProgressReport()).isNotNull();
        assertThat(response.getProgressReport().getProgressFile()).isEqualTo("https://res.cloudinary.com/gpms/progress.pdf");
        assertThat(response.getHistories()).hasSize(1);
        assertThat(response.getDeadlineStatus()).isEqualTo("OPEN");
        assertThat(response.isCanSubmitProgressReport()).isFalse();
        assertThat(response.isCanReview()).isFalse();
    }

    // getMyFinalReport(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC059", method = "getMyFinalReport", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An has a topic and a submitted progress report in Học kỳ 1 năm học 2025-2026, but has not submitted a final report yet; the report deadline is open",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Topic information, progress report, OPEN deadline status, and an empty submission history list are returned with no final report file")
    void UTC059_getMyFinalReport_specificSemesterWithoutFinalReport_returnTopicBasedResponse() {
        ThesisProgressReport progressReport = ThesisProgressReport.builder()
                .id(611L)
                .thesisTopic(stage3Topic)
                .supervisor(mainSupervisor)
                .progressFile("https://res.cloudinary.com/gpms/progress.pdf")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(progressReport));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());

        ThesisFinalReportResponse response = thesisReportService.getMyFinalReport(ongoingSemester.getPublicId());

        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        assertThat(response).isNotNull();
        assertThat(response.getTopicPublicId()).isEqualTo(stage3Topic.getPublicId());
        assertThat(response.getFinalReportFile()).isNull();
        assertThat(response.getProgressReport()).isNotNull();
        assertThat(response.getHistories()).isEmpty();
        assertThat(response.getDeadlineStatus()).isEqualTo("OPEN");
    }

    // getMyFinalReport(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC060", method = "getMyFinalReport", type = Type.BOUNDARY,
            precondition = "Student Nguyễn Văn An has no thesis topic in Học kỳ 1 năm học 2025-2026 and no report deadline is configured",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "An empty report response is returned with no topic information and NOT_CONFIGURED deadline status")
    void UTC060_getMyFinalReport_noTopicAndNoDeadline_returnEmptyTopicWithNotConfiguredDeadline() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.empty());
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());

        ThesisFinalReportResponse response = thesisReportService.getMyFinalReport(ongoingSemester.getPublicId());

        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        assertThat(response).isNotNull();
        assertThat(response.getTopicPublicId()).isNull();
        assertThat(response.getFinalReportFile()).isNull();
        assertThat(response.getDeadlineStatus()).isEqualTo("NOT_CONFIGURED");
        assertThat(response.getHistories()).isEmpty();
    }

    // getMyFinalReport(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC061", method = "getMyFinalReport", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An is logged in; no semester is currently ongoing",
            input = "semesterPublicId = null",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC061_getMyFinalReport_noOngoingSemester_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of());

        assertThatThrownBy(() -> thesisReportService.getMyFinalReport(null))
                .isInstanceOf(AppException.class)
                .hasMessage("Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
    }

    // ===== getMyProgressReport =====

    // getMyProgressReport(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC062", method = "getMyProgressReport", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An has a topic in Học kỳ 1 năm học 2025-2026 and main supervisor Trần Minh Tuấn has submitted a progress report",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "The progress report is returned with supervisor name \"Trần Minh Tuấn\", file URL, and note \"Hoàn thành tốt\"")
    void UTC062_getMyProgressReport_exists_returnProgressReportResponse() {
        ThesisProgressReport progressReport = ThesisProgressReport.builder()
                .id(612L)
                .thesisTopic(stage3Topic)
                .supervisor(mainSupervisor)
                .progressFile("https://res.cloudinary.com/gpms/progress-612.pdf")
                .supervisorNote("Hoàn thành tốt")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(progressReport));

        ThesisProgressReportResponse response = thesisReportService.getMyProgressReport(ongoingSemester.getPublicId());

        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        assertThat(response).isNotNull();
        assertThat(response.getSupervisorName()).isEqualTo("Trần Minh Tuấn");
        assertThat(response.getProgressFile()).isEqualTo("https://res.cloudinary.com/gpms/progress-612.pdf");
        assertThat(response.getSupervisorNote()).isEqualTo("Hoàn thành tốt");
    }

    // getMyProgressReport(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC063", method = "getMyProgressReport", type = Type.BOUNDARY,
            precondition = "Student Nguyễn Văn An has no thesis topic in the ongoing Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = null",
            returns = "No progress report is returned")
    void UTC063_getMyProgressReport_noTopic_returnNull() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());

        ThesisProgressReportResponse response = thesisReportService.getMyProgressReport(null);

        assertThat(response).isNull();
        verifyNoInteractions(thesisProgressReportRepository);
    }

    // getMyProgressReport(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC064", method = "getMyProgressReport", type = Type.BOUNDARY,
            precondition = "Student Nguyễn Văn An has a topic in Học kỳ 1 năm học 2025-2026, but the supervisor has not submitted a progress report yet",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "No progress report is returned")
    void UTC064_getMyProgressReport_notSubmittedYet_returnNull() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());

        ThesisProgressReportResponse response = thesisReportService.getMyProgressReport(ongoingSemester.getPublicId());

        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        assertThat(response).isNull();
    }

    // ===== getFinalReportsForSupervisor =====

    // getFinalReportsForSupervisor(UUID semesterPublicId, FinalReportStatus status)
    @Test
    @UnitTestCase(id = "UTC065", method = "getFinalReportsForSupervisor", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn supervises 4 topics in Học kỳ 1 năm học 2025-2026: topic A (main supervisor, submitted 1 hour ago), topic B (co-supervisor, submitted 3 hours ago), topic C (main supervisor, outline approved, not yet submitted), and topic D (main supervisor, outline not yet approved and not submitted)",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null",
            returns = "The returned list excludes topic D and contains 3 items ordered as topic A, topic B, topic C; main supervisor topics have review and progress submission permissions enabled while the co-supervisor topic has them disabled")
    void UTC065_getFinalReportsForSupervisor_allStatuses_filterSortAndSetRoleFlags() {
        ThesisTopic topicA = ThesisTopic.builder()
                .id(301L).publicId(UUID.randomUUID()).name("Đề tài A")
                .student(student).lecturer(mainSupervisor).semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED).status(TopicStatus.IN_PROGRESS).build();
        ThesisTopic topicB = ThesisTopic.builder()
                .id(302L).publicId(UUID.randomUUID()).name("Đề tài B")
                .student(student).lecturer(otherTeacher).coLecturer(mainSupervisor).semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED).status(TopicStatus.IN_PROGRESS).build();
        ThesisTopic topicC = ThesisTopic.builder()
                .id(303L).publicId(UUID.randomUUID()).name("Đề tài C")
                .student(student).lecturer(mainSupervisor).semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED).status(TopicStatus.IN_PROGRESS).build();
        ThesisTopic topicD = ThesisTopic.builder()
                .id(304L).publicId(UUID.randomUUID()).name("Đề tài D")
                .student(student).lecturer(mainSupervisor).semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED).status(TopicStatus.IN_PROGRESS).build();

        LocalDateTime now = LocalDateTime.now();
        ThesisFinalReport reportA = buildFinalReport(541L, topicA, FinalReportStatus.PENDING, openDeadline);
        reportA.setSubmittedAt(now.minusHours(1));
        ThesisFinalReport reportB = buildFinalReport(542L, topicB, FinalReportStatus.APPROVED, openDeadline);
        reportB.setSubmittedAt(now.minusHours(3));

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(thesisTopicService.getTopicsForSupervisorInSemester(mainSupervisor.getId(), ongoingSemester.getPublicId()))
                .willReturn(List.of(topicD, topicC, topicB, topicA));
        given(thesisFinalReportRepository.findAllByThesisTopicIdIn(List.of(304L, 303L, 302L, 301L)))
                .willReturn(List.of(reportB, reportA));
        given(thesisProgressReportRepository.findAllByThesisTopicIdIn(List.of(304L, 303L, 302L, 301L)))
                .willReturn(List.of());

        List<ThesisFinalReportResponse> result = thesisReportService.getFinalReportsForSupervisor(
                ongoingSemester.getPublicId(), null);

        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        assertThat(result).hasSize(3);
        assertThat(result).extracting(ThesisFinalReportResponse::getTopicName)
                .containsExactly("Đề tài A", "Đề tài B", "Đề tài C");
        assertThat(result.get(0).isCanReview()).isTrue();
        assertThat(result.get(0).isCanSubmitProgressReport()).isTrue();
        assertThat(result.get(1).isCanReview()).isFalse();
        assertThat(result.get(1).isCanSubmitProgressReport()).isFalse();
        assertThat(result.get(2).isCanReview()).isTrue();
        assertThat(result.get(2).getFinalReportFile()).isNull();
    }

    // getFinalReportsForSupervisor(UUID semesterPublicId, FinalReportStatus status)
    @Test
    @UnitTestCase(id = "UTC066", method = "getFinalReportsForSupervisor", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn supervises 2 topics in Học kỳ 1 năm học 2025-2026: topic A has a PENDING report and topic B has an APPROVED report",
            input = "semesterPublicId = null\n" +
                    "status = PENDING",
            returns = "The returned list contains only 1 report for topic A with PENDING status")
    void UTC066_getFinalReportsForSupervisor_filterByPendingStatus_returnOnlyPending() {
        ThesisTopic topicA = ThesisTopic.builder()
                .id(305L).publicId(UUID.randomUUID()).name("Đề tài A")
                .student(student).lecturer(mainSupervisor).semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED).status(TopicStatus.IN_PROGRESS).build();
        ThesisTopic topicB = ThesisTopic.builder()
                .id(306L).publicId(UUID.randomUUID()).name("Đề tài B")
                .student(student).lecturer(mainSupervisor).semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_4_REPORT_APPROVED).status(TopicStatus.IN_PROGRESS).build();

        ThesisFinalReport reportA = buildFinalReport(543L, topicA, FinalReportStatus.PENDING, openDeadline);
        ThesisFinalReport reportB = buildFinalReport(544L, topicB, FinalReportStatus.APPROVED, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(thesisTopicService.getTopicsForSupervisorInSemester(mainSupervisor.getId(), ongoingSemester.getPublicId()))
                .willReturn(List.of(topicA, topicB));
        given(thesisFinalReportRepository.findAllByThesisTopicIdIn(List.of(305L, 306L)))
                .willReturn(List.of(reportA, reportB));
        given(thesisProgressReportRepository.findAllByThesisTopicIdIn(List.of(305L, 306L)))
                .willReturn(List.of());

        List<ThesisFinalReportResponse> result = thesisReportService.getFinalReportsForSupervisor(
                null, FinalReportStatus.PENDING);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTopicName()).isEqualTo("Đề tài A");
        assertThat(result.get(0).getStatus()).isEqualTo(FinalReportStatus.PENDING);
    }

    // getFinalReportsForSupervisor(UUID semesterPublicId, FinalReportStatus status)
    @Test
    @UnitTestCase(id = "UTC067", method = "getFinalReportsForSupervisor", type = Type.BOUNDARY,
            precondition = "Lecturer Trần Minh Tuấn supervises no topics in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null",
            returns = "An empty list is returned")
    void UTC067_getFinalReportsForSupervisor_noSupervisedTopics_returnEmptyList() {
        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(thesisTopicService.getTopicsForSupervisorInSemester(mainSupervisor.getId(), ongoingSemester.getPublicId()))
                .willReturn(List.of());

        List<ThesisFinalReportResponse> result = thesisReportService.getFinalReportsForSupervisor(
                ongoingSemester.getPublicId(), null);

        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        assertThat(result).isEmpty();
        verifyNoInteractions(thesisFinalReportRepository, thesisProgressReportRepository);
    }

    // getFinalReportsForSupervisor(UUID semesterPublicId, FinalReportStatus status)
    @Test
    @UnitTestCase(id = "UTC068", method = "getFinalReportsForSupervisor", type = Type.ABNORMAL,
            precondition = "The logged-in account an.nv@gmail.com does not belong to any lecturer profile",
            input = "semesterPublicId = null\n" +
                    "status = null",
            exception = "Tài khoản hiện tại không phải là giảng viên")
    void UTC068_getFinalReportsForSupervisor_notTeacher_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(teacherService.findTeacherByEmail(studentAccount.getEmail())).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisReportService.getFinalReportsForSupervisor(null, null))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản hiện tại không phải là giảng viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // ===== getFinalReportDetail =====

    // getFinalReportDetail(UUID finalReportPublicId)
    @Test
    @UnitTestCase(id = "UTC069", method = "getFinalReportDetail", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An owns the topic of the requested final report; the report has 1 history entry and a progress report; report deadline is open",
            input = "finalReportPublicId = final report of student Nguyễn Văn An",
            returns = "Full final report details with progress report, 1 history item, and OPEN deadline status are returned with review and progress submission permissions disabled")
    void UTC069_getFinalReportDetail_owningStudent_returnDetailWithPermissionsFalse() {
        ThesisFinalReport report = buildFinalReport(550L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        ThesisProgressReport progress = ThesisProgressReport.builder()
                .id(650L).thesisTopic(stage3Topic).supervisor(mainSupervisor)
                .progressFile("https://res.cloudinary.com/gpms/p650.pdf").build();
        ThesisFinalReportHistory history = ThesisFinalReportHistory.builder()
                .id(750L).finalReport(report).finalHistoryFile(report.getFinalReportFile())
                .status(FinalReportStatus.PENDING).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.of(progress));
        given(thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(550L))
                .willReturn(List.of(history));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        ThesisFinalReportResponse response = thesisReportService.getFinalReportDetail(report.getPublicId());

        verify(thesisFinalReportRepository).findByPublicId(eq(report.getPublicId()));
        assertThat(response.getPublicId()).isEqualTo(report.getPublicId());
        assertThat(response.getProgressReport()).isNotNull();
        assertThat(response.getHistories()).hasSize(1);
        assertThat(response.getDeadlineStatus()).isEqualTo("OPEN");
        assertThat(response.isCanReview()).isFalse();
        assertThat(response.isCanSubmitProgressReport()).isFalse();
    }

    // getFinalReportDetail(UUID finalReportPublicId)
    @Test
    @UnitTestCase(id = "UTC070", method = "getFinalReportDetail", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of the topic for the requested final report",
            input = "finalReportPublicId = final report of student Nguyễn Văn An",
            returns = "Full final report details are returned with review and progress submission permissions enabled")
    void UTC070_getFinalReportDetail_mainSupervisor_returnDetailWithPermissionsTrue() {
        ThesisFinalReport report = buildFinalReport(551L, stage3Topic, FinalReportStatus.PENDING, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());
        given(thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(551L))
                .willReturn(List.of());
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        ThesisFinalReportResponse response = thesisReportService.getFinalReportDetail(report.getPublicId());

        verify(thesisFinalReportRepository).findByPublicId(eq(report.getPublicId()));
        assertThat(response.getPublicId()).isEqualTo(report.getPublicId());
        assertThat(response.isCanReview()).isTrue();
        assertThat(response.isCanSubmitProgressReport()).isTrue();
    }

    // getFinalReportDetail(UUID finalReportPublicId)
    @Test
    @UnitTestCase(id = "UTC071", method = "getFinalReportDetail", type = Type.NORMAL,
            precondition = "Lecturer Lê Thị Hoa is the co-supervisor of the topic for the requested final report",
            input = "finalReportPublicId = final report of student Nguyễn Văn An",
            returns = "Full final report details are returned in view-only mode with review and progress submission permissions disabled")
    void UTC071_getFinalReportDetail_coSupervisor_returnDetailReadOnly() {
        ThesisFinalReport report = buildFinalReport(552L, stage3Topic, FinalReportStatus.PENDING, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(coSupervisorAccount);
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(teacherService.findTeacherByEmail(coSupervisorAccount.getEmail())).willReturn(Optional.of(coSupervisor));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());
        given(thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(552L))
                .willReturn(List.of());
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        ThesisFinalReportResponse response = thesisReportService.getFinalReportDetail(report.getPublicId());

        verify(thesisFinalReportRepository).findByPublicId(eq(report.getPublicId()));
        assertThat(response.getPublicId()).isEqualTo(report.getPublicId());
        assertThat(response.isCanReview()).isFalse();
        assertThat(response.isCanSubmitProgressReport()).isFalse();
    }

    // getFinalReportDetail(UUID finalReportPublicId)
    @Test
    @UnitTestCase(id = "UTC072", method = "getFinalReportDetail", type = Type.ABNORMAL,
            precondition = "Lecturer Phạm Quốc Bảo is neither the owning student nor a supervisor of the topic",
            input = "finalReportPublicId = final report of student Nguyễn Văn An",
            exception = "Bạn không có quyền truy cập thông tin báo cáo này")
    void UTC072_getFinalReportDetail_unrelatedUser_throwForbidden() {
        ThesisFinalReport report = buildFinalReport(553L, stage3Topic, FinalReportStatus.PENDING, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(otherTeacherAccount);
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(teacherService.findTeacherByEmail(otherTeacherAccount.getEmail())).willReturn(Optional.of(otherTeacher));

        assertThatThrownBy(() -> thesisReportService.getFinalReportDetail(report.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền truy cập thông tin báo cáo này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // getFinalReportDetail(UUID finalReportPublicId)
    @Test
    @UnitTestCase(id = "UTC073", method = "getFinalReportDetail", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An is logged in; no final report exists for the requested identifier",
            input = "finalReportPublicId = non-existent final report identifier",
            exception = "Không tìm thấy báo cáo Final của đề tài")
    void UTC073_getFinalReportDetail_reportNotFound_throwAppException() {
        UUID missingId = UUID.randomUUID();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(thesisFinalReportRepository.findByPublicId(missingId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisReportService.getFinalReportDetail(missingId))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy báo cáo Final của đề tài")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_FINAL_REPORT_NOT_FOUND);
    }

    // ===== findFinalReportFiles =====

    // findFinalReportFiles(Collection<Long> topicIds)
    @Test
    @UnitTestCase(id = "UTC074", method = "findFinalReportFiles", type = Type.NORMAL,
            precondition = "Topic 300 has an uploaded final report file URL and topic 301 has a final report record without a file URL",
            input = "topicIds = [300, 301]",
            returns = "A lookup result containing only topic 300 mapped to its final report file URL")
    void UTC074_findFinalReportFiles_mixedReports_returnOnlyTopicsWithFileUrl() {
        ThesisTopic topic301 = ThesisTopic.builder().id(301L).build();
        ThesisFinalReport withFile = ThesisFinalReport.builder()
                .thesisTopic(stage3Topic)
                .finalReportFile("https://res.cloudinary.com/gpms/report-300.pdf")
                .build();
        ThesisFinalReport withoutFile = ThesisFinalReport.builder()
                .thesisTopic(topic301)
                .finalReportFile(null)
                .build();

        List<Long> topicIds = List.of(300L, 301L);
        given(thesisFinalReportRepository.findAllByThesisTopicIdIn(topicIds))
                .willReturn(List.of(withFile, withoutFile));

        Map<Long, String> files = thesisReportService.findFinalReportFiles(topicIds);

        verify(thesisFinalReportRepository).findAllByThesisTopicIdIn(eq(topicIds));
        assertThat(files).containsExactlyEntriesOf(Map.of(300L, "https://res.cloudinary.com/gpms/report-300.pdf"));
    }

    // findFinalReportFiles(Collection<Long> topicIds)
    @Test
    @UnitTestCase(id = "UTC075", method = "findFinalReportFiles", type = Type.BOUNDARY,
            input = "topicIds = null",
            returns = "An empty result is returned")
    void UTC075_findFinalReportFiles_nullCollection_returnEmptyMap() {
        Map<Long, String> files = thesisReportService.findFinalReportFiles(null);

        assertThat(files).isEmpty();
        verifyNoInteractions(thesisFinalReportRepository);
    }

    // findFinalReportFiles(Collection<Long> topicIds)
    @Test
    @UnitTestCase(id = "UTC076", method = "findFinalReportFiles", type = Type.BOUNDARY,
            input = "topicIds = []",
            returns = "An empty result is returned")
    void UTC076_findFinalReportFiles_emptyCollection_returnEmptyMap() {
        Map<Long, String> files = thesisReportService.findFinalReportFiles(List.of());

        assertThat(files).isEmpty();
        verifyNoInteractions(thesisFinalReportRepository);
    }

    // ===== processExpiredReportSubmissionDeadlines =====

    // processExpiredReportSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC077", method = "processExpiredReportSubmissionDeadlines", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and student report submission has closed; 4 topics are at outline-approved stage: topic 1 has no submission, topic 2 has a REQUEST_CHANGES report, topic 3 has a PENDING report, and topic 4 has an APPROVED report",
            input = "N/A",
            returns = "Topics 1 and 2 are marked DISQUALIFIED with reason \"Không hoàn thành phê duyệt báo cáo đúng hạn\", topic 2's report changes to REJECTED, while topics 3 and 4 remain unaffected",
            log = "\"Đã hết hạn nộp báo cáo Final. Đồ án của bạn đã bị đình chỉ do không hoàn thành phê duyệt báo cáo đúng hạn.\"")
    void UTC077_processExpiredReportSubmissionDeadlines_expiredSemester_disqualifyMissingAndRequestChangesOnly() {
        Account acc1 = Account.builder().id(11L).firstName("SV").lastName("Một").status(true).build();
        Account acc2 = Account.builder().id(12L).firstName("SV").lastName("Hai").status(true).build();
        Account acc3 = Account.builder().id(13L).firstName("SV").lastName("Ba").status(true).build();
        Account acc4 = Account.builder().id(14L).firstName("SV").lastName("Bốn").status(true).build();

        ThesisTopic topicNoReport = ThesisTopic.builder()
                .id(401L).student(Student.builder().id(101L).account(acc1).build())
                .semester(ongoingSemester).currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED)
                .status(TopicStatus.IN_PROGRESS).build();
        ThesisTopic topicRequestChanges = ThesisTopic.builder()
                .id(402L).student(Student.builder().id(102L).account(acc2).build())
                .semester(ongoingSemester).currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED)
                .status(TopicStatus.IN_PROGRESS).build();
        ThesisTopic topicPending = ThesisTopic.builder()
                .id(403L).student(Student.builder().id(103L).account(acc3).build())
                .semester(ongoingSemester).currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED)
                .status(TopicStatus.IN_PROGRESS).build();
        ThesisTopic topicApproved = ThesisTopic.builder()
                .id(404L).student(Student.builder().id(104L).account(acc4).build())
                .semester(ongoingSemester).currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED)
                .status(TopicStatus.IN_PROGRESS).build();

        ThesisFinalReport reportRequestChanges = buildFinalReport(561L, topicRequestChanges, FinalReportStatus.REQUEST_CHANGES, completedDeadline);
        ThesisFinalReport reportPending = buildFinalReport(562L, topicPending, FinalReportStatus.PENDING, completedDeadline);
        ThesisFinalReport reportApproved = buildFinalReport(563L, topicApproved, FinalReportStatus.APPROVED, completedDeadline);

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(completedDeadline));
        given(thesisTopicService.getStage3TopicsForReportScan(ongoingSemester.getId()))
                .willReturn(List.of(topicNoReport, topicRequestChanges, topicPending, topicApproved));
        given(thesisFinalReportRepository.findAllByThesisTopicIdIn(List.of(401L, 402L, 403L, 404L)))
                .willReturn(List.of(reportRequestChanges, reportPending, reportApproved));

        thesisReportService.processExpiredReportSubmissionDeadlines();

        verify(thesisFinalReportRepository).save(reportRequestChanges);
        assertThat(reportRequestChanges.getStatus()).isEqualTo(FinalReportStatus.REJECTED);
        verify(thesisFinalReportRepository, never()).save(reportPending);
        verify(thesisFinalReportRepository, never()).save(reportApproved);

        verify(thesisTopicService).save(topicNoReport);
        verify(thesisTopicService).save(topicRequestChanges);
        verify(thesisTopicService, never()).save(topicPending);
        verify(thesisTopicService, never()).save(topicApproved);

        assertThat(topicNoReport.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topicNoReport.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt báo cáo đúng hạn");
        assertThat(topicRequestChanges.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topicRequestChanges.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt báo cáo đúng hạn");
        assertThat(topicPending.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        assertThat(topicApproved.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);

        String expectedNotification = "Đã hết hạn nộp báo cáo Final. Đồ án của bạn đã bị đình chỉ do không hoàn thành phê duyệt báo cáo đúng hạn.";
        verify(notificationService).pushNotification(eq(expectedNotification), eq(acc1));
        verify(notificationService).pushNotification(eq(expectedNotification), eq(acc2));
        verify(notificationService, never()).pushNotification(any(), eq(acc3));
        verify(notificationService, never()).pushNotification(any(), eq(acc4));
    }

    // processExpiredReportSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC078", method = "processExpiredReportSubmissionDeadlines", type = Type.BOUNDARY,
            precondition = "No semester is currently ongoing",
            input = "N/A",
            returns = "No deadline or topic is scanned and no student is disqualified")
    void UTC078_processExpiredReportSubmissionDeadlines_noOngoingSemester_doNothing() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of());

        thesisReportService.processExpiredReportSubmissionDeadlines();

        verifyNoInteractions(deadlineCheckService, thesisTopicService, thesisFinalReportRepository, notificationService);
    }

    // processExpiredReportSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC079", method = "processExpiredReportSubmissionDeadlines", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and the student report submission deadline is still open",
            input = "N/A",
            returns = "The semester is skipped and no topic is disqualified")
    void UTC079_processExpiredReportSubmissionDeadlines_submissionWindowStillOpen_skipSemester() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        thesisReportService.processExpiredReportSubmissionDeadlines();

        verifyNoInteractions(thesisTopicService, thesisFinalReportRepository, notificationService);
    }

    // processExpiredReportSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC080", method = "processExpiredReportSubmissionDeadlines", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and student report submission has closed (EXTENDED grading period), but no topic is awaiting report approval",
            input = "N/A",
            returns = "No final report is updated and no topic is disqualified")
    void UTC080_processExpiredReportSubmissionDeadlines_noStage3Topics_skipWithoutUpdates() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));
        given(thesisTopicService.getStage3TopicsForReportScan(ongoingSemester.getId())).willReturn(List.of());

        thesisReportService.processExpiredReportSubmissionDeadlines();

        verifyNoInteractions(thesisFinalReportRepository, notificationService);
        verify(thesisTopicService, never()).save(any());
    }

    // ===== precheckPlagiarismReport =====

    // precheckPlagiarismReport(UUID finalReportPublicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC081", method = "precheckPlagiarismReport", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of student Nguyễn Văn An (code 2251172401); the final report is PENDING; the document name in the plagiarism PDF contains exactly one student code 2251172401, plagiarism score 18.5%",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)",
            returns = "The student code check result is MATCHED (no warning shown); the response shows document name \"64KTPM1_2251172401_NguyenVanAn\" and score 18.5; nothing is saved")
    void UTC081_precheckPlagiarismReport_studentCodeMatched_returnMatched() throws IOException {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(530L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        PlagiarismReportDto dto = new PlagiarismReportDto("64KTPM1_2251172401_NguyenVanAn", "2251172401", 18.5, "80/80", List.of(), "PDFBOX_REGEX");

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(plagiarismReportExtractorService.precheck(plagiarismFile, "2251172401"))
                .willReturn(new PlagiarismPrecheckResult(dto, StudentIdCheckStatus.MATCHED));

        PlagiarismPrecheckResponse response = thesisReportService.precheckPlagiarismReport(report.getPublicId(), plagiarismFile);

        verify(plagiarismReportExtractorService).precheck(eq(plagiarismFile), eq("2251172401"));
        assertThat(response.getStudentIdStatus()).isEqualTo(StudentIdCheckStatus.MATCHED);
        assertThat(response.getDocumentName()).isEqualTo("64KTPM1_2251172401_NguyenVanAn");
        assertThat(response.getSimilarityScore()).isEqualTo(18.5);
        verify(thesisFinalReportRepository, never()).save(any());
        verifyNoInteractions(cloudinaryFunction, notificationService);
    }

    // precheckPlagiarismReport(UUID finalReportPublicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC082", method = "precheckPlagiarismReport", type = Type.NORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of student Nguyễn Văn An (code 2251172401); the final report is PENDING; the document name in the plagiarism PDF is \"K64_DATN_Dot1_Check_CNTT_64CNTT1_NguyenVanAn\" (no student code), plagiarism score 13%",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismFile = PDF file \"K64_DATN_Dot1_Check_CNTT_64CNTT1_NguyenVanAn.pdf\" (2048 bytes)",
            returns = "The student code check result is UNVERIFIED so the lecturer sees the warning \"Thông tin có thể không khớp!\" but can still continue; nothing is saved")
    void UTC082_precheckPlagiarismReport_noStudentCodeInDocumentName_returnUnverified() throws IOException {
        MultipartFile plagiarismFile = createFile("K64_DATN_Dot1_Check_CNTT_64CNTT1_NguyenVanAn.pdf", 2048L);
        ThesisFinalReport report = buildFinalReport(531L, stage3Topic, FinalReportStatus.PENDING, openDeadline);
        PlagiarismReportDto dto = new PlagiarismReportDto("K64_DATN_Dot1_Check_CNTT_64CNTT1_NguyenVanAn", null, 13.0, "115/115 trang", List.of(), "PDFBOX_REGEX");

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(plagiarismReportExtractorService.precheck(plagiarismFile, "2251172401"))
                .willReturn(new PlagiarismPrecheckResult(dto, StudentIdCheckStatus.UNVERIFIED));

        PlagiarismPrecheckResponse response = thesisReportService.precheckPlagiarismReport(report.getPublicId(), plagiarismFile);

        verify(plagiarismReportExtractorService).precheck(eq(plagiarismFile), eq("2251172401"));
        assertThat(response.getStudentIdStatus()).isEqualTo(StudentIdCheckStatus.UNVERIFIED);
        assertThat(response.getDocumentName()).isEqualTo("K64_DATN_Dot1_Check_CNTT_64CNTT1_NguyenVanAn");
        assertThat(response.getSimilarityScore()).isEqualTo(13.0);
        verify(thesisFinalReportRepository, never()).save(any());
        verifyNoInteractions(cloudinaryFunction, notificationService);
    }

    // precheckPlagiarismReport(UUID finalReportPublicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC083", method = "precheckPlagiarismReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of student Nguyễn Văn An (code 2251172401); the final report is PENDING; the document name in the plagiarism PDF contains the code of another student 2251172406",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172406_TranVanBinh.pdf\" (2048 bytes)",
            exception = "Cảnh báo nhầm tài liệu! File báo cáo PDF có mã sinh viên không khớp với sinh viên đang duyệt.")
    void UTC083_precheckPlagiarismReport_studentCodeOfAnotherStudent_throwAppException() throws IOException {
        MultipartFile plagiarismFile = createFile("64KTPM1_2251172406_TranVanBinh.pdf", 2048L);
        ThesisFinalReport report = buildFinalReport(532L, stage3Topic, FinalReportStatus.PENDING, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(plagiarismReportExtractorService.precheck(plagiarismFile, "2251172401"))
                .willThrow(new AppException(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_MISMATCH));

        assertThatThrownBy(() -> thesisReportService.precheckPlagiarismReport(report.getPublicId(), plagiarismFile))
                .isInstanceOf(AppException.class)
                .hasMessage("Cảnh báo nhầm tài liệu! File báo cáo PDF có mã sinh viên không khớp với sinh viên đang duyệt.")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_MISMATCH);

        verify(thesisFinalReportRepository, never()).save(any());
    }

    // precheckPlagiarismReport(UUID finalReportPublicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC084", method = "precheckPlagiarismReport", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Thị Hoa is only the co-supervisor of student Nguyễn Văn An; the final report is PENDING",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)",
            exception = "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền thẩm định báo cáo")
    void UTC084_precheckPlagiarismReport_coSupervisor_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(533L, stage3Topic, FinalReportStatus.PENDING, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(coSupervisorAccount);
        given(teacherService.findTeacherByEmail(coSupervisorAccount.getEmail())).willReturn(Optional.of(coSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));

        assertThatThrownBy(() -> thesisReportService.precheckPlagiarismReport(report.getPublicId(), plagiarismFile))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền thẩm định báo cáo")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verifyNoInteractions(plagiarismReportExtractorService);
    }

    // precheckPlagiarismReport(UUID finalReportPublicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC085", method = "precheckPlagiarismReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of student Nguyễn Văn An; the final report has already been APPROVED",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismFile = PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)",
            exception = "Báo cáo không ở trạng thái chờ thẩm định")
    void UTC085_precheckPlagiarismReport_reportNotPending_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(534L, stage3Topic, FinalReportStatus.APPROVED, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));

        assertThatThrownBy(() -> thesisReportService.precheckPlagiarismReport(report.getPublicId(), plagiarismFile))
                .isInstanceOf(AppException.class)
                .hasMessage("Báo cáo không ở trạng thái chờ thẩm định")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_NOT_PENDING);

        verifyNoInteractions(plagiarismReportExtractorService);
    }

    // precheckPlagiarismReport(UUID finalReportPublicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC086", method = "precheckPlagiarismReport", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Minh Tuấn is the main supervisor of student Nguyễn Văn An; the final report is PENDING; the uploaded file has a .pdf extension but its content cannot be read as a PDF",
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismFile = corrupted file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (2048 bytes)",
            exception = "File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
    void UTC086_precheckPlagiarismReport_unreadablePdf_throwAppException() throws IOException {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 2048L);
        ThesisFinalReport report = buildFinalReport(535L, stage3Topic, FinalReportStatus.PENDING, openDeadline);

        given(authenticationService.getAccountInfo()).willReturn(mainSupervisorAccount);
        given(teacherService.findTeacherByEmail(mainSupervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisFinalReportRepository.findByPublicId(report.getPublicId())).willReturn(Optional.of(report));
        given(plagiarismReportExtractorService.precheck(plagiarismFile, "2251172401"))
                .willThrow(new IOException("Not a PDF"));

        assertThatThrownBy(() -> thesisReportService.precheckPlagiarismReport(report.getPublicId(), plagiarismFile))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_INVALID_FORMAT);
    }

    // precheckPlagiarismReport(UUID finalReportPublicId, MultipartFile plagiarismFile)
    @Test
    @UnitTestCase(id = "UTC087", method = "precheckPlagiarismReport", type = Type.ABNORMAL,
            input = "finalReportPublicId = final report of student Nguyễn Văn An\n" +
                    "plagiarismFile = empty PDF file \"64KTPM1_2251172401_NguyenVanAn.pdf\" (0 bytes)",
            exception = "File tải lên không được để trống")
    void UTC087_precheckPlagiarismReport_emptyFile_throwAppException() {
        MultipartFile plagiarismFile = createFile(VALID_PDF_NAME, 0L);

        assertThatThrownBy(() -> thesisReportService.precheckPlagiarismReport(UUID.randomUUID(), plagiarismFile))
                .isInstanceOf(AppException.class)
                .hasMessage("File tải lên không được để trống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_EMPTY);

        verifyNoInteractions(thesisFinalReportRepository, plagiarismReportExtractorService);
    }
}
