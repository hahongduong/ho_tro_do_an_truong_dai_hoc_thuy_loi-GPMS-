package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.file.DocumentFileValidator;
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
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineAdvisorFeedbackRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineHistoryResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineResponse;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import com.example.tlu_gpms_system.features.outline.mapper.ThesisOutlineMapping;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineHistoryRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.outline.service.helper.OutlineDeadlineHelper;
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
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class ThesisOutlineServiceImplTest {

    private static final String DISQUALIFY_REASON = "Không hoàn thành phê duyệt đề cương đúng hạn";

    @Mock
    private ThesisOutlineRepository thesisOutlineRepository;
    @Mock
    private ThesisOutlineHistoryRepository thesisOutlineHistoryRepository;
    @Mock
    private ThesisTopicRepository thesisTopicRepository;
    @Mock
    private TopicTitleHistoryRepository topicTitleHistoryRepository;
    @Mock
    private ThesisOutlineMapping thesisOutlineMapping;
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

    @InjectMocks
    private ThesisOutlineServiceImpl thesisOutlineService;

    private Account studentAccount;
    private Student student;
    private Account supervisorAccount;
    private Teacher mainSupervisor;
    private Account coSupervisorAccount;
    private Teacher coSupervisor;
    private Account reviewerAccount;
    private Teacher reviewer;
    private Account otherTeacherAccount;
    private Teacher otherTeacher;
    private Semester ongoingSemester;
    private SemesterDeadline openDeadline;
    private SemesterDeadline extendedDeadline;
    private SemesterDeadline completedDeadline;
    private ThesisTopic topic;
    private ThesisOutline outline;

    @BeforeEach
    void setUp() {
        studentAccount = Account.builder()
                .id(1L)
                .email("duc.lt@gmail.com")
                .firstName("Lê Trung")
                .lastName("Đức")
                .status(true)
                .build();
        student = Student.builder()
                .id(10L)
                .publicId(UUID.randomUUID())
                .studentCode("2251172489")
                .batch("K64")
                .className("64KTPM1")
                .account(studentAccount)
                .build();

        supervisorAccount = Account.builder()
                .id(2L)
                .email("minh.nv@tlu.edu.vn")
                .firstName("Nguyễn Văn")
                .lastName("Minh")
                .status(true)
                .build();
        mainSupervisor = Teacher.builder()
                .id(20L)
                .publicId(UUID.randomUUID())
                .teacherCode("GV001")
                .organization("Trường Đại học Thủy lợi")
                .account(supervisorAccount)
                .build();

        coSupervisorAccount = Account.builder()
                .id(3L)
                .email("bao.pq@tlu.edu.vn")
                .firstName("Phạm Quốc")
                .lastName("Bảo")
                .status(true)
                .build();
        coSupervisor = Teacher.builder()
                .id(21L)
                .publicId(UUID.randomUUID())
                .teacherCode("GV002")
                .organization("Trường Đại học Thủy lợi")
                .account(coSupervisorAccount)
                .build();

        reviewerAccount = Account.builder()
                .id(4L)
                .email("hoa.tt@tlu.edu.vn")
                .firstName("Trần Thị")
                .lastName("Hoa")
                .status(true)
                .build();
        reviewer = Teacher.builder()
                .id(22L)
                .publicId(UUID.randomUUID())
                .teacherCode("GV003")
                .organization("Trường Đại học Thủy lợi")
                .account(reviewerAccount)
                .build();

        otherTeacherAccount = Account.builder()
                .id(5L)
                .email("nam.lh@tlu.edu.vn")
                .firstName("Lê Hoàng")
                .lastName("Nam")
                .status(true)
                .build();
        otherTeacher = Teacher.builder()
                .id(23L)
                .publicId(UUID.randomUUID())
                .teacherCode("GV004")
                .organization("Trường Đại học Thủy lợi")
                .account(otherTeacherAccount)
                .build();

        ongoingSemester = Semester.builder()
                .id(100L)
                .publicId(UUID.randomUUID())
                .name("Học kỳ 1 năm học 2025-2026")
                .status(SemesterStatus.ONGOING)
                .build();

        DeadlineTemplate outlineTemplate = DeadlineTemplate.builder()
                .id(1L)
                .name("Nộp đề cương")
                .code("SV_NOP_DE_CUONG")
                .build();

        LocalDateTime now = LocalDateTime.now();
        openDeadline = SemesterDeadline.builder()
                .id(200L)
                .semester(ongoingSemester)
                .template(outlineTemplate)
                .startDate(now.minusDays(5))
                .endDate(now.plusDays(5))
                .status(DeadlineStatus.IN_PROGRESS)
                .build();

        extendedDeadline = SemesterDeadline.builder()
                .id(201L)
                .semester(ongoingSemester)
                .template(outlineTemplate)
                .startDate(now.minusDays(10))
                .endDate(now.plusDays(3))
                .status(DeadlineStatus.EXTENDED)
                .build();

        completedDeadline = SemesterDeadline.builder()
                .id(202L)
                .semester(ongoingSemester)
                .template(outlineTemplate)
                .startDate(now.minusDays(15))
                .endDate(now.minusDays(1))
                .status(DeadlineStatus.COMPLETED)
                .build();

        topic = ThesisTopic.builder()
                .id(300L)
                .publicId(UUID.randomUUID())
                .name("Hệ thống quản lý đồ án tốt nghiệp")
                .student(student)
                .lecturer(mainSupervisor)
                .coLecturer(coSupervisor)
                .semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        outline = ThesisOutline.builder()
                .id(400L)
                .publicId(UUID.randomUUID())
                .thesisTopic(topic)
                .reviewer(reviewer)
                .deadline(openDeadline)
                .status(null)
                .build();
    }

    // Tạo file tài liệu hợp lệ hoặc có kích thước tùy chỉnh không tốn bộ nhớ
    private MultipartFile mockDocumentFile(String filename, long sizeBytes) {
        byte[] content = sizeBytes > 0 ? new byte[]{1} : new byte[0];
        return new MockMultipartFile("file", filename, "application/pdf", content) {
            @Override
            public boolean isEmpty() {
                return sizeBytes <= 0;
            }

            @Override
            public long getSize() {
                return sizeBytes;
            }
        };
    }

    // =========================================================================
    // ===== submitOutline =====
    // =========================================================================

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC001", method = "submitOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is active, has an in-progress thesis topic at confirmed-title stage in Học kỳ 1 năm học 2025-2026, assigned commenting lecturer Trần Thị Hoa, no previous outline submission, and the outline submission window is open",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"  Nộp bản đề cương lần 1  \"\n" +
                    "title = \"  Đề cương hệ thống GPMS  \"",
            returns = "The file is uploaded, the outline is saved with status Pending and title \"Đề cương hệ thống GPMS\", a new Pending submission history is created with note \"Nộp bản đề cương lần 1\", and commenting lecturer Trần Thị Hoa is notified",
            log = "\"Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định.\"")
    void UTC001_submitOutline_firstSubmissionValidWithTitle_saveOutlineAndCreateHistory() {
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        String uploadedUrl = "https://cdn.example.com/64KTPM1_2251172489_LeTrungDuc.pdf";

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);
        given(thesisOutlineMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        thesisOutlineService.submitOutline(file, "  Nộp bản đề cương lần 1  ", "  Đề cương hệ thống GPMS  ");

        verify(cloudinaryFunction).uploadFile(eq(file));

        ArgumentCaptor<ThesisOutline> outlineCaptor = ArgumentCaptor.forClass(ThesisOutline.class);
        verify(thesisOutlineRepository).save(outlineCaptor.capture());
        ThesisOutline savedOutline = outlineCaptor.getValue();
        assertThat(savedOutline.getOutlineFile()).isEqualTo(uploadedUrl);
        assertThat(savedOutline.getTitle()).isEqualTo("Đề cương hệ thống GPMS");
        assertThat(savedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(savedOutline.getSubmittedAt()).isNotNull();

        ArgumentCaptor<ThesisOutlineHistory> historyCaptor = ArgumentCaptor.forClass(ThesisOutlineHistory.class);
        verify(thesisOutlineHistoryRepository).save(historyCaptor.capture());
        ThesisOutlineHistory savedHistory = historyCaptor.getValue();
        assertThat(savedHistory.getThesisOutline()).isSameAs(savedOutline);
        assertThat(savedHistory.getOutlineHistoryFile()).isEqualTo(uploadedUrl);
        assertThat(savedHistory.getSubmissionNote()).isEqualTo("Nộp bản đề cương lần 1");
        assertThat(savedHistory.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(savedHistory.getSubmittedAt()).isNotNull();

        verify(notificationService).pushNotification(
                eq("Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định."),
                eq(reviewerAccount)
        );
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC002", method = "submitOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a confirmed-title thesis topic named \"Hệ thống quản lý đồ án tốt nghiệp\" in Học kỳ 1 năm học 2025-2026, assigned commenting lecturer Trần Thị Hoa, no outline title yet, and the submission window is open",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"   \"\n" +
                    "title = null",
            returns = "The outline inherits the official topic name \"Hệ thống quản lý đồ án tốt nghiệp\" as its title, is saved with status Pending, a new Pending submission history is created with no note, and commenting lecturer Trần Thị Hoa is notified",
            log = "\"Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định.\"")
    void UTC002_submitOutline_stage2BlankNoteNullTitle_inheritTopicName() {
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        String uploadedUrl = "https://cdn.example.com/outline-v1.pdf";

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);
        given(thesisOutlineMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        thesisOutlineService.submitOutline(file, "   ", null);

        ArgumentCaptor<ThesisOutline> outlineCaptor = ArgumentCaptor.forClass(ThesisOutline.class);
        verify(thesisOutlineRepository).save(outlineCaptor.capture());
        assertThat(outlineCaptor.getValue().getOutlineFile()).isEqualTo(uploadedUrl);
        assertThat(outlineCaptor.getValue().getTitle()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp");
        assertThat(outlineCaptor.getValue().getStatus()).isEqualTo(OutlineStatus.PENDING);

        ArgumentCaptor<ThesisOutlineHistory> historyCaptor = ArgumentCaptor.forClass(ThesisOutlineHistory.class);
        verify(thesisOutlineHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getSubmissionNote()).isNull();
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(OutlineStatus.PENDING);

        verify(notificationService).pushNotification(
                eq("Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định."),
                eq(reviewerAccount)
        );
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC003", method = "submitOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has an in-progress topic with assigned main supervisor and official title \"Hệ thống quản lý đồ án tốt nghiệp\" in Học kỳ 1 năm học 2025-2026, no commenting lecturer assigned yet (no ThesisOutline record), and the submission window is open",
            input = "file = valid .doc file named \"64KTPM1_2251172489_LeTrungDuc.doc\" (1024 bytes)\n" +
                    "submissionNote = null\n" +
                    "title = null",
            returns = "A new ThesisOutline is created with reviewer = null, inherits official topic title, and status Pending; a new Pending submission history is created; no notification is sent to reviewer",
            log = "N/A")
    void UTC003_submitOutline_noReviewerAssignedYet_saveOutlineWithNullReviewer() {
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.doc", 1024);
        String uploadedUrl = "https://cdn.example.com/outline-no-reviewer.doc";

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.empty());
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);

        thesisOutlineService.submitOutline(file, null, null);

        ArgumentCaptor<ThesisOutline> outlineCaptor = ArgumentCaptor.forClass(ThesisOutline.class);
        verify(thesisOutlineRepository).save(outlineCaptor.capture());
        ThesisOutline savedOutline = outlineCaptor.getValue();
        assertThat(savedOutline.getReviewer()).isNull();
        assertThat(savedOutline.getTitle()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp");
        assertThat(savedOutline.getOutlineFile()).isEqualTo(uploadedUrl);
        assertThat(savedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);

        ArgumentCaptor<ThesisOutlineHistory> historyCaptor = ArgumentCaptor.forClass(ThesisOutlineHistory.class);
        verify(thesisOutlineHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getOutlineHistoryFile()).isEqualTo(uploadedUrl);
        assertThat(historyCaptor.getValue().getSubmissionNote()).isNull();
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(OutlineStatus.PENDING);

        verify(notificationService, never()).pushNotification(any(), any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC004", method = "submitOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức already has a Pending outline with existing advisor feedback \"Cần bổ sung sơ đồ USE CASE\" and an existing Pending submission history in Học kỳ 1 năm học 2025-2026 while the submission window is open",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (4096 bytes)\n" +
                    "submissionNote = \"Cập nhật lại file trước khi chấm\"\n" +
                    "title = null",
            returns = "The outline file is overwritten while keeping its Pending status and existing advisor feedback, the latest Pending history record is updated in place without creating a duplicate record, and commenting lecturer Trần Thị Hoa is notified",
            log = "\"Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định.\"")
    void UTC004_submitOutline_overwriteWhilePending_updateLatestPendingHistoryInPlace() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setTitle("Đề cương bản 1");
        outline.setOutlineFile("https://cdn.example.com/old.pdf");
        outline.setAdvisorFeedback("Cần bổ sung sơ đồ USE CASE");

        ThesisOutlineHistory existingPendingHistory = ThesisOutlineHistory.builder()
                .id(500L)
                .thesisOutline(outline)
                .outlineHistoryFile("https://cdn.example.com/old.pdf")
                .submissionNote("Nộp lần 1")
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build();

        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 4096);
        String newUrl = "https://cdn.example.com/new.pdf";

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(newUrl);
        given(thesisOutlineRepository.save(outline)).willReturn(outline);
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                outline.getId(), OutlineStatus.PENDING))
                .willReturn(Optional.of(existingPendingHistory));
        given(thesisOutlineMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        thesisOutlineService.submitOutline(file, "Cập nhật lại file trước khi chấm", null);

        verify(thesisOutlineRepository).save(eq(outline));
        assertThat(outline.getOutlineFile()).isEqualTo(newUrl);
        assertThat(outline.getTitle()).isEqualTo("Đề cương bản 1");
        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(outline.getAdvisorFeedback()).isEqualTo("Cần bổ sung sơ đồ USE CASE");

        verify(thesisOutlineHistoryRepository).save(eq(existingPendingHistory));
        assertThat(existingPendingHistory.getOutlineHistoryFile()).isEqualTo(newUrl);
        assertThat(existingPendingHistory.getSubmissionNote()).isEqualTo("Cập nhật lại file trước khi chấm");
        assertThat(existingPendingHistory.getStatus()).isEqualTo(OutlineStatus.PENDING);

        verify(notificationService).pushNotification(
                eq("Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định."),
                eq(reviewerAccount)
        );
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC005", method = "submitOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has an outline in Request Changes status with previous review feedback \"Thiếu mục tiêu\" and advisor feedback \"Sửa phần kiến trúc\" not yet synced to the previous history record, and the submission window is open",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (3072 bytes)\n" +
                    "submissionNote = \"Đã chỉnh sửa theo góp ý\"\n" +
                    "title = \"Đề cương bản sửa\"",
            returns = "The previous advisor feedback is synced to the previous history record, previous review and advisor feedback on the main outline are cleared, the outline moves back to Pending with a new Pending history record, and commenting lecturer Trần Thị Hoa is notified",
            log = "\"Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định.\"")
    void UTC005_submitOutline_resubmitAfterRequestChanges_syncAdvisorFeedbackAndResetOutline() {
        outline.setStatus(OutlineStatus.REQUEST_CHANGES);
        outline.setReviewFeedback("Thiếu mục tiêu");
        outline.setAdvisorFeedback("Sửa phần kiến trúc");
        outline.setReviewedAt(LocalDateTime.now().minusDays(1));

        ThesisOutlineHistory previousHistory = ThesisOutlineHistory.builder()
                .id(501L)
                .thesisOutline(outline)
                .outlineHistoryFile("https://cdn.example.com/v1.pdf")
                .status(OutlineStatus.REQUEST_CHANGES)
                .advisorFeedback(null)
                .submittedAt(LocalDateTime.now().minusDays(2))
                .build();

        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 3072);
        String newUrl = "https://cdn.example.com/v2.pdf";

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(newUrl);
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()))
                .willReturn(Optional.of(previousHistory));
        given(thesisOutlineMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        thesisOutlineService.submitOutline(file, "Đã chỉnh sửa theo góp ý", "Đề cương bản sửa");

        assertThat(previousHistory.getAdvisorFeedback()).isEqualTo("Sửa phần kiến trúc");
        assertThat(outline.getAdvisorFeedback()).isNull();
        assertThat(outline.getReviewFeedback()).isNull();
        assertThat(outline.getReviewedAt()).isNull();
        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(outline.getTitle()).isEqualTo("Đề cương bản sửa");
        assertThat(outline.getOutlineFile()).isEqualTo(newUrl);

        ArgumentCaptor<ThesisOutlineHistory> historyCaptor = ArgumentCaptor.forClass(ThesisOutlineHistory.class);
        verify(thesisOutlineHistoryRepository, times(2)).save(historyCaptor.capture());
        List<ThesisOutlineHistory> savedHistories = historyCaptor.getAllValues();
        assertThat(savedHistories.get(0)).isSameAs(previousHistory);
        ThesisOutlineHistory newHistory = savedHistories.get(1);
        assertThat(newHistory.getOutlineHistoryFile()).isEqualTo(newUrl);
        assertThat(newHistory.getSubmissionNote()).isEqualTo("Đã chỉnh sửa theo góp ý");
        assertThat(newHistory.getStatus()).isEqualTo(OutlineStatus.PENDING);

        verify(notificationService).pushNotification(
                eq("Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định."),
                eq(reviewerAccount)
        );
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC006", method = "submitOutline", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has an eligible confirmed-title topic with assigned commenting lecturer Trần Thị Hoa and the submission window is open",
            input = "file = valid .docx file named \"64KTPM1_2251172489_LeTrungDuc.docx\" (10,485,759 bytes, 1 byte below 10 MB)\n" +
                    "submissionNote = \"Bản nộp tối đa\"\n" +
                    "title = 500-character string",
            returns = "The file and 500-character title are accepted, the outline is saved with status Pending, a new Pending history record is created, and commenting lecturer Trần Thị Hoa is notified",
            log = "\"Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định.\"")
    void UTC006_submitOutline_maxValidFileSizeAnd500CharTitle_succeed() {
        long maxAllowedSize = DocumentFileValidator.MAX_DOCUMENT_FILE_SIZE_BYTES - 1;
        String title500 = "A".repeat(500);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.docx", maxAllowedSize);
        String uploadedUrl = "https://cdn.example.com/max-valid.docx";

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);
        given(thesisOutlineMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        thesisOutlineService.submitOutline(file, "Bản nộp tối đa", title500);

        verify(cloudinaryFunction).uploadFile(eq(file));
        assertThat(outline.getOutlineFile()).isEqualTo(uploadedUrl);
        assertThat(outline.getTitle()).hasSize(500).isEqualTo(title500);
        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        verify(thesisOutlineRepository).save(eq(outline));

        ArgumentCaptor<ThesisOutlineHistory> historyCaptor = ArgumentCaptor.forClass(ThesisOutlineHistory.class);
        verify(thesisOutlineHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getOutlineHistoryFile()).isEqualTo(uploadedUrl);
        assertThat(historyCaptor.getValue().getSubmissionNote()).isEqualTo("Bản nộp tối đa");
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(OutlineStatus.PENDING);

        verify(notificationService).pushNotification(
                eq("Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định."),
                eq(reviewerAccount)
        );
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC007", method = "submitOutline", type = Type.ABNORMAL,
            input = "file = null\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "File đề cương tải lên không được để trống")
    void UTC007_submitOutline_nullFile_throwOutlineFileEmpty() {
        assertThatThrownBy(() -> thesisOutlineService.submitOutline(null, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_FILE_EMPTY.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_FILE_EMPTY);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC008", method = "submitOutline", type = Type.ABNORMAL,
            input = "file = .xlsx file named \"64KTPM1_2251172489_LeTrungDuc.xlsx\" (1024 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "File đề cương chỉ hỗ trợ định dạng .doc, .docx hoặc .pdf")
    void UTC008_submitOutline_invalidExtension_throwOutlineFileInvalidFormat() {
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.xlsx", 1024);

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_FILE_INVALID_FORMAT.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_FILE_INVALID_FORMAT);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC009", method = "submitOutline", type = Type.ABNORMAL,
            input = "file = .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (10,485,760 bytes, exactly 10 MB)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "Dung lượng file đề cương phải nhỏ hơn 10 MB")
    void UTC009_submitOutline_fileSizeAt10MB_throwOutlineFileTooLarge() {
        MultipartFile file = mockDocumentFile(
                "64KTPM1_2251172489_LeTrungDuc.pdf",
                DocumentFileValidator.MAX_DOCUMENT_FILE_SIZE_BYTES
        );

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_FILE_TOO_LARGE.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_FILE_TOO_LARGE);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC010", method = "submitOutline", type = Type.ABNORMAL,
            input = "file = .pdf file named \"decuong.pdf\" (2048 bytes, does not follow Tenlop_MaSV_HoVaTen)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)")
    void UTC010_submitOutline_invalidFileNameFormat_throwDocumentFileNameInvalid() {
        MultipartFile file = mockDocumentFile("decuong.pdf", 2048);

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.DOCUMENT_FILE_NAME_INVALID.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DOCUMENT_FILE_NAME_INVALID);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC011", method = "submitOutline", type = Type.ABNORMAL,
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = 501-character string",
            exception = "Tiêu đề đề cương không được vượt quá 500 ký tự")
    void UTC011_submitOutline_titleExceeds500Chars_throwOutlineTitleTooLong() {
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        String title501 = "A".repeat(501);

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", title501))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_TITLE_TOO_LONG.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_TITLE_TOO_LONG);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC012", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's account is locked",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "Tài khoản của bạn đang bị khóa hoặc ngưng hoạt động")
    void UTC012_submitOutline_lockedAccount_throwForbidden() {
        studentAccount.setStatus(false);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản của bạn đang bị khóa hoặc ngưng hoạt động")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC013", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is active, and no semester is currently ongoing",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC013_submitOutline_noOngoingSemester_throwCurrentSemesterNotFound() {
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of());

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.CURRENT_SEMESTER_NOT_FOUND.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC014", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is active, Học kỳ 1 năm học 2025-2026 is ongoing, but the student is not enrolled in any thesis topic in this semester",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
    void UTC014_submitOutline_studentNotInSemesterTopic_throwForbidden() {
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC015", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic in Học kỳ 1 năm học 2025-2026 has been disqualified",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "Đề tài không ở trạng thái đang thực hiện")
    void UTC015_submitOutline_disqualifiedTopic_throwTopicNotInProgress() {
        topic.setStatus(TopicStatus.DISQUALIFIED);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.TOPIC_NOT_IN_PROGRESS.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NOT_IN_PROGRESS);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC016", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic in Học kỳ 1 năm học 2025-2026 is still at the advisor registration stage (advisor not assigned yet)",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "Đề tài không ở giai đoạn nộp hoặc thẩm định đề cương")
    void UTC016_submitOutline_topicBeforeAdvisorAssigned_throwOutlineStageInvalid() {
        topic.setCurrentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_STAGE_INVALID.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_STAGE_INVALID);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC017", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức has an in-progress thesis topic with assigned supervisor in Học kỳ 1 năm học 2025-2026, but the official topic title is still null",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "Đề tài chưa có tên chính thức, vui lòng chốt tên đề tài trước khi nộp đề cương")
    void UTC017_submitOutline_topicTitleNull_throwOutlineTopicTitleRequired() {
        topic.setName(null);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_TOPIC_TITLE_REQUIRED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_TOPIC_TITLE_REQUIRED);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC018", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's outline in Học kỳ 1 năm học 2025-2026 has already been approved",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp lại\"\n" +
                    "title = \"Đề cương\"",
            exception = "Đề cương đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại")
    void UTC018_submitOutline_outlineAlreadyApproved_throwOutlineAlreadyFinalized() {
        outline.setStatus(OutlineStatus.APPROVED);
        topic.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp lại", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_ALREADY_FINALIZED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_ALREADY_FINALIZED);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC019", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic has already moved past confirmed-title stage to outline-approved stage while the outline status is still Pending",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp lại\"\n" +
                    "title = \"Đề cương\"",
            exception = "Đề tài không ở giai đoạn nộp hoặc thẩm định đề cương")
    void UTC019_submitOutline_topicBeyondStage2_throwOutlineStageInvalid() {
        topic.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        outline.setStatus(OutlineStatus.PENDING);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp lại", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_STAGE_INVALID.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_STAGE_INVALID);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC020", method = "submitOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has an eligible topic with assigned commenting lecturer Trần Thị Hoa, but no outline submission deadline is configured for Học kỳ 1 năm học 2025-2026 (no time limit)",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            returns = "The submission is accepted without a time limit: the file is uploaded and the outline is saved with status Pending and no linked deadline",
            log = "\"Sinh viên Lê Trung Đức đã nộp đề cương chờ bạn thẩm định.\"")
    void UTC020_submitOutline_deadlineNotConfigured_saveOutlineWithoutTimeLimit() {
        outline.setDeadline(null);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        String uploadedUrl = "https://cdn.example.com/64KTPM1_2251172489_LeTrungDuc.pdf";
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.empty());
        given(cloudinaryFunction.uploadFile(file)).willReturn(uploadedUrl);
        given(thesisOutlineMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương");

        verify(cloudinaryFunction).uploadFile(eq(file));
        ArgumentCaptor<ThesisOutline> outlineCaptor = ArgumentCaptor.forClass(ThesisOutline.class);
        verify(thesisOutlineRepository).save(outlineCaptor.capture());
        ThesisOutline savedOutline = outlineCaptor.getValue();
        assertThat(savedOutline.getOutlineFile()).isEqualTo(uploadedUrl);
        assertThat(savedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(savedOutline.getDeadline()).isNull();
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC021", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "The outline deadline in Học kỳ 1 năm học 2025-2026 is in Extended status (grading extension period, student submission is closed)",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp muộn\"\n" +
                    "title = \"Đề cương\"",
            exception = "Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc")
    void UTC021_submitOutline_deadlineExtended_throwSubmissionDeadlineClosed() {
        outline.setDeadline(extendedDeadline);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp muộn", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC022", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "The outline submission deadline in Học kỳ 1 năm học 2025-2026 has already passed its end date",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp quá hạn\"\n" +
                    "title = \"Đề cương\"",
            exception = "Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc")
    void UTC022_submitOutline_deadlinePastEndDate_throwSubmissionDeadlineClosed() {
        SemesterDeadline expiredDeadline = SemesterDeadline.builder()
                .id(205L)
                .semester(ongoingSemester)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusHours(1))
                .status(DeadlineStatus.IN_PROGRESS)
                .build();
        outline.setDeadline(expiredDeadline);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp quá hạn", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // =========================================================================
    // ===== reviewOutline =====
    // =========================================================================

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "reviewOutline", type = Type.NORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline; the topic is in progress with an officially confirmed title, no pending title change request, and the submission/review window is open",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"  Đề cương rõ ràng, đạt yêu cầu  \"}",
            returns = "The outline and its latest Pending history are updated to Approved with feedback \"Đề cương rõ ràng, đạt yêu cầu\", the thesis topic advances to the Outline Approved stage, and student Lê Trung Đức is notified",
            log = "\"Đề cương của bạn đã được giảng viên nhận xét phê duyệt ĐẠT. Nhận xét: Đề cương rõ ràng, đạt yêu cầu\"")
    void UTC023_reviewOutline_approveConfirmedTopic_approveOutlineAndAdvanceTopicStage() {
        outline.setStatus(OutlineStatus.PENDING);
        ThesisOutlineHistory pendingHistory = ThesisOutlineHistory.builder()
                .id(510L)
                .thesisOutline(outline)
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(5))
                .build();
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("  Đề cương rõ ràng, đạt yêu cầu  ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                outline.getId(), OutlineStatus.PENDING))
                .willReturn(Optional.of(pendingHistory));

        thesisOutlineService.reviewOutline(outline.getPublicId(), request);

        assertThat(pendingHistory.getReviewer()).isSameAs(reviewer);
        assertThat(pendingHistory.getReviewFeedback()).isEqualTo("Đề cương rõ ràng, đạt yêu cầu");
        assertThat(pendingHistory.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(pendingHistory.getReviewedAt()).isNotNull();
        verify(thesisOutlineHistoryRepository).save(eq(pendingHistory));

        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(outline.getReviewFeedback()).isEqualTo("Đề cương rõ ràng, đạt yêu cầu");
        assertThat(outline.getReviewedAt()).isNotNull();
        verify(thesisOutlineRepository).save(eq(outline));

        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        verify(thesisTopicRepository).save(eq(topic));

        verify(notificationService).pushNotification(
                eq("Đề cương của bạn đã được giảng viên nhận xét phê duyệt ĐẠT. Nhận xét: Đề cương rõ ràng, đạt yêu cầu"),
                eq(studentAccount)
        );
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "reviewOutline", type = Type.NORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline; the topic is at advisor-assigned stage in Học kỳ 1 năm học 2025-2026 and the normal submission window is open",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: REQUEST_CHANGES, feedback: \"Cần bổ sung phạm vi đề tài\"}",
            returns = "The outline and its latest Pending history are updated to Request Changes with feedback \"Cần bổ sung phạm vi đề tài\", the topic stage and status remain unchanged, and student Lê Trung Đức is notified",
            log = "\"Đề cương của bạn cần chỉnh sửa theo góp ý của giảng viên nhận xét. Vui lòng sửa và nộp lại trước hạn. Nhận xét: Cần bổ sung phạm vi đề tài\"")
    void UTC024_reviewOutline_requestChangesAtStage1_updateOutlineKeepTopicUnchanged() {
        topic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        outline.setStatus(OutlineStatus.PENDING);
        ThesisOutlineHistory pendingHistory = ThesisOutlineHistory.builder()
                .id(511L)
                .thesisOutline(outline)
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(3))
                .build();
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REQUEST_CHANGES)
                .feedback("Cần bổ sung phạm vi đề tài")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                outline.getId(), OutlineStatus.PENDING))
                .willReturn(Optional.of(pendingHistory));

        thesisOutlineService.reviewOutline(outline.getPublicId(), request);

        assertThat(pendingHistory.getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(pendingHistory.getReviewFeedback()).isEqualTo("Cần bổ sung phạm vi đề tài");
        verify(thesisOutlineHistoryRepository).save(eq(pendingHistory));

        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(outline.getReviewFeedback()).isEqualTo("Cần bổ sung phạm vi đề tài");
        verify(thesisOutlineRepository).save(eq(outline));

        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(thesisTopicRepository, never()).save(any());

        verify(notificationService).pushNotification(
                eq("Đề cương của bạn cần chỉnh sửa theo góp ý của giảng viên nhận xét. Vui lòng sửa và nộp lại trước hạn. Nhận xét: Cần bổ sung phạm vi đề tài"),
                eq(studentAccount)
        );
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "reviewOutline", type = Type.NORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline; the outline deadline is in Extended grading period in Học kỳ 1 năm học 2025-2026",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: REJECTED, feedback: \"Nội dung không đạt yêu cầu tối thiểu\"}",
            returns = "The outline and its latest Pending history are updated to Rejected, the thesis topic is disqualified with reason \"Không hoàn thành phê duyệt đề cương đúng hạn\", and student Lê Trung Đức is notified",
            log = "\"Đề cương của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này. Nhận xét: Nội dung không đạt yêu cầu tối thiểu\"")
    void UTC025_reviewOutline_rejectDuringExtendedPeriod_rejectOutlineAndDisqualifyTopic() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setDeadline(extendedDeadline);
        ThesisOutlineHistory pendingHistory = ThesisOutlineHistory.builder()
                .id(512L)
                .thesisOutline(outline)
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusDays(2))
                .build();
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REJECTED)
                .feedback("Nội dung không đạt yêu cầu tối thiểu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                outline.getId(), OutlineStatus.PENDING))
                .willReturn(Optional.of(pendingHistory));

        thesisOutlineService.reviewOutline(outline.getPublicId(), request);

        assertThat(pendingHistory.getStatus()).isEqualTo(OutlineStatus.REJECTED);
        assertThat(pendingHistory.getReviewFeedback()).isEqualTo("Nội dung không đạt yêu cầu tối thiểu");
        verify(thesisOutlineHistoryRepository).save(eq(pendingHistory));

        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.REJECTED);
        assertThat(outline.getReviewFeedback()).isEqualTo("Nội dung không đạt yêu cầu tối thiểu");
        verify(thesisOutlineRepository).save(eq(outline));

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topic.getDisqualificationReason()).isEqualTo(DISQUALIFY_REASON);
        verify(thesisTopicRepository).save(eq(topic));

        verify(notificationService).pushNotification(
                eq("Đề cương của bạn không đạt trong đợt gia hạn chấm. Đồ án đã bị đình chỉ trong học kỳ này. Nhận xét: Nội dung không đạt yêu cầu tối thiểu"),
                eq(studentAccount)
        );
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "reviewOutline", type = Type.ABNORMAL,
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: null, feedback: \"Đạt yêu cầu\"}",
            exception = "Vui lòng chọn kết quả thẩm định đề cương")
    void UTC026_reviewOutline_nullDecision_throwOutlineDecisionNull() {
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(null)
                .feedback("Đạt yêu cầu")
                .build();

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_DECISION_NULL.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_DECISION_NULL);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "reviewOutline", type = Type.ABNORMAL,
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"   \"}",
            exception = "Vui lòng nhập ý kiến nhận xét đề cương")
    void UTC027_reviewOutline_blankFeedback_throwOutlineFeedbackEmpty() {
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("   ")
                .build();

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_FEEDBACK_EMPTY.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_FEEDBACK_EMPTY);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Hoa is logged in, and no outline matches the provided identifier",
            input = "outlinePublicId = non-existent outline identifier\n" +
                    "request = {decision: APPROVED, feedback: \"Đạt yêu cầu\"}",
            exception = "Không tìm thấy thông tin đề cương đồ án")
    void UTC028_reviewOutline_outlineNotFound_throwThesisOutlineNotFound() {
        UUID missingId = UUID.randomUUID();
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(missingId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(missingId, request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_OUTLINE_NOT_FOUND);

        verify(thesisOutlineRepository).findByPublicId(eq(missingId));
        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Hoàng Nam is logged in, while commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's outline",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"Đạt yêu cầu\"}",
            exception = "Bạn không phải giảng viên nhận xét được phân công cho đề cương này")
    void UTC029_reviewOutline_notAssignedReviewer_throwForbidden() {
        outline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(otherTeacherAccount);
        given(teacherService.findTeacherByEmail(otherTeacherAccount.getEmail())).willReturn(Optional.of(otherTeacher));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không phải giảng viên nhận xét được phân công cho đề cương này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline, but Học kỳ 1 năm học 2025-2026 has already ended",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"Đạt yêu cầu\"}",
            exception = "Học kỳ không còn trong thời gian thẩm định đề cương")
    void UTC030_reviewOutline_semesterCompleted_throwForbidden() {
        ongoingSemester.setStatus(SemesterStatus.COMPLETED);
        outline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Học kỳ không còn trong thời gian thẩm định đề cương")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's outline, which is currently in Request Changes status rather than Pending",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"Đạt yêu cầu\"}",
            exception = "Đề cương không ở trạng thái chờ thẩm định")
    void UTC031_reviewOutline_outlineNotPending_throwOutlineNotPending() {
        outline.setStatus(OutlineStatus.REQUEST_CHANGES);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_NOT_PENDING.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_NOT_PENDING);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline, but the outline grading deadline has already closed",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"Đạt yêu cầu\"}",
            exception = "Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn")
    void UTC032_reviewOutline_gradingDeadlineClosed_throwOutlineGradingClosed() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setDeadline(completedDeadline);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_GRADING_CLOSED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_GRADING_CLOSED);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline while the normal student submission period is still open",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: REJECTED, feedback: \"Không đạt\"}",
            exception = "Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)")
    void UTC033_reviewOutline_rejectedDuringSubmissionPeriod_throwInvalidDecision() {
        outline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REJECTED)
                .feedback("Không đạt")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_DECISION_INVALID_IN_SUBMISSION_PERIOD.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_DECISION_INVALID_IN_SUBMISSION_PERIOD);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline while the deadline is in Extended grading period",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: REQUEST_CHANGES, feedback: \"Sửa lại chương 2\"}",
            exception = "Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)")
    void UTC034_reviewOutline_requestChangesDuringExtendedPeriod_throwInvalidDecision() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setDeadline(extendedDeadline);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REQUEST_CHANGES)
                .feedback("Sửa lại chương 2")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline, but the thesis topic is still at advisor-assigned stage (topic title not confirmed by supervisor yet)",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"Đạt yêu cầu\"}",
            exception = "Tên đề tài chưa được GVHD xác nhận, chưa thể duyệt đạt đề cương")
    void UTC035_reviewOutline_approveWhenTopicStage1_throwTopicTitleNotConfirmed() {
        topic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        outline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_TOPIC_TITLE_NOT_CONFIRMED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_TOPIC_TITLE_NOT_CONFIRMED);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline; the topic is at confirmed-title stage but still has a Pending title change request awaiting supervisor approval",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"Đạt yêu cầu\"}",
            exception = "Tên đề tài chưa được GVHD xác nhận, chưa thể duyệt đạt đề cương")
    void UTC036_reviewOutline_approveWhenPendingTitleChangeExists_throwTopicTitleNotConfirmed() {
        outline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(true);

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_TOPIC_TITLE_NOT_CONFIRMED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_TOPIC_TITLE_NOT_CONFIRMED);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // =========================================================================
    // ===== writeAdvisorFeedback =====
    // =========================================================================

    // writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "writeAdvisorFeedback", type = Type.NORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; student Lê Trung Đức has submitted a Pending outline in Học kỳ 1 năm học 2025-2026 while the outline grading window is open",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: \"  Cần làm rõ phần đánh giá thực nghiệm  \"}",
            returns = "The trimmed advisor feedback \"Cần làm rõ phần đánh giá thực nghiệm\" is saved on both the outline (without changing its Pending status) and the latest submission history, and student Lê Trung Đức is notified",
            log = "\"GVHD đã nhận xét đề cương của bạn.\"")
    void UTC037_writeAdvisorFeedback_mainSupervisorValid_saveFeedbackAndNotifyStudent() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setOutlineFile("https://cdn.example.com/outline.pdf");
        ThesisOutlineHistory latestHistory = ThesisOutlineHistory.builder()
                .id(520L)
                .thesisOutline(outline)
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(4))
                .build();
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("  Cần làm rõ phần đánh giá thực nghiệm  ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(supervisorAccount);
        given(teacherService.findTeacherByEmail(supervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()))
                .willReturn(Optional.of(latestHistory));

        thesisOutlineService.writeAdvisorFeedback(outline.getPublicId(), request);

        assertThat(outline.getAdvisorFeedback()).isEqualTo("Cần làm rõ phần đánh giá thực nghiệm");
        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        verify(thesisOutlineRepository).save(eq(outline));

        assertThat(latestHistory.getAdvisorFeedback()).isEqualTo("Cần làm rõ phần đánh giá thực nghiệm");
        verify(thesisOutlineHistoryRepository).save(eq(latestHistory));

        verify(notificationService).pushNotification(
                eq("GVHD đã nhận xét đề cương của bạn."),
                eq(studentAccount)
        );
    }

    // writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "writeAdvisorFeedback", type = Type.NORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; student Lê Trung Đức has submitted a Pending outline and the deadline is in Extended grading period in Học kỳ 1 năm học 2025-2026",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: \"Đồng ý với hướng triển khai\"}",
            returns = "The advisor feedback \"Đồng ý với hướng triển khai\" is saved on both the outline and the latest submission history during the extended grading window, and student Lê Trung Đức is notified",
            log = "\"GVHD đã nhận xét đề cương của bạn.\"")
    void UTC038_writeAdvisorFeedback_duringExtendedGradingWindow_succeed() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setOutlineFile("https://cdn.example.com/outline.pdf");
        outline.setDeadline(extendedDeadline);
        ThesisOutlineHistory latestHistory = ThesisOutlineHistory.builder()
                .id(521L)
                .thesisOutline(outline)
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusDays(2))
                .build();
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Đồng ý với hướng triển khai")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(supervisorAccount);
        given(teacherService.findTeacherByEmail(supervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()))
                .willReturn(Optional.of(latestHistory));

        thesisOutlineService.writeAdvisorFeedback(outline.getPublicId(), request);

        assertThat(outline.getAdvisorFeedback()).isEqualTo("Đồng ý với hướng triển khai");
        verify(thesisOutlineRepository).save(eq(outline));
        assertThat(latestHistory.getAdvisorFeedback()).isEqualTo("Đồng ý với hướng triển khai");
        verify(thesisOutlineHistoryRepository).save(eq(latestHistory));
        verify(notificationService).pushNotification(
                eq("GVHD đã nhận xét đề cương của bạn."),
                eq(studentAccount)
        );
    }

    // writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC039", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: \"   \"}",
            exception = "Vui lòng nhập ý kiến nhận xét đề cương")
    void UTC039_writeAdvisorFeedback_blankFeedback_throwOutlineFeedbackEmpty() {
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("   ")
                .build();

        assertThatThrownBy(() -> thesisOutlineService.writeAdvisorFeedback(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_FEEDBACK_EMPTY.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_FEEDBACK_EMPTY);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC040", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in, and no outline matches the provided identifier",
            input = "outlinePublicId = non-existent outline identifier\n" +
                    "request = {feedback: \"Góp ý đề cương\"}",
            exception = "Không tìm thấy thông tin đề cương đồ án")
    void UTC040_writeAdvisorFeedback_outlineNotFound_throwThesisOutlineNotFound() {
        UUID missingId = UUID.randomUUID();
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Góp ý đề cương")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(supervisorAccount);
        given(teacherService.findTeacherByEmail(supervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisOutlineRepository.findByPublicId(missingId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisOutlineService.writeAdvisorFeedback(missingId, request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_OUTLINE_NOT_FOUND);

        verify(thesisOutlineRepository).findByPublicId(eq(missingId));
        verify(thesisOutlineRepository, never()).save(any());
    }

    // writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC041", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            precondition = "Co-supervisor Phạm Quốc Bảo (view-only) is logged in and attempts to write advisor feedback on student Lê Trung Đức's outline",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: \"Góp ý từ đồng hướng dẫn\"}",
            exception = "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền ghi nhận xét đề cương")
    void UTC041_writeAdvisorFeedback_coSupervisorOnly_throwForbidden() {
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Góp ý từ đồng hướng dẫn")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(coSupervisorAccount);
        given(teacherService.findTeacherByEmail(coSupervisorAccount.getEmail())).willReturn(Optional.of(coSupervisor));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.writeAdvisorFeedback(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền ghi nhận xét đề cương")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC042", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Hoàng Nam is not a supervisor of student Lê Trung Đức's thesis topic",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: \"Góp ý ngoài đề tài\"}",
            exception = "Bạn không có quyền nhận xét đề cương của đề tài này")
    void UTC042_writeAdvisorFeedback_unrelatedLecturer_throwForbidden() {
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Góp ý ngoài đề tài")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(otherTeacherAccount);
        given(teacherService.findTeacherByEmail(otherTeacherAccount.getEmail())).willReturn(Optional.of(otherTeacher));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.writeAdvisorFeedback(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền nhận xét đề cương của đề tài này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC043", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in, but student Lê Trung Đức has not submitted any outline file yet",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: \"Góp ý sớm\"}",
            exception = "Sinh viên chưa nộp file đề cương")
    void UTC043_writeAdvisorFeedback_outlineNotSubmitted_throwOutlineNotSubmitted() {
        outline.setStatus(null);
        outline.setOutlineFile(null);
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Góp ý sớm")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(supervisorAccount);
        given(teacherService.findTeacherByEmail(supervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.writeAdvisorFeedback(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_NOT_SUBMITTED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_NOT_SUBMITTED);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request)
    @Test
    @UnitTestCase(id = "UTC044", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in and student Lê Trung Đức has submitted an outline, but the outline grading window has closed",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {feedback: \"Góp ý sau hạn\"}",
            exception = "Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn")
    void UTC044_writeAdvisorFeedback_gradingWindowClosed_throwOutlineGradingClosed() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setOutlineFile("https://cdn.example.com/outline.pdf");
        outline.setDeadline(completedDeadline);
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Góp ý sau hạn")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(supervisorAccount);
        given(teacherService.findTeacherByEmail(supervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.writeAdvisorFeedback(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_GRADING_CLOSED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_GRADING_CLOSED);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // =========================================================================
    // ===== getMyOutline =====
    // =========================================================================

    // getMyOutline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC045", method = "getMyOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in, Học kỳ 1 năm học 2025-2026 is ongoing with an open outline deadline, and the student has a submitted outline with 1 submission history record",
            input = "semesterPublicId = null",
            returns = "Returns the student's outline details with 1 history record, review and advisor feedback permissions disabled, and deadline status OPEN")
    void UTC045_getMyOutline_ongoingSemesterWithOutlineAndHistory_returnFullResponse() {
        outline.setStatus(OutlineStatus.PENDING);
        ThesisOutlineHistory historyEntity = ThesisOutlineHistory.builder()
                .id(530L)
                .thesisOutline(outline)
                .status(OutlineStatus.PENDING)
                .build();
        ThesisOutlineHistoryResponse historyResp = ThesisOutlineHistoryResponse.builder()
                .publicId(historyEntity.getPublicId())
                .status(OutlineStatus.PENDING)
                .build();
        ThesisOutlineResponse expectedResp = ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .status(OutlineStatus.PENDING)
                .deadlineStatus("OPEN")
                .histories(List.of(historyResp))
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.of(outline));
        given(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()))
                .willReturn(List.of(historyEntity));
        given(thesisOutlineMapping.toHistoryResponse(historyEntity)).willReturn(historyResp);
        given(thesisOutlineMapping.toResponse(eq(outline), eq(List.of(historyResp)), eq(false), eq(false), any()))
                .willReturn(expectedResp);

        ThesisOutlineResponse result = thesisOutlineService.getMyOutline(null);

        assertThat(result).isSameAs(expectedResp);
        ArgumentCaptor<OutlineDeadlineHelper.DeadlineSnapshot> deadlineCaptor =
                ArgumentCaptor.forClass(OutlineDeadlineHelper.DeadlineSnapshot.class);
        verify(thesisOutlineMapping).toResponse(
                eq(outline), eq(List.of(historyResp)), eq(false), eq(false), deadlineCaptor.capture());
        assertThat(deadlineCaptor.getValue().deadlineStatus()).isEqualTo("OPEN");
        assertThat(deadlineCaptor.getValue().deadlineActive()).isTrue();
        assertThat(deadlineCaptor.getValue().deadlineName()).isEqualTo("Nộp đề cương");
    }

    // getMyOutline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC046", method = "getMyOutline", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in, has a thesis topic in Học kỳ 1 năm học 2025-2026 but no outline record yet, and the outline deadline is in Extended status",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Returns outline overview built from the student's topic with no outline submission and deadline status EXTENDED")
    void UTC046_getMyOutline_specificSemesterTopicWithoutOutline_returnTopicAndExtendedDeadline() {
        ThesisOutlineResponse expectedResp = ThesisOutlineResponse.builder()
                .topicPublicId(topic.getPublicId())
                .topicName(topic.getName())
                .deadlineStatus("EXTENDED")
                .histories(List.of())
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(thesisOutlineRepository.findByThesisTopicId(topic.getId())).willReturn(Optional.empty());
        given(thesisOutlineMapping.toResponseFromTopicAndDeadline(eq(topic), any())).willReturn(expectedResp);

        ThesisOutlineResponse result = thesisOutlineService.getMyOutline(ongoingSemester.getPublicId());

        assertThat(result).isSameAs(expectedResp);
        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        ArgumentCaptor<OutlineDeadlineHelper.DeadlineSnapshot> deadlineCaptor =
                ArgumentCaptor.forClass(OutlineDeadlineHelper.DeadlineSnapshot.class);
        verify(thesisOutlineMapping).toResponseFromTopicAndDeadline(eq(topic), deadlineCaptor.capture());
        assertThat(deadlineCaptor.getValue().deadlineStatus()).isEqualTo("EXTENDED");
    }

    // getMyOutline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC047", method = "getMyOutline", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức is logged in, has no thesis topic in Học kỳ 1 năm học 2025-2026, and no outline deadline is configured for that semester",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "Returns an empty outline response without topic information and deadline status NOT_CONFIGURED")
    void UTC047_getMyOutline_noTopicAndNoDeadline_returnEmptyResponseWithNotConfiguredDeadline() {
        ThesisOutlineResponse expectedResp = ThesisOutlineResponse.builder()
                .deadlineStatus("NOT_CONFIGURED")
                .histories(List.of())
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.empty());
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());
        given(thesisOutlineMapping.toResponseFromTopicAndDeadline(isNull(), any())).willReturn(expectedResp);

        ThesisOutlineResponse result = thesisOutlineService.getMyOutline(ongoingSemester.getPublicId());

        assertThat(result).isSameAs(expectedResp);
        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        ArgumentCaptor<OutlineDeadlineHelper.DeadlineSnapshot> deadlineCaptor =
                ArgumentCaptor.forClass(OutlineDeadlineHelper.DeadlineSnapshot.class);
        verify(thesisOutlineMapping).toResponseFromTopicAndDeadline(isNull(), deadlineCaptor.capture());
        assertThat(deadlineCaptor.getValue().deadlineStatus()).isEqualTo("NOT_CONFIGURED");
    }

    // getMyOutline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC048", method = "getMyOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is logged in, and 2 semesters are marked as ongoing at the same time",
            input = "semesterPublicId = null",
            exception = "Có nhiều hơn một học kỳ đang diễn ra")
    void UTC048_getMyOutline_multipleOngoingSemesters_throwSemesterConfigInvalid() {
        Semester secondSemester = Semester.builder()
                .id(101L)
                .publicId(UUID.randomUUID())
                .name("Học kỳ 2 năm học 2025-2026")
                .status(SemesterStatus.ONGOING)
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester, secondSemester));

        assertThatThrownBy(() -> thesisOutlineService.getMyOutline(null))
                .isInstanceOf(AppException.class)
                .hasMessage("Có nhiều hơn một học kỳ đang diễn ra")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_CONFIG_INVALID);
    }

    // getMyOutline(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC049", method = "getMyOutline", type = Type.ABNORMAL,
            precondition = "No authenticated user account can be resolved from the current session",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            exception = "Không xác định được tài khoản đăng nhập")
    void UTC049_getMyOutline_unauthenticatedAccountNull_throwUnauthorized() {
        given(authenticationService.getAccountInfo()).willReturn(null);

        assertThatThrownBy(() -> thesisOutlineService.getMyOutline(ongoingSemester.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Không xác định được tài khoản đăng nhập")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    // =========================================================================
    // ===== getOutlinesForReviewer =====
    // =========================================================================

    // getOutlinesForReviewer(UUID semesterPublicId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC050", method = "getOutlinesForReviewer", type = Type.NORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is logged in and is assigned 1 Pending outline in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = PENDING",
            returns = "Returns a list containing 1 Pending outline with review permission enabled and advisor feedback permission disabled")
    void UTC050_getOutlinesForReviewer_validSemesterAndStatus_returnAssignedOutlines() {
        outline.setStatus(OutlineStatus.PENDING);
        ThesisOutlineResponse resp = ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .status(OutlineStatus.PENDING)
                .canReview(true)
                .canWriteAdvisorFeedback(false)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisOutlineRepository.findForReviewerView(
                reviewer.getId(), ongoingSemester.getPublicId(), OutlineStatus.PENDING))
                .willReturn(List.of(outline));
        given(thesisOutlineMapping.toResponse(outline, null, true, false)).willReturn(resp);

        List<ThesisOutlineResponse> result = thesisOutlineService.getOutlinesForReviewer(
                ongoingSemester.getPublicId(), OutlineStatus.PENDING);

        assertThat(result).containsExactly(resp);
        verify(thesisOutlineRepository).findForReviewerView(
                eq(reviewer.getId()), eq(ongoingSemester.getPublicId()), eq(OutlineStatus.PENDING));
        verify(thesisOutlineMapping).toResponse(eq(outline), isNull(), eq(true), eq(false));
    }

    // getOutlinesForReviewer(UUID semesterPublicId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC051", method = "getOutlinesForReviewer", type = Type.BOUNDARY,
            precondition = "Commenting lecturer Trần Thị Hoa is logged in, Học kỳ 1 năm học 2025-2026 is ongoing, and no outlines are assigned to the lecturer",
            input = "semesterPublicId = null\n" +
                    "status = null",
            returns = "Returns an empty list of outlines")
    void UTC051_getOutlinesForReviewer_nullSemesterNullStatusEmptyList_returnEmptyList() {
        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisOutlineRepository.findForReviewerView(reviewer.getId(), ongoingSemester.getPublicId(), null))
                .willReturn(List.of());

        List<ThesisOutlineResponse> result = thesisOutlineService.getOutlinesForReviewer(null, null);

        assertThat(result).isEmpty();
        verify(thesisOutlineRepository).findForReviewerView(
                eq(reviewer.getId()), eq(ongoingSemester.getPublicId()), isNull());
    }

    // getOutlinesForReviewer(UUID semesterPublicId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC052", method = "getOutlinesForReviewer", type = Type.ABNORMAL,
            precondition = "The logged-in account belongs to student Lê Trung Đức and is not registered as a lecturer",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = PENDING",
            exception = "Tài khoản hiện tại không phải là giảng viên")
    void UTC052_getOutlinesForReviewer_notTeacherAccount_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(teacherService.findTeacherByEmail(studentAccount.getEmail())).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisOutlineService.getOutlinesForReviewer(
                ongoingSemester.getPublicId(), OutlineStatus.PENDING))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản hiện tại không phải là giảng viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // =========================================================================
    // ===== getOutlinesForSupervisor =====
    // =========================================================================

    // getOutlinesForSupervisor(UUID semesterPublicId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC053", method = "getOutlinesForSupervisor", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn Minh is logged in and supervises 2 Pending outlines in Học kỳ 1 năm học 2025-2026: 1 as main supervisor and 1 as co-supervisor",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = PENDING",
            returns = "Returns 2 outlines: the main-supervised outline has advisor feedback permission enabled, the co-supervised outline has advisor feedback permission disabled, and both have review permission disabled")
    void UTC053_getOutlinesForSupervisor_mainAndCoSupervisedOutlines_setCanWriteAdvisorFeedbackPerRole() {
        outline.setStatus(OutlineStatus.PENDING);

        ThesisTopic coSupervisedTopic = ThesisTopic.builder()
                .id(301L)
                .publicId(UUID.randomUUID())
                .lecturer(otherTeacher)
                .coLecturer(mainSupervisor)
                .semester(ongoingSemester)
                .build();
        ThesisOutline coSupervisedOutline = ThesisOutline.builder()
                .id(401L)
                .publicId(UUID.randomUUID())
                .thesisTopic(coSupervisedTopic)
                .status(OutlineStatus.PENDING)
                .build();

        ThesisOutlineResponse mainResp = ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .canReview(false)
                .canWriteAdvisorFeedback(true)
                .build();
        ThesisOutlineResponse coResp = ThesisOutlineResponse.builder()
                .publicId(coSupervisedOutline.getPublicId())
                .canReview(false)
                .canWriteAdvisorFeedback(false)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(supervisorAccount);
        given(teacherService.findTeacherByEmail(supervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisOutlineRepository.findForSupervisorView(
                mainSupervisor.getId(), ongoingSemester.getPublicId(), OutlineStatus.PENDING))
                .willReturn(List.of(outline, coSupervisedOutline));
        given(thesisOutlineMapping.toResponse(outline, null, false, true)).willReturn(mainResp);
        given(thesisOutlineMapping.toResponse(coSupervisedOutline, null, false, false)).willReturn(coResp);

        List<ThesisOutlineResponse> result = thesisOutlineService.getOutlinesForSupervisor(
                ongoingSemester.getPublicId(), OutlineStatus.PENDING);

        assertThat(result).containsExactly(mainResp, coResp);
        verify(thesisOutlineRepository).findForSupervisorView(
                eq(mainSupervisor.getId()), eq(ongoingSemester.getPublicId()), eq(OutlineStatus.PENDING));
        verify(thesisOutlineMapping).toResponse(eq(outline), isNull(), eq(false), eq(true));
        verify(thesisOutlineMapping).toResponse(eq(coSupervisedOutline), isNull(), eq(false), eq(false));
    }

    // getOutlinesForSupervisor(UUID semesterPublicId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC054", method = "getOutlinesForSupervisor", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn Minh is logged in, Học kỳ 1 năm học 2025-2026 is ongoing, and no supervised students have outlines yet",
            input = "semesterPublicId = null\n" +
                    "status = null",
            returns = "Returns an empty list of outlines")
    void UTC054_getOutlinesForSupervisor_nullSemesterNullStatusEmptyList_returnEmptyList() {
        given(authenticationService.getAccountInfo()).willReturn(supervisorAccount);
        given(teacherService.findTeacherByEmail(supervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisOutlineRepository.findForSupervisorView(mainSupervisor.getId(), ongoingSemester.getPublicId(), null))
                .willReturn(List.of());

        List<ThesisOutlineResponse> result = thesisOutlineService.getOutlinesForSupervisor(null, null);

        assertThat(result).isEmpty();
        verify(thesisOutlineRepository).findForSupervisorView(
                eq(mainSupervisor.getId()), eq(ongoingSemester.getPublicId()), isNull());
    }

    // getOutlinesForSupervisor(UUID semesterPublicId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC055", method = "getOutlinesForSupervisor", type = Type.ABNORMAL,
            precondition = "The logged-in account belongs to student Lê Trung Đức and is not registered as a lecturer",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = PENDING",
            exception = "Tài khoản hiện tại không phải là giảng viên")
    void UTC055_getOutlinesForSupervisor_notTeacherAccount_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(teacherService.findTeacherByEmail(studentAccount.getEmail())).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisOutlineService.getOutlinesForSupervisor(
                ongoingSemester.getPublicId(), OutlineStatus.PENDING))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản hiện tại không phải là giảng viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // =========================================================================
    // ===== getOutlineDetail =====
    // =========================================================================

    // getOutlineDetail(UUID outlinePublicId)
    @Test
    @UnitTestCase(id = "UTC056", method = "getOutlineDetail", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in and owns the outline with 1 submission history record",
            input = "outlinePublicId = outline of student Lê Trung Đức",
            returns = "Returns the outline detail with 1 submission history record, with both review and advisor feedback permissions disabled")
    void UTC056_getOutlineDetail_owningStudent_returnDetailWithNoActionPermissions() {
        ThesisOutlineHistory historyEntity = ThesisOutlineHistory.builder().id(540L).thesisOutline(outline).build();
        ThesisOutlineHistoryResponse historyResp = ThesisOutlineHistoryResponse.builder()
                .publicId(historyEntity.getPublicId())
                .build();
        ThesisOutlineResponse expectedResp = ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .canReview(false)
                .canWriteAdvisorFeedback(false)
                .histories(List.of(historyResp))
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()))
                .willReturn(List.of(historyEntity));
        given(thesisOutlineMapping.toHistoryResponse(historyEntity)).willReturn(historyResp);
        given(thesisOutlineMapping.toResponse(outline, List.of(historyResp), false, false)).willReturn(expectedResp);

        ThesisOutlineResponse result = thesisOutlineService.getOutlineDetail(outline.getPublicId());

        assertThat(result).isSameAs(expectedResp);
        verify(teacherService, never()).findTeacherByEmail(any());
        verify(thesisOutlineMapping).toResponse(eq(outline), eq(List.of(historyResp)), eq(false), eq(false));
    }

    // getOutlineDetail(UUID outlinePublicId)
    @Test
    @UnitTestCase(id = "UTC057", method = "getOutlineDetail", type = Type.NORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is logged in and is assigned to review student Lê Trung Đức's outline",
            input = "outlinePublicId = outline of student Lê Trung Đức",
            returns = "Returns the outline detail with submission history, review permission enabled, and advisor feedback permission disabled")
    void UTC057_getOutlineDetail_assignedReviewer_returnDetailWithCanReviewTrue() {
        ThesisOutlineResponse expectedResp = ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .canReview(true)
                .canWriteAdvisorFeedback(false)
                .histories(List.of())
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()))
                .willReturn(List.of());
        given(thesisOutlineMapping.toResponse(outline, List.of(), true, false)).willReturn(expectedResp);

        ThesisOutlineResponse result = thesisOutlineService.getOutlineDetail(outline.getPublicId());

        assertThat(result).isSameAs(expectedResp);
        verify(thesisOutlineMapping).toResponse(eq(outline), eq(List.of()), eq(true), eq(false));
    }

    // getOutlineDetail(UUID outlinePublicId)
    @Test
    @UnitTestCase(id = "UTC058", method = "getOutlineDetail", type = Type.NORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in and supervises student Lê Trung Đức's thesis topic",
            input = "outlinePublicId = outline of student Lê Trung Đức",
            returns = "Returns the outline detail with submission history, review permission disabled, and advisor feedback permission enabled")
    void UTC058_getOutlineDetail_mainSupervisor_returnDetailWithCanWriteAdvisorFeedbackTrue() {
        ThesisOutlineResponse expectedResp = ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .canReview(false)
                .canWriteAdvisorFeedback(true)
                .histories(List.of())
                .build();

        given(authenticationService.getAccountInfo()).willReturn(supervisorAccount);
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(teacherService.findTeacherByEmail(supervisorAccount.getEmail())).willReturn(Optional.of(mainSupervisor));
        given(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()))
                .willReturn(List.of());
        given(thesisOutlineMapping.toResponse(outline, List.of(), false, true)).willReturn(expectedResp);

        ThesisOutlineResponse result = thesisOutlineService.getOutlineDetail(outline.getPublicId());

        assertThat(result).isSameAs(expectedResp);
        verify(thesisOutlineMapping).toResponse(eq(outline), eq(List.of()), eq(false), eq(true));
    }

    // getOutlineDetail(UUID outlinePublicId)
    @Test
    @UnitTestCase(id = "UTC059", method = "getOutlineDetail", type = Type.NORMAL,
            precondition = "Co-supervisor Phạm Quốc Bảo is logged in and co-supervises student Lê Trung Đức's thesis topic",
            input = "outlinePublicId = outline of student Lê Trung Đức",
            returns = "Returns the outline detail with submission history in view-only mode (both review and advisor feedback permissions disabled)")
    void UTC059_getOutlineDetail_coSupervisor_returnDetailWithViewOnlyPermissions() {
        ThesisOutlineResponse expectedResp = ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .canReview(false)
                .canWriteAdvisorFeedback(false)
                .histories(List.of())
                .build();

        given(authenticationService.getAccountInfo()).willReturn(coSupervisorAccount);
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(teacherService.findTeacherByEmail(coSupervisorAccount.getEmail())).willReturn(Optional.of(coSupervisor));
        given(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId()))
                .willReturn(List.of());
        given(thesisOutlineMapping.toResponse(outline, List.of(), false, false)).willReturn(expectedResp);

        ThesisOutlineResponse result = thesisOutlineService.getOutlineDetail(outline.getPublicId());

        assertThat(result).isSameAs(expectedResp);
        verify(thesisOutlineMapping).toResponse(eq(outline), eq(List.of()), eq(false), eq(false));
    }

    // getOutlineDetail(UUID outlinePublicId)
    @Test
    @UnitTestCase(id = "UTC060", method = "getOutlineDetail", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is logged in, and no outline matches the provided identifier",
            input = "outlinePublicId = non-existent outline identifier",
            exception = "Không tìm thấy thông tin đề cương đồ án")
    void UTC060_getOutlineDetail_outlineNotFound_throwThesisOutlineNotFound() {
        UUID missingId = UUID.randomUUID();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(thesisOutlineRepository.findByPublicId(missingId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisOutlineService.getOutlineDetail(missingId))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.THESIS_OUTLINE_NOT_FOUND.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_OUTLINE_NOT_FOUND);

        verify(thesisOutlineRepository).findByPublicId(eq(missingId));
    }

    // getOutlineDetail(UUID outlinePublicId)
    @Test
    @UnitTestCase(id = "UTC061", method = "getOutlineDetail", type = Type.ABNORMAL,
            precondition = "Lecturer Lê Hoàng Nam is logged in and is neither the owning student, commenting lecturer, main supervisor, nor co-supervisor of student Lê Trung Đức's outline",
            input = "outlinePublicId = outline of student Lê Trung Đức",
            exception = "Bạn không có quyền truy cập thông tin đề cương này")
    void UTC061_getOutlineDetail_unrelatedUser_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(otherTeacherAccount);
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));
        given(teacherService.findTeacherByEmail(otherTeacherAccount.getEmail())).willReturn(Optional.of(otherTeacher));

        assertThatThrownBy(() -> thesisOutlineService.getOutlineDetail(outline.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền truy cập thông tin đề cương này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // =========================================================================
    // ===== processExpiredOutlineSubmissionDeadlines =====
    // =========================================================================

    // processExpiredOutlineSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC062", method = "processExpiredOutlineSubmissionDeadlines", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and its outline submission deadline has passed; 2 in-progress topics are scanned: student Lê Trung Đức has not submitted an outline, and student Nguyễn Minh Anh has an outline in Request Changes status",
            input = "N/A",
            returns = "The Request Changes outline is marked Rejected, both thesis topics are disqualified with reason \"Không hoàn thành phê duyệt đề cương đúng hạn\", and both students receive suspension notifications",
            log = "\"Đã hết hạn nộp đề cương. Đồ án của bạn đã bị đình chỉ do không hoàn thành phê duyệt đề cương đúng hạn.\"")
    void UTC062_processExpiredOutlineSubmissionDeadlines_unsubmittedAndRequestChanges_disqualifyBothAndRejectOutline() {
        Account student2Account = Account.builder()
                .id(11L)
                .email("anh.nm@gmail.com")
                .firstName("Nguyễn Minh")
                .lastName("Anh")
                .status(true)
                .build();
        Student student2 = Student.builder()
                .id(12L)
                .publicId(UUID.randomUUID())
                .studentCode("2251172490")
                .account(student2Account)
                .build();
        ThesisTopic topic2 = ThesisTopic.builder()
                .id(302L)
                .publicId(UUID.randomUUID())
                .student(student2)
                .semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                .status(TopicStatus.IN_PROGRESS)
                .build();
        ThesisOutline requestChangesOutline = ThesisOutline.builder()
                .id(402L)
                .publicId(UUID.randomUUID())
                .thesisTopic(topic2)
                .status(OutlineStatus.REQUEST_CHANGES)
                .build();

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(completedDeadline));
        given(thesisTopicRepository.findTopicsForOutlineScan(ongoingSemester.getId()))
                .willReturn(List.of(topic, topic2));
        given(thesisOutlineRepository.findAllByThesisTopicIdIn(List.of(topic.getId(), topic2.getId())))
                .willReturn(List.of(requestChangesOutline));

        thesisOutlineService.processExpiredOutlineSubmissionDeadlines();

        assertThat(requestChangesOutline.getStatus()).isEqualTo(OutlineStatus.REJECTED);
        verify(thesisOutlineRepository).save(eq(requestChangesOutline));

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topic.getDisqualificationReason()).isEqualTo(DISQUALIFY_REASON);
        assertThat(topic2.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topic2.getDisqualificationReason()).isEqualTo(DISQUALIFY_REASON);
        verify(thesisTopicRepository).save(eq(topic));
        verify(thesisTopicRepository).save(eq(topic2));

        String expectedMessage = "Đã hết hạn nộp đề cương. Đồ án của bạn đã bị đình chỉ do không hoàn thành phê duyệt đề cương đúng hạn.";
        verify(notificationService).pushNotification(eq(expectedMessage), eq(studentAccount));
        verify(notificationService).pushNotification(eq(expectedMessage), eq(student2Account));
    }

    // processExpiredOutlineSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC063", method = "processExpiredOutlineSubmissionDeadlines", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and its outline deadline is in Extended status (submission closed); 2 in-progress topics are scanned: 1 has a Pending outline and 1 has an Approved outline",
            input = "N/A",
            returns = "Both topics are skipped completely with no outline or topic status changes and no notifications sent")
    void UTC063_processExpiredOutlineSubmissionDeadlines_pendingAndApprovedOutlines_skipCompletely() {
        outline.setStatus(OutlineStatus.PENDING);

        ThesisTopic topic2 = ThesisTopic.builder()
                .id(303L)
                .publicId(UUID.randomUUID())
                .student(student)
                .semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                .status(TopicStatus.IN_PROGRESS)
                .build();
        ThesisOutline approvedOutline = ThesisOutline.builder()
                .id(403L)
                .publicId(UUID.randomUUID())
                .thesisTopic(topic2)
                .status(OutlineStatus.APPROVED)
                .build();

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));
        given(thesisTopicRepository.findTopicsForOutlineScan(ongoingSemester.getId()))
                .willReturn(List.of(topic, topic2));
        given(thesisOutlineRepository.findAllByThesisTopicIdIn(List.of(topic.getId(), topic2.getId())))
                .willReturn(List.of(outline, approvedOutline));

        thesisOutlineService.processExpiredOutlineSubmissionDeadlines();

        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(approvedOutline.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        assertThat(topic2.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(thesisOutlineRepository, never()).save(any());
        verify(thesisTopicRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // processExpiredOutlineSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC064", method = "processExpiredOutlineSubmissionDeadlines", type = Type.BOUNDARY,
            precondition = "No semester is currently ongoing",
            input = "N/A",
            returns = "The scheduled scan stops immediately without checking deadlines, scanning topics, or modifying any data")
    void UTC064_processExpiredOutlineSubmissionDeadlines_noOngoingSemester_doNothing() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of());

        thesisOutlineService.processExpiredOutlineSubmissionDeadlines();

        verify(deadlineCheckService, never()).getSvNopDeCuongDeadline(any());
        verify(thesisTopicRepository, never()).findTopicsForOutlineScan(any());
        verify(thesisTopicRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // processExpiredOutlineSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC065", method = "processExpiredOutlineSubmissionDeadlines", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and the outline submission window is still open (current time is between start date and end date)",
            input = "N/A",
            returns = "The semester is skipped without scanning or disqualifying any thesis topics")
    void UTC065_processExpiredOutlineSubmissionDeadlines_submissionWindowStillOpen_skipSemester() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        thesisOutlineService.processExpiredOutlineSubmissionDeadlines();

        verify(thesisTopicRepository, never()).findTopicsForOutlineScan(any());
        verify(thesisTopicRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // processExpiredOutlineSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC066", method = "processExpiredOutlineSubmissionDeadlines", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and its outline submission deadline is closed, but there are no in-progress topics remaining at stage 1 or stage 2 to scan",
            input = "N/A",
            returns = "No outlines are queried, no topics are disqualified, and no notifications are sent")
    void UTC066_processExpiredOutlineSubmissionDeadlines_noTopicsToScan_skipWithoutDisqualifying() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(completedDeadline));
        given(thesisTopicRepository.findTopicsForOutlineScan(ongoingSemester.getId()))
                .willReturn(List.of());

        thesisOutlineService.processExpiredOutlineSubmissionDeadlines();

        verify(thesisOutlineRepository, never()).findAllByThesisTopicIdIn(any());
        verify(thesisOutlineRepository, never()).save(any());
        verify(thesisTopicRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // submitOutline(MultipartFile file, String submissionNote, String title)
    @Test
    @UnitTestCase(id = "UTC067", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic has no assigned main supervisor (lecturer == null)",
            input = "file = valid .pdf file named \"64KTPM1_2251172489_LeTrungDuc.pdf\" (2048 bytes)\n" +
                    "submissionNote = \"Nộp đề cương\"\n" +
                    "title = \"Đề cương\"",
            exception = "Đề tài không ở giai đoạn nộp hoặc thẩm định đề cương")
    void UTC067_submitOutline_lecturerNull_throwOutlineStageInvalid() {
        topic.setLecturer(null);
        MultipartFile file = mockDocumentFile("64KTPM1_2251172489_LeTrungDuc.pdf", 2048);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(file, "Nộp đề cương", "Đề cương"))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_STAGE_INVALID.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_STAGE_INVALID);

        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    // getOutlinesForReviewer(UUID semesterPublicId, OutlineStatus status)
    @Test
    @UnitTestCase(id = "UTC068", method = "getOutlinesForReviewer", type = Type.NORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned 1 unsubmitted outline (status == null) and 1 submitted Pending outline in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = null",
            returns = "Returns both outlines: the unsubmitted outline has canReview = false and the Pending outline has canReview = true")
    void UTC068_getOutlinesForReviewer_includesUnsubmittedWithCanReviewFalse() {
        ThesisOutline unsubmittedOutline = ThesisOutline.builder()
                .id(410L)
                .publicId(UUID.randomUUID())
                .thesisTopic(topic)
                .reviewer(reviewer)
                .status(null)
                .build();
        outline.setStatus(OutlineStatus.PENDING);

        ThesisOutlineResponse unsubmittedResp = ThesisOutlineResponse.builder()
                .publicId(unsubmittedOutline.getPublicId())
                .status(null)
                .canReview(false)
                .canWriteAdvisorFeedback(false)
                .build();
        ThesisOutlineResponse pendingResp = ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .status(OutlineStatus.PENDING)
                .canReview(true)
                .canWriteAdvisorFeedback(false)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisOutlineRepository.findForReviewerView(
                reviewer.getId(), ongoingSemester.getPublicId(), null))
                .willReturn(List.of(outline, unsubmittedOutline));
        given(thesisOutlineMapping.toResponse(outline, null, true, false)).willReturn(pendingResp);
        given(thesisOutlineMapping.toResponse(unsubmittedOutline, null, false, false)).willReturn(unsubmittedResp);

        List<ThesisOutlineResponse> result = thesisOutlineService.getOutlinesForReviewer(
                ongoingSemester.getPublicId(), null);

        assertThat(result).containsExactly(pendingResp, unsubmittedResp);
        verify(thesisOutlineMapping).toResponse(eq(outline), isNull(), eq(true), eq(false));
        verify(thesisOutlineMapping).toResponse(eq(unsubmittedOutline), isNull(), eq(false), eq(false));
    }

    // processExpiredOutlineSubmissionDeadlines()
    @Test
    @UnitTestCase(id = "UTC069", method = "processExpiredOutlineSubmissionDeadlines", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and its outline deadline is closed; a student submitted an outline (Pending) before a commenting lecturer was assigned (reviewer == null)",
            input = "N/A",
            returns = "The Pending outline without reviewer is skipped completely without disqualifying the topic")
    void UTC069_processExpiredOutlineSubmissionDeadlines_pendingWithoutReviewer_skipCompletely() {
        outline.setReviewer(null);
        outline.setStatus(OutlineStatus.PENDING);

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));
        given(thesisTopicRepository.findTopicsForOutlineScan(ongoingSemester.getId()))
                .willReturn(List.of(topic));
        given(thesisOutlineRepository.findAllByThesisTopicIdIn(List.of(topic.getId())))
                .willReturn(List.of(outline));

        thesisOutlineService.processExpiredOutlineSubmissionDeadlines();

        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(thesisOutlineRepository, never()).save(any());
        verify(thesisTopicRepository, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC070", method = "reviewOutline", type = Type.BOUNDARY,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline; the outline submission deadline ended 1 day ago and the Head of Major has not extended it (no grading grace period after the deadline)",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"Đạt yêu cầu\"}",
            exception = "Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn")
    void UTC070_reviewOutline_approveOneDayAfterDeadline_throwOutlineGradingClosed() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setDeadline(buildEndedDeadline(1));
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_GRADING_CLOSED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_GRADING_CLOSED);

        assertThat(outline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        verify(thesisOutlineRepository, never()).save(any());
        verify(thesisTopicRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC071", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline; the Head of Major has extended the outline grading period (deadline status EXTENDED, new end date 2 days from now)",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: REQUEST_CHANGES, feedback: \"Sửa lại chương 2\"}",
            exception = "Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)")
    void UTC071_reviewOutline_requestChangesInExtendedGradingPeriod_throwInvalidDecision() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setDeadline(buildExtendedGradingDeadline(2));
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REQUEST_CHANGES)
                .feedback("Sửa lại chương 2")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD);

        verify(thesisOutlineRepository, never()).save(any());
    }

    // reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC072", method = "reviewOutline", type = Type.BOUNDARY,
            precondition = "Commenting lecturer Trần Thị Hoa is assigned to student Lê Trung Đức's Pending outline; the outline submission deadline ended 4 days ago and was not extended",
            input = "outlinePublicId = outline of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED, feedback: \"Đạt yêu cầu\"}",
            exception = "Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn")
    void UTC072_reviewOutline_fourDaysAfterDeadline_throwOutlineGradingClosed() {
        outline.setStatus(OutlineStatus.PENDING);
        outline.setDeadline(buildEndedDeadline(4));
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewer));
        given(thesisOutlineRepository.findByPublicId(outline.getPublicId())).willReturn(Optional.of(outline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(outline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage(ErrorCode.OUTLINE_GRADING_CLOSED.getMessage())
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_GRADING_CLOSED);

        verify(thesisOutlineRepository, never()).save(any());
    }

    /** Mốc nộp đề cương đã kết thúc cách đây {@code daysAfterEnd} ngày, TBM chưa gia hạn (IN_PROGRESS) */
    private SemesterDeadline buildEndedDeadline(int daysAfterEnd) {
        LocalDateTime now = LocalDateTime.now();
        return SemesterDeadline.builder()
                .id(203L)
                .semester(ongoingSemester)
                .startDate(now.minusDays(15))
                .endDate(now.minusDays(daysAfterEnd))
                .status(DeadlineStatus.IN_PROGRESS)
                .build();
    }

    /** TBM gia hạn chấm đề cương (EXTENDED): ngày kết thúc mới cách hiện tại {@code daysLeft} ngày */
    private SemesterDeadline buildExtendedGradingDeadline(int daysLeft) {
        LocalDateTime now = LocalDateTime.now();
        return SemesterDeadline.builder()
                .id(204L)
                .semester(ongoingSemester)
                .startDate(now.minusDays(15))
                .endDate(now.plusDays(daysLeft))
                .status(DeadlineStatus.EXTENDED)
                .build();
    }
}
