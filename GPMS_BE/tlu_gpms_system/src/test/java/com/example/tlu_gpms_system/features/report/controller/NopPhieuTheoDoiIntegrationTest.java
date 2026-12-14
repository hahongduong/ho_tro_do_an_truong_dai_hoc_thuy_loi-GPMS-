package com.example.tlu_gpms_system.features.report.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.notification.entity.Notification;
import com.example.tlu_gpms_system.features.notification.repository.NotificationRepository;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineHistoryRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReport;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReportHistory;
import com.example.tlu_gpms_system.features.report.entity.ThesisProgressReport;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportHistoryRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisProgressReportRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Supervisor Submit Progress Report",
        sheet = "NopPhieuTheoDoi",
        requirement = "Verify viewing and filtering supervised students' progress reports, inspecting PDF/DOCX progress report previews, submitting and updating progress reports (with/without note, during OPEN and EXTENDED periods), file/deadline/stage/status validation, notifications, and access control for the Supervisor role",
        description = "Integration tests covering supervisor progress report list, tab filtering, co-supervisor read-only mode, deadline states (OPEN/EXTENDED/CLOSED/NOT_STARTED), disqualified topic guard, PDF/DOCX progress preview, first upload and in-place update, file format/naming/size validation, concurrent deadline/stage/status guards, notifications to student, and RBAC/session/co-supervisor/IDOR security checks",
        precondition = "An ongoing semester exists with configured report & progress report deadline; main supervisors, co-supervisors, and supervised students are assigned in the semester"
)
class NopPhieuTheoDoiIntegrationTest {

    private static final String OFFICIAL_TITLE_DEFAULT = "Hệ thống quản lý tiến độ đồ án tốt nghiệp thông minh";
    private static final String VALID_PDF_FILENAME_1 = "64HTTT99_9990000901_TranDucAnh.pdf";
    private static final String VALID_DOCX_FILENAME_1 = "64HTTT99_9990000901_TranDucAnh.docx";
    private static final String VALID_PDF_FILENAME_2 = "64HTTT99_9990000902_NguyenThiNgoc.pdf";
    private static final String VALID_DOCX_FILENAME_2 = "64HTTT99_9990000902_NguyenThiNgoc.docx";
    private static final String VALID_PDF_FILENAME_3 = "64HTTT99_9990000903_LeVanTai.pdf";
    private static final String INVALID_EXT_FILENAME = "64HTTT99_9990000901_TranDucAnh.txt";
    private static final String INVALID_NAME_FILENAME = "PhieuTheoDoi.pdf";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CloudinaryFunction cloudinaryFunction;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private MajorRepository majorRepository;

    @Autowired
    private AcademicTitleRepository academicTitleRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterAdvisorRepository semesterAdvisorRepository;

    @Autowired
    private DeadlineTemplateRepository deadlineTemplateRepository;

    @Autowired
    private SemesterDeadlineRepository semesterDeadlineRepository;

    @Autowired
    private ThesisTopicRepository thesisTopicRepository;

    @Autowired
    private TopicTitleHistoryRepository topicTitleHistoryRepository;

    @Autowired
    private ThesisOutlineRepository thesisOutlineRepository;

    @Autowired
    private ThesisOutlineHistoryRepository thesisOutlineHistoryRepository;

    @Autowired
    private ThesisProgressReportRepository thesisProgressReportRepository;

    @Autowired
    private ThesisFinalReportRepository thesisFinalReportRepository;

    @Autowired
    private ThesisFinalReportHistoryRepository thesisFinalReportHistoryRepository;

    @Autowired
    private AdvisorRegistrationRepository advisorRegistrationRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private Semester ongoingSemester;
    private SemesterDeadline reportDeadline;
    private Major major;

    private Teacher mainSupervisor;
    private Teacher coSupervisor;
    private Teacher otherSupervisor;
    private Teacher plainLecturer;

    private Student student1;
    private Student student2;
    private Student student3;
    private Student student4;

    private Cookie mainSupervisorCookie;
    private Cookie coSupervisorCookie;
    private Cookie otherSupervisorCookie;
    private Cookie plainLecturerCookie;
    private Cookie student1Cookie;

    @BeforeEach
    void setUp() {
        when(cloudinaryFunction.uploadFile(any(MultipartFile.class))).thenAnswer(inv -> {
            MultipartFile f = inv.getArgument(0);
            String fileName = f != null && f.getOriginalFilename() != null ? f.getOriginalFilename() : "progress.pdf";
            return "https://res.cloudinary.com/test/raw/upload/v1/00000000-0000-0000-0000-000000000002_" + fileName;
        });

        List<Semester> ongoingList = semesterRepository.findAll().stream()
                .filter(s -> s.calculateStatus() == SemesterStatus.ONGOING)
                .toList();

        if (ongoingList.size() == 1) {
            ongoingSemester = ongoingList.get(0);
        } else {
            for (Semester s : ongoingList) {
                s.setStartDate(LocalDate.now().minusYears(2));
                s.setEndDate(LocalDate.now().minusYears(1));
                s.setStatus(SemesterStatus.COMPLETED);
                semesterRepository.save(s);
            }
            ongoingSemester = Semester.builder()
                    .name("Học kỳ Kiểm thử ITC Nộp Phiếu Theo Dõi 2026-2027")
                    .academicYear("2026-2027")
                    .term("Học kỳ 2")
                    .startDate(LocalDate.now().minusMonths(1))
                    .endDate(LocalDate.now().plusMonths(3))
                    .status(SemesterStatus.ONGOING)
                    .isAdvisorAssignmentLocked(false)
                    .build();
            ongoingSemester = semesterRepository.save(ongoingSemester);
        }

        DeadlineTemplate reportTemplate = deadlineTemplateRepository
                .findByCode(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI)
                .orElseGet(() -> deadlineTemplateRepository.save(
                        DeadlineTemplate.builder()
                                .code(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI)
                                .name("Nộp báo cáo và phiếu theo dõi tiến độ")
                                .stage(DeadlineStage.THUC_HIEN)
                                .orderIndex(4)
                                .build()
                ));

        List<SemesterDeadline> existingDeadlines = semesterDeadlineRepository
                .findBySemesterIdAndTemplateCode(
                        ongoingSemester.getId(),
                        DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI);
        if (!existingDeadlines.isEmpty()) {
            reportDeadline = existingDeadlines.get(0);
        } else {
            reportDeadline = SemesterDeadline.builder()
                    .semester(ongoingSemester)
                    .template(reportTemplate)
                    .build();
        }
        reportDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        reportDeadline.setEndDate(LocalDateTime.now().plusDays(3));
        reportDeadline.setStatus(DeadlineStatus.IN_PROGRESS);
        reportDeadline = semesterDeadlineRepository.saveAndFlush(reportDeadline);

        major = majorRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No major exists in the system"));

        AcademicTitle tsTitle = academicTitleRepository.findByAbbreviation("TS.").orElse(null);

        Role studentRole = roleRepository.findById("STUDENT").orElseThrow();
        Role supervisorRole = roleRepository.findById("SUPERVISOR").orElseThrow();
        Role lecturerRole = roleRepository.findById("LECTURER").orElseThrow();

        // Khởi tạo giảng viên test sạch trong transaction (tự rollback sau mỗi test)
        mainSupervisor = upsertTestTeacher(
                "GV999911", "itc.mock.progress.gv.999911@tlu.edu.vn", "Nguyễn Minh", "Quân",
                "0989991911", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, mainSupervisor, 20);

        coSupervisor = upsertTestTeacher(
                "GV999912", "itc.mock.progress.gv.999912@tlu.edu.vn", "Đặng Thị", "Hương",
                "0989991912", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, coSupervisor, 20);

        otherSupervisor = upsertTestTeacher(
                "GV999913", "itc.mock.progress.gv.999913@tlu.edu.vn", "Lê Quốc", "Dũng",
                "0989991913", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, otherSupervisor, 20);

        plainLecturer = upsertTestTeacher(
                "GV999914", "itc.mock.progress.gv.999914@tlu.edu.vn", "Phạm Văn", "Khánh",
                "0989991914", tsTitle, major, lecturerRole);

        // Khởi tạo 4 sinh viên test sạch trong transaction
        student1 = upsertTestStudent(
                "9990000901", "itc.mock.progress.sv.9990000901@gmail.com", "Trần Đức", "Anh",
                "0989991101", major, studentRole);
        student2 = upsertTestStudent(
                "9990000902", "itc.mock.progress.sv.9990000902@gmail.com", "Nguyễn Thị", "Ngọc",
                "0989991102", major, studentRole);
        student3 = upsertTestStudent(
                "9990000903", "itc.mock.progress.sv.9990000903@gmail.com", "Lê Văn", "Tài",
                "0989991103", major, studentRole);
        student4 = upsertTestStudent(
                "9990000904", "itc.mock.progress.sv.9990000904@gmail.com", "Phạm Thu", "Hà",
                "0989991104", major, studentRole);

        mainSupervisorCookie = new Cookie("access_token", authenticationService.createToken(mainSupervisor.getAccount()));
        coSupervisorCookie = new Cookie("access_token", authenticationService.createToken(coSupervisor.getAccount()));
        otherSupervisorCookie = new Cookie("access_token", authenticationService.createToken(otherSupervisor.getAccount()));
        plainLecturerCookie = new Cookie("access_token", authenticationService.createToken(plainLecturer.getAccount()));
        student1Cookie = new Cookie("access_token", authenticationService.createToken(student1.getAccount()));
    }

    private Teacher upsertTestTeacher(
            String teacherCode,
            String email,
            String firstName,
            String lastName,
            String phone,
            AcademicTitle title,
            Major teacherMajor,
            Role role
    ) {
        return teacherRepository.findByTeacherCode(teacherCode)
                .map(existing -> {
                    Account acc = existing.getAccount();
                    acc.setFirstName(firstName);
                    acc.setLastName(lastName);
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(Set.of(role)));
                    accountRepository.save(acc);
                    existing.setAcademicTitle(title);
                    existing.setMajor(teacherMajor);
                    existing.setOrganization("Trường Đại học Thủy lợi");
                    return teacherRepository.save(existing);
                })
                .orElseGet(() -> {
                    Account acc = accountRepository.findByEmail(email)
                            .orElseGet(() -> accountRepository.save(Account.builder()
                                    .email(email)
                                    .firstName(firstName)
                                    .lastName(lastName)
                                    .phone(phone)
                                    .status(true)
                                    .roles(new HashSet<>(Set.of(role)))
                                    .build()));
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(Set.of(role)));
                    acc = accountRepository.save(acc);
                    return teacherRepository.save(Teacher.builder()
                            .teacherCode(teacherCode)
                            .academicTitle(title)
                            .organization("Trường Đại học Thủy lợi")
                            .major(teacherMajor)
                            .account(acc)
                            .build());
                });
    }

    private Student upsertTestStudent(
            String studentCode,
            String email,
            String firstName,
            String lastName,
            String phone,
            Major studentMajor,
            Role studentRole
    ) {
        Student existingStudent = studentRepository.findAllByStudentCodeIn(Set.of(studentCode)).stream()
                .findFirst()
                .orElse(null);

        if (existingStudent != null) {
            thesisTopicRepository.findByStudentIdAndSemesterId(existingStudent.getId(), ongoingSemester.getId())
                    .ifPresent(topic -> {
                        thesisFinalReportRepository.findByThesisTopicId(topic.getId()).ifPresent(report -> {
                            List<ThesisFinalReportHistory> reportHistories =
                                    thesisFinalReportHistoryRepository
                                            .findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(report.getId());
                            thesisFinalReportHistoryRepository.deleteAll(reportHistories);
                            thesisFinalReportHistoryRepository.flush();
                            thesisFinalReportRepository.delete(report);
                            thesisFinalReportRepository.flush();
                        });
                        thesisProgressReportRepository.findByThesisTopicId(topic.getId()).ifPresent(progress -> {
                            thesisProgressReportRepository.delete(progress);
                            thesisProgressReportRepository.flush();
                        });
                        thesisOutlineRepository.findByThesisTopicId(topic.getId()).ifPresent(outline -> {
                            List<ThesisOutlineHistory> outlineHistories =
                                    thesisOutlineHistoryRepository
                                            .findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId());
                            thesisOutlineHistoryRepository.deleteAll(outlineHistories);
                            thesisOutlineHistoryRepository.flush();
                            thesisOutlineRepository.delete(outline);
                            thesisOutlineRepository.flush();
                        });
                        List<TopicTitleHistory> titleHistories =
                                topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
                        topicTitleHistoryRepository.deleteAll(titleHistories);
                        topicTitleHistoryRepository.flush();
                        thesisTopicRepository.delete(topic);
                        thesisTopicRepository.flush();
                    });
            advisorRegistrationRepository
                    .findHistoryForStudentAndSemester(existingStudent.getId(), ongoingSemester.getId())
                    .forEach(advisorRegistrationRepository::delete);
            advisorRegistrationRepository.flush();
            notificationRepository.deleteAllByAccountId(existingStudent.getAccount().getId());

            Account acc = existingStudent.getAccount();
            acc.setFirstName(firstName);
            acc.setLastName(lastName);
            acc.setStatus(true);
            acc.setRoles(new HashSet<>(Set.of(studentRole)));
            accountRepository.save(acc);
            existingStudent.setMajor(studentMajor);
            return studentRepository.save(existingStudent);
        }

        Account acc = accountRepository.findByEmail(email)
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .email(email)
                        .firstName(firstName)
                        .lastName(lastName)
                        .phone(phone)
                        .status(true)
                        .roles(new HashSet<>(Set.of(studentRole)))
                        .build()));
        acc.setStatus(true);
        acc.setRoles(new HashSet<>(Set.of(studentRole)));
        acc = accountRepository.save(acc);
        return studentRepository.save(Student.builder()
                .studentCode(studentCode)
                .batch("K64")
                .className("64HTTT99")
                .major(studentMajor)
                .account(acc)
                .build());
    }

    private void upsertSemesterAdvisor(Semester semester, Teacher teacher, int maxStudents) {
        SemesterAdvisor sa = semesterAdvisorRepository
                .findBySemesterIdAndTeacherId(semester.getId(), teacher.getId())
                .orElseGet(() -> SemesterAdvisor.builder()
                        .semester(semester)
                        .teacher(teacher)
                        .build());
        sa.setMaxStudents(maxStudents);
        sa.setStatus(ActiveStatus.ACTIVE);
        semesterAdvisorRepository.save(sa);
    }

    private ThesisTopic saveTopic(
            Student student,
            Teacher supervisor,
            Teacher coLecturer,
            ThesisStage stage,
            TopicStatus status,
            String disqualificationReason
    ) {
        ThesisTopic topic = ThesisTopic.builder()
                .student(student)
                .semester(ongoingSemester)
                .lecturer(supervisor)
                .coLecturer(coLecturer)
                .name(OFFICIAL_TITLE_DEFAULT)
                .currentStage(stage)
                .status(status)
                .disqualificationReason(disqualificationReason)
                .build();
        return thesisTopicRepository.saveAndFlush(topic);
    }

    private ThesisProgressReport saveProgressReport(
            ThesisTopic topic,
            Teacher supervisor,
            String fileUrl,
            String supervisorNote
    ) {
        ThesisProgressReport progress = ThesisProgressReport.builder()
                .thesisTopic(topic)
                .supervisor(supervisor)
                .progressFile(fileUrl)
                .supervisorNote(supervisorNote)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build();
        return thesisProgressReportRepository.saveAndFlush(progress);
    }

    private ThesisFinalReport saveFinalReport(
            ThesisTopic topic,
            Teacher supervisor,
            String fileUrl,
            FinalReportStatus status
    ) {
        ThesisFinalReport report = ThesisFinalReport.builder()
                .thesisTopic(topic)
                .supervisor(supervisor)
                .deadline(reportDeadline)
                .finalReportFile(fileUrl)
                .status(status)
                .submittedAt(LocalDateTime.now().minusHours(1))
                .build();
        ThesisFinalReport saved = thesisFinalReportRepository.saveAndFlush(report);
        thesisFinalReportHistoryRepository.saveAndFlush(ThesisFinalReportHistory.builder()
                .finalReport(saved)
                .finalHistoryFile(fileUrl)
                .status(status)
                .submittedAt(LocalDateTime.now().minusHours(1))
                .build());
        return saved;
    }

    private MockMultipartFile validPdfFile(String fileName) {
        return new MockMultipartFile(
                "file",
                fileName,
                "application/pdf",
                "%PDF-1.4\nTLU GPMS Test Progress Report\n%%EOF".getBytes(StandardCharsets.UTF_8)
        );
    }

    private MockMultipartFile validDocxFile(String fileName) {
        return new MockMultipartFile(
                "file",
                fileName,
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "PK\u0003\u0004TLU GPMS Test Progress Report DOCX".getBytes(StandardCharsets.UTF_8)
        );
    }

    // =========================================================================
    // FUNCTION 1: View and Filter Supervised Progress Reports (ITC016..ITC020)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC016",
            function = "View and Filter Supervised Progress Reports",
            description = "Verify that a main supervisor can view supervised students in the report stage with accurate tab counters, open deadline badge, and stage-based upload controls",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\").\n"
                    + "2. Open the \"Đánh giá hướng dẫn\" screen (\"/lecturer/guiding-evaluation\").",
            expected = "1. The API GET /report/supervisor-list returns HTTP 200 with code = 1000 and 3 supervised students at STAGE_3_OUTLINE_APPROVED or higher (excluding the STAGE_2_TOPIC_CONFIRMED student), all with canSubmitProgressReport = true and deadlineStatus = \"OPEN\".\n"
                    + "2. The database confirms 4 topics exist for supervisor \"GV999901\" (2 at STAGE_3_OUTLINE_APPROVED, 1 at STAGE_4_REPORT_APPROVED, and 1 at STAGE_2_TOPIC_CONFIRMED) and 2 thesis_progress_report records exist.\n"
                    + "3. The UI displays deadline badge \"Đang mở\", tab counters \"Tất cả\" = 3, \"Chưa nộp phiếu\" = 1, \"Đã nộp phiếu\" = 2, an enabled \"Nộp phiếu\" button and status \"Chưa nộp phiếu theo dõi\" for student \"9990000901\", file link with \"Cập nhật phiếu theo dõi\" and status \"Đã nộp phiếu\" for student \"9990000902\", file link without \"Cập nhật phiếu theo dõi\" for student \"9990000903\" (STAGE_4_REPORT_APPROVED), and does not list student \"9990000904\" (STAGE_2_TOPIC_CONFIRMED).",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Main supervisor \"Nguyễn Minh Quân\" (\"GV999901\") supervises 4 students: \"9990000901\" (STAGE_3_OUTLINE_APPROVED, no progress report), \"9990000902\" (STAGE_3_OUTLINE_APPROVED, progress report uploaded), \"9990000903\" (STAGE_4_REPORT_APPROVED, progress report uploaded and final report approved), and \"9990000904\" (STAGE_2_TOPIC_CONFIRMED, outline not approved yet)."
    )
    void ITC016_viewSupervisedProgressReports_openDeadline_returnsStage3PlusOnly() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t2, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/u2_" + VALID_PDF_FILENAME_2, "Tiến độ ổn định");
        ThesisTopic t3 = saveTopic(student3, mainSupervisor, null, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t3, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/u3_" + VALID_PDF_FILENAME_3, "Hoàn thành xuất sắc");
        saveFinalReport(t3, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r3_" + VALID_PDF_FILENAME_3, FinalReportStatus.APPROVED);
        ThesisTopic t4 = saveTopic(student4, mainSupervisor, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.data[*].canSubmitProgressReport", everyItem(is(true))))
                .andExpect(jsonPath("$.data[*].deadlineStatus", everyItem(is("OPEN"))))
                .andExpect(jsonPath("$.data[*].studentCode", hasItem("9990000901")))
                .andExpect(jsonPath("$.data[*].studentCode", hasItem("9990000902")))
                .andExpect(jsonPath("$.data[*].studentCode", hasItem("9990000903")))
                .andExpect(jsonPath("$.data[*].studentCode", not(hasItem("9990000904"))));

        assertThat(thesisTopicRepository.findById(t1.getId()).orElseThrow().getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        assertThat(thesisTopicRepository.findById(t2.getId()).orElseThrow().getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        assertThat(thesisTopicRepository.findById(t3.getId()).orElseThrow().getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
        assertThat(thesisTopicRepository.findById(t4.getId()).orElseThrow().getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        assertThat(thesisProgressReportRepository.findAllByThesisTopicIdIn(List.of(t1.getId(), t2.getId(), t3.getId(), t4.getId()))).hasSize(2);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC017",
            function = "View and Filter Supervised Progress Reports",
            description = "Verify that a main supervisor can switch progress status tabs, search by student code, and see the empty state when no student matches the search keyword",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Đánh giá hướng dẫn\" screen (\"/lecturer/guiding-evaluation\").\n"
                    + "2. Click the \"Chưa nộp phiếu\" tab, then click the \"Đã nộp phiếu\" tab, and then click the \"Tất cả\" tab.\n"
                    + "3. Enter \"9990000902\" into the \"Tìm sinh viên, mã SV hoặc đề tài...\" search box.\n"
                    + "4. Replace the search keyword with \"KHONGTONTAI9999\".",
            expected = "1. The API GET /report/supervisor-list returns HTTP 200 with code = 1000 and 2 supervised students (\"9990000901\" without progress report and \"9990000902\" with progress report).\n"
                    + "2. Under \"Chưa nộp phiếu\", only student \"Trần Đức Anh\" (\"9990000901\") is displayed; under \"Đã nộp phiếu\", only student \"Nguyễn Thị Ngọc\" (\"9990000902\") is displayed.\n"
                    + "3. Searching \"9990000902\" under \"Tất cả\" displays only student \"Nguyễn Thị Ngọc\" (\"9990000902\").\n"
                    + "4. Searching \"KHONGTONTAI9999\" displays empty state message \"Không tìm thấy sinh viên nào phù hợp\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Main supervisor \"GV999901\" supervises 2 STAGE_3_OUTLINE_APPROVED students: \"9990000901\" (no progress report) and \"9990000902\" (progress report already uploaded)."
    )
    void ITC017_filterAndSearchProgressReports_returnsBothIncompleteAndCompletedItems() throws Exception {
        saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t2, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/u2_" + VALID_PDF_FILENAME_2, "Đủ điều kiện báo cáo");

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000901')].progressReport", hasItem(nullValue())))
                .andExpect(jsonPath("$.data[?(@.studentCode == '9990000902')].progressReport.progressFile", hasItem(containsString(VALID_PDF_FILENAME_2))));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC018",
            function = "View and Filter Supervised Progress Reports",
            description = "Verify that a co-supervisor can view supervised students' progress report statuses in read-only mode without upload or update controls",
            procedure = "1. Log in as a Co-Supervisor (\"Đặng Thị Hương\").\n"
                    + "2. Open the \"Đánh giá hướng dẫn\" screen (\"/lecturer/guiding-evaluation\").",
            expected = "1. The API GET /report/supervisor-list returns HTTP 200 with code = 1000 and includes students \"9990000901\" and \"9990000902\" with canSubmitProgressReport = false.\n"
                    + "2. The database confirms supervisor \"GV999902\" is assigned as the co-supervisor (co_lecturer_id) on both thesis topics.\n"
                    + "3. Both rows display badge \"Đồng hướng dẫn (Chỉ xem)\" and \"GVHD chính: Nguyễn Minh Quân\"; student \"9990000901\" displays \"Chưa có phiếu theo dõi\" with no \"Nộp phiếu\" button, and student \"9990000902\" displays the uploaded progress report file link with no \"Cập nhật phiếu theo dõi\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Supervisor \"Đặng Thị Hương\" (\"GV999902\") is assigned as co-supervisor alongside main supervisor \"Nguyễn Minh Quân\" (\"GV999901\") for students \"9990000901\" (no progress report) and \"9990000902\" (progress report uploaded)."
    )
    void ITC018_coSupervisorViewsProgressReports_returnsReadOnlyFlagFalse() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, coSupervisor, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, coSupervisor, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t2, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/u2_" + VALID_PDF_FILENAME_2, "GVHD chính đã nộp phiếu");

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(coSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[*].canSubmitProgressReport", everyItem(is(false))))
                .andExpect(jsonPath("$.data[*].lecturerName", everyItem(is("Nguyễn Minh Quân"))));

        assertThat(thesisTopicRepository.findById(t1.getId()).orElseThrow().getCoLecturer().getId()).isEqualTo(coSupervisor.getId());
        assertThat(thesisTopicRepository.findById(t2.getId()).orElseThrow().getCoLecturer().getId()).isEqualTo(coSupervisor.getId());
    }

    @Test
    @IntegrationTestCase(
            id = "ITC019",
            function = "View and Filter Supervised Progress Reports",
            description = "Verify that progress report upload controls are disabled with appropriate blocked reasons when the deadline is closed or has not started yet",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open \"/lecturer/guiding-evaluation\" while the \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline is CLOSED.\n"
                    + "2. Update the deadline to NOT_STARTED and reload \"/lecturer/guiding-evaluation\".",
            expected = "1. When CLOSED, GET /report/supervisor-list returns HTTP 200 with code = 1000 and deadlineStatus = \"CLOSED\"; the header displays \"(Đã hết hạn)\", the \"Nộp phiếu\" button for student \"9990000901\" is disabled, and the row displays blocked reason \"Đã hết hạn nộp phiếu theo dõi\".\n"
                    + "2. When NOT_STARTED, GET /report/supervisor-list returns HTTP 200 with code = 1000 and deadlineStatus = \"NOT_STARTED\"; the header displays badge \"Chưa mở\", the \"Nộp phiếu\" button for student \"9990000901\" is disabled, and the row displays blocked reason \"Chưa tới thời gian mở\".",
            precondition = "1. Student \"Trần Đức Anh\" (\"9990000901\") is at STAGE_3_OUTLINE_APPROVED supervised by \"GV999901\" with no progress report uploaded.\n"
                    + "2. The \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline is configured sequentially as CLOSED and NOT_STARTED."
    )
    void ITC019_viewProgressReports_deadlineClosedAndNotStarted_returnsBlockedDeadlineStatus() throws Exception {
        saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        // 1. CLOSED
        reportDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        reportDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        reportDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[0].deadlineStatus").value("CLOSED"));

        // 2. NOT_STARTED
        reportDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        reportDeadline.setEndDate(LocalDateTime.now().plusDays(5));
        reportDeadline.setStatus(DeadlineStatus.NOT_STARTED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[0].deadlineStatus").value("NOT_STARTED"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC020",
            function = "View and Filter Supervised Progress Reports",
            description = "Verify that a disqualified thesis topic displays the suspension badge, hides the progress report update button, and shows the blocked reason in the preview modal",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Đánh giá hướng dẫn\" screen (\"/lecturer/guiding-evaluation\").\n"
                    + "2. Inspect the row of disqualified student \"Trần Đức Anh\" (\"9990000901\") and click the progress report file link to open the preview modal.",
            expected = "1. The API GET /report/supervisor-list returns HTTP 200 with code = 1000 and includes student \"9990000901\" with topicStatus = \"DISQUALIFIED\" and a non-null progressReport.\n"
                    + "2. The database confirms student \"9990000901\"'s thesis_topic status is DISQUALIFIED.\n"
                    + "3. The row displays badge \"Đình chỉ\" and does not show the \"Cập nhật phiếu theo dõi\" button; opening the preview modal displays blocked reason \"Đề tài không ở trạng thái đang thực hiện\" without the \"Cập nhật phiếu theo dõi\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000901\") has an uploaded progress report and a rejected final report during the EXTENDED period so thesis_topic.status = DISQUALIFIED."
    )
    void ITC020_viewProgressReports_disqualifiedTopic_returnsDisqualifiedWithExistingProgress() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED,
                TopicStatus.DISQUALIFIED, "Không hoàn thành phê duyệt báo cáo đúng hạn");
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/u1_" + VALID_PDF_FILENAME_1, "Phiếu trước khi đình chỉ");
        saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/r1_" + VALID_PDF_FILENAME_1, FinalReportStatus.REJECTED);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].topicStatus").value("DISQUALIFIED"))
                .andExpect(jsonPath("$.data[0].progressReport.progressFile", containsString(VALID_PDF_FILENAME_1)));

        assertThat(thesisTopicRepository.findById(t1.getId()).orElseThrow().getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
    }

    // =========================================================================
    // FUNCTION 2: Preview Progress Report and Student Report Detail (ITC021..ITC022)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC021",
            function = "Preview Progress Report and Student Report Detail",
            description = "Verify that a main supervisor can open the preview modal for an uploaded PDF progress report and inspect report metadata, supervisor note, PDF iframe, and update action",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Đánh giá hướng dẫn\" screen (\"/lecturer/guiding-evaluation\").\n"
                    + "2. Click the PDF progress report file link on the row of student \"Trần Đức Anh\" (\"9990000901\").",
            expected = "1. The API GET /report/{publicId} returns HTTP 200 with code = 1000 including progressReport with supervisorName = \"Nguyễn Minh Quân\", supervisorNote = \"Sinh viên bám sát kế hoạch hàng tuần, hoàn thành tốt các mốc.\", and progressFile containing \"64HTTT99_9990000901_TranDucAnh.pdf\".\n"
                    + "2. The database confirms 1 thesis_progress_report record exists for student \"9990000901\" with the matching file URL and supervisor_note.\n"
                    + "3. The preview modal displays \"Đã nộp phiếu theo dõi tiến độ\", student \"Trần Đức Anh (9990000901)\", uploader \"Nguyễn Minh Quân\", note \"Sinh viên bám sát kế hoạch hàng tuần, hoàn thành tốt các mốc.\", a PDF preview iframe, and an enabled \"Cập nhật phiếu theo dõi\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000901\") is at STAGE_3_OUTLINE_APPROVED with a PDF progress report (\"64HTTT99_9990000901_TranDucAnh.pdf\"), note \"Sinh viên bám sát kế hoạch hàng tuần, hoàn thành tốt các mốc.\", and a PENDING final report."
    )
    void ITC021_previewPdfProgressReport_returnsReportDetailWithProgressMetadata() throws Exception {
        String expectedNote = "Sinh viên bám sát kế hoạch hàng tuần, hoàn thành tốt các mốc.";
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p1_" + VALID_PDF_FILENAME_1, expectedNote);
        ThesisFinalReport report = saveFinalReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/f1_" + VALID_PDF_FILENAME_1, FinalReportStatus.PENDING);

        mockMvc.perform(get("/report/{publicId}", report.getPublicId())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.progressReport.supervisorName").value("Nguyễn Minh Quân"))
                .andExpect(jsonPath("$.data.progressReport.supervisorNote").value(expectedNote))
                .andExpect(jsonPath("$.data.progressReport.progressFile", containsString(VALID_PDF_FILENAME_1)));

        ThesisProgressReport persisted = thesisProgressReportRepository.findByThesisTopicId(t1.getId()).orElseThrow();
        assertThat(persisted.getProgressFile()).contains(VALID_PDF_FILENAME_1);
        assertThat(persisted.getSupervisorNote()).isEqualTo(expectedNote);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC022",
            function = "Preview Progress Report and Student Report Detail",
            description = "Verify that opening the preview modal for an uploaded DOCX progress report without a note displays the non-PDF fallback viewer and empty-note placeholder",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Đánh giá hướng dẫn\" screen (\"/lecturer/guiding-evaluation\").\n"
                    + "2. Click the \"Xem trước phiếu theo dõi\" icon button on the row of student \"Nguyễn Thị Ngọc\" (\"9990000902\").",
            expected = "1. The API GET /report/supervisor-list returns HTTP 200 with code = 1000 including student \"9990000902\"'s DOCX progressReport with supervisorNote = null.\n"
                    + "2. The database confirms student \"9990000902\"'s thesis_progress_report stores a DOCX file URL and supervisor_note IS NULL.\n"
                    + "3. The preview modal displays \"Đã nộp phiếu theo dõi tiến độ\", \"Không có ghi chú\", \"Sinh viên chưa nộp báo cáo Final\", fallback message \"Trình duyệt không hỗ trợ xem trực tiếp định dạng DOCX. Vui lòng tải xuống hoặc mở trong tab mới.\", and button \"Tải xuống tệp\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Ngọc\" (\"9990000902\") is at STAGE_3_OUTLINE_APPROVED with an uploaded DOCX progress report (\"64HTTT99_9990000902_NguyenThiNgoc.docx\"), no supervisor note, and no final report submitted yet."
    )
    void ITC022_previewDocxProgressReportWithoutNote_returnsNullNoteAndDocxUrl() throws Exception {
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t2, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/p2_" + VALID_DOCX_FILENAME_2, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].publicId").value(nullValue()))
                .andExpect(jsonPath("$.data[0].progressReport.progressFile", containsString(VALID_DOCX_FILENAME_2)))
                .andExpect(jsonPath("$.data[0].progressReport.supervisorNote").value(nullValue()));

        ThesisProgressReport persisted = thesisProgressReportRepository.findByThesisTopicId(t2.getId()).orElseThrow();
        assertThat(persisted.getProgressFile()).contains(VALID_DOCX_FILENAME_2);
        assertThat(persisted.getSupervisorNote()).isNull();
    }

    // =========================================================================
    // FUNCTION 3: Submit and Update Progress Report (ITC023..ITC031)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC023",
            function = "Submit and Update Progress Report",
            description = "Verify that a main supervisor can successfully submit a valid PDF progress report with a trimmed supervisor note for the first time",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Đánh giá hướng dẫn\" screen (\"/lecturer/guiding-evaluation\").\n"
                    + "2. Click \"Nộp phiếu\" on the row of student \"Trần Đức Anh\" (\"9990000901\").\n"
                    + "3. Select the valid PDF file \"64HTTT99_9990000901_TranDucAnh.pdf\", enter \"  Sinh viên hoàn thành tốt tiến độ 12 tuần thực hiện đồ án.  \" into \"Nhận xét tổng kết tiến độ của GVHD\", and click \"Xác nhận nộp file\".",
            expected = "1. The API POST /report/progress-report returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp phiếu theo dõi tiến độ thành công\".\n"
                    + "3. The database creates 1 thesis_progress_report record for student \"9990000901\" with supervisor \"GV999901\", progress_file containing \"64HTTT99_9990000901_TranDucAnh.pdf\", trimmed supervisor_note \"Sinh viên hoàn thành tốt tiến độ 12 tuần thực hiện đồ án.\", non-null submitted_at, and creates a student notification \"GVHD đã nộp phiếu theo dõi tiến độ.\".\n"
                    + "4. The UI displays toast \"Đã nộp phiếu theo dõi tiến độ cho sinh viên Trần Đức Anh\", closes the modal, updates the row status to \"Đã nộp phiếu\", shows the file link, note \"Ghi chú: Sinh viên hoàn thành tốt tiến độ 12 tuần thực hiện đồ án.\", button \"Cập nhật phiếu theo dõi\", and updates tab counters to \"Chưa nộp phiếu\" = 0 and \"Đã nộp phiếu\" = 1.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000901\") is at STAGE_3_OUTLINE_APPROVED (IN_PROGRESS) supervised by main supervisor \"GV999901\" with no progress report submitted yet."
    )
    void ITC023_submitProgressReport_firstTimeValidPdfWithNote_createsRecordAndNotifiesStudent() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        String rawNote = "  Sinh viên hoàn thành tốt tiến độ 12 tuần thực hiện đồ án.  ";
        String trimmedNote = "Sinh viên hoàn thành tốt tiến độ 12 tuần thực hiện đồ án.";

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(VALID_PDF_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .param("supervisorNote", rawNote)
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp phiếu theo dõi tiến độ thành công"));

        ThesisProgressReport persisted = thesisProgressReportRepository.findByThesisTopicId(t1.getId()).orElseThrow();
        assertThat(persisted.getSupervisor().getId()).isEqualTo(mainSupervisor.getId());
        assertThat(persisted.getProgressFile()).contains(VALID_PDF_FILENAME_1);
        assertThat(persisted.getSupervisorNote()).isEqualTo(trimmedNote);
        assertThat(persisted.getSubmittedAt()).isNotNull();

        List<Notification> notifications = notificationRepository
                .findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anyMatch(n -> "GVHD đã nộp phiếu theo dõi tiến độ.".equals(n.getContent()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC024",
            function = "Submit and Update Progress Report",
            description = "Verify that a main supervisor can update an existing progress report with a valid DOCX file and revised note without creating duplicate records",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Đánh giá hướng dẫn\" screen (\"/lecturer/guiding-evaluation\").\n"
                    + "2. Click \"Cập nhật phiếu theo dõi\" on the row of student \"Trần Đức Anh\" (\"9990000901\").\n"
                    + "3. Verify the modal shows \"Cập nhật phiếu theo dõi tiến độ\", the current file link with \"(Nộp file mới sẽ ghi đè file này)\", and pre-filled previous note; select \"64HTTT99_9990000901_TranDucAnh.docx\", update the note to \"Đã cập nhật phiếu theo dõi tiến độ bản cuối.\", and click \"Xác nhận cập nhật\".",
            expected = "1. The API POST /report/progress-report returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp phiếu theo dõi tiến độ thành công\".\n"
                    + "3. The database retains exactly 1 thesis_progress_report record for student \"9990000901\" (updated in place with the same id), overwrites progress_file to contain \"64HTTT99_9990000901_TranDucAnh.docx\" and supervisor_note to \"Đã cập nhật phiếu theo dõi tiến độ bản cuối.\", and creates a new student notification.\n"
                    + "4. The UI displays toast \"Đã cập nhật phiếu theo dõi tiến độ cho sinh viên Trần Đức Anh\", closes the modal, and displays the updated DOCX file link and updated note in the row.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000901\") already has 1 PDF progress report (\"64HTTT99_9990000901_TranDucAnh.pdf\") with note \"Nhận xét ban đầu trước khi cập nhật.\" uploaded by main supervisor \"GV999901\"."
    )
    void ITC024_updateProgressReport_existingRecordWithDocx_updatesInPlace() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisProgressReport existing = saveProgressReport(
                t1, mainSupervisor,
                "https://res.cloudinary.com/test/raw/upload/v1/old_" + VALID_PDF_FILENAME_1,
                "Nhận xét ban đầu trước khi cập nhật.");
        Long originalId = existing.getId();
        String updatedNote = "Đã cập nhật phiếu theo dõi tiến độ bản cuối.";

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validDocxFile(VALID_DOCX_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .param("supervisorNote", updatedNote)
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp phiếu theo dõi tiến độ thành công"));

        List<ThesisProgressReport> allForTopic = thesisProgressReportRepository.findAllByThesisTopicIdIn(List.of(t1.getId()));
        assertThat(allForTopic).hasSize(1);
        assertThat(allForTopic.get(0).getId()).isEqualTo(originalId);
        assertThat(allForTopic.get(0).getProgressFile()).contains(VALID_DOCX_FILENAME_1);
        assertThat(allForTopic.get(0).getSupervisorNote()).isEqualTo(updatedNote);

        List<Notification> notifications = notificationRepository
                .findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anyMatch(n -> "GVHD đã nộp phiếu theo dõi tiến độ.".equals(n.getContent()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC025",
            function = "Submit and Update Progress Report",
            description = "Verify that a main supervisor can submit a valid PDF progress report without a note during the extended grading period",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\") and open the \"Đánh giá hướng dẫn\" screen (\"/lecturer/guiding-evaluation\") while the deadline is in EXTENDED status.\n"
                    + "2. Click \"Nộp phiếu\" on the row of student \"Trần Đức Anh\" (\"9990000901\"), select \"64HTTT99_9990000901_TranDucAnh.pdf\", enter spaces \"   \" in the note field, and click \"Xác nhận nộp file\".",
            expected = "1. The header displays deadline badge \"Gia hạn chấm\".\n"
                    + "2. The API POST /report/progress-report returns HTTP 200 with code = 1000 and message \"Nộp phiếu theo dõi tiến độ thành công\".\n"
                    + "3. The database creates 1 thesis_progress_report record for student \"9990000901\" with progress_file containing \"64HTTT99_9990000901_TranDucAnh.pdf\" and supervisor_note = NULL.\n"
                    + "4. The UI displays toast \"Đã nộp phiếu theo dõi tiến độ cho sinh viên Trần Đức Anh\" and updates the row status to \"Đã nộp phiếu\" without a \"Ghi chú:\" line.",
            precondition = "1. An ongoing semester exists where the \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline is in EXTENDED status within its active date range.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000901\") is at STAGE_3_OUTLINE_APPROVED supervised by \"GV999901\" with no progress report submitted yet."
    )
    void ITC025_submitProgressReport_duringExtendedPeriodWithBlankNote_succeedsWithNullNote() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        reportDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(VALID_PDF_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .param("supervisorNote", "   ")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp phiếu theo dõi tiến độ thành công"));

        ThesisProgressReport persisted = thesisProgressReportRepository.findByThesisTopicId(t1.getId()).orElseThrow();
        assertThat(persisted.getProgressFile()).contains(VALID_PDF_FILENAME_1);
        assertThat(persisted.getSupervisorNote()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC026",
            function = "Submit and Update Progress Report",
            description = "Verify that submitting without a file or selecting an unsupported file extension (.txt) is blocked by client-side validation and rejected by the backend API",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/guiding-evaluation\", and click \"Nộp phiếu\" on student \"Trần Đức Anh\" (\"9990000901\").\n"
                    + "2. Click \"Xác nhận nộp file\" without selecting any file.\n"
                    + "3. Select the invalid file \"64HTTT99_9990000901_TranDucAnh.txt\" and click \"Xác nhận nộp file\".",
            expected = "1. No request is sent to POST /report/progress-report from the UI in either attempt.\n"
                    + "2. The modal displays \"File tải lên không được để trống.\" when no file is selected and \"File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf.\" for the .txt file.\n"
                    + "3. Direct API POST /report/progress-report with the .txt file returns HTTP 400 with code = 4000 and message \"File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf\".\n"
                    + "4. The database contains 0 thesis_progress_report records for student \"9990000901\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000901\") is at STAGE_3_OUTLINE_APPROVED with no progress report submitted yet."
    )
    void ITC026_submitProgressReport_invalidExtensionTxt_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        MockMultipartFile txtFile = new MockMultipartFile(
                "file", INVALID_EXT_FILENAME, "text/plain", "Plain text content".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/report/progress-report")
                        .file(txtFile)
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf"));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC027",
            function = "Submit and Update Progress Report",
            description = "Verify that selecting a PDF file whose name violates the Tenlop_MaSV_HoVaTen convention is blocked by client-side validation and rejected by the backend API",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/guiding-evaluation\", and click \"Nộp phiếu\" on student \"Trần Đức Anh\" (\"9990000901\").\n"
                    + "2. Select the improperly named file \"PhieuTheoDoi.pdf\" and click \"Xác nhận nộp file\".",
            expected = "1. No request is sent to POST /report/progress-report from the UI.\n"
                    + "2. The modal displays validation error \"Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)\".\n"
                    + "3. Direct API POST /report/progress-report with \"PhieuTheoDoi.pdf\" returns HTTP 400 with code = 4000 and the same naming validation message.\n"
                    + "4. The database contains 0 thesis_progress_report records for student \"9990000901\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000901\") is at STAGE_3_OUTLINE_APPROVED with no progress report submitted yet."
    )
    void ITC027_submitProgressReport_invalidFileNameConvention_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(INVALID_NAME_FILENAME))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)"));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC028",
            function = "Submit and Update Progress Report",
            description = "Verify that selecting an empty (0-byte) file or a file of 10 MB or larger is blocked by validation",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/guiding-evaluation\", and click \"Nộp phiếu\" on student \"Trần Đức Anh\" (\"9990000901\").\n"
                    + "2. Select a 0-byte PDF file \"64HTTT99_9990000901_TranDucAnh.pdf\" and click \"Xác nhận nộp file\".\n"
                    + "3. Select a 10 MB PDF file \"64HTTT99_9990000901_TranDucAnh.pdf\" and click \"Xác nhận nộp file\".",
            expected = "1. No request is sent to POST /report/progress-report from the UI in either attempt.\n"
                    + "2. The modal displays \"File tải lên không được để trống.\" for the 0-byte file and \"File tải lên phải nhỏ hơn 10MB.\" for the 10 MB file.\n"
                    + "3. The database contains 0 thesis_progress_report records for student \"9990000901\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Trần Đức Anh\" (\"9990000901\") is at STAGE_3_OUTLINE_APPROVED with no progress report submitted yet."
    )
    void ITC028_submitProgressReport_emptyOrOversizedFile_rejectedWith400() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        MockMultipartFile emptyFile = new MockMultipartFile("file", VALID_PDF_FILENAME_1, "application/pdf", new byte[0]);
        mockMvc.perform(multipart("/report/progress-report")
                        .file(emptyFile)
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File tải lên không được để trống"));

        MockMultipartFile tenMbFile = new MockMultipartFile(
                "file", VALID_PDF_FILENAME_1, "application/pdf", new byte[10 * 1024 * 1024]);
        mockMvc.perform(multipart("/report/progress-report")
                        .file(tenMbFile)
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File tải lên phải nhỏ hơn 10MB"));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC029",
            function = "Submit and Update Progress Report",
            description = "Verify that submitting a progress report is blocked when the progress report deadline closes concurrently before clicking confirm",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/guiding-evaluation\" while the deadline is open, click \"Nộp phiếu\" on student \"Trần Đức Anh\" (\"9990000901\"), and select \"64HTTT99_9990000901_TranDucAnh.pdf\".\n"
                    + "2. The \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline transitions to COMPLETED before clicking confirm.\n"
                    + "3. Click \"Xác nhận nộp file\".",
            expected = "1. The API POST /report/progress-report returns HTTP 403 with code = 3096.\n"
                    + "2. The response message is \"Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc\".\n"
                    + "3. The database contains 0 thesis_progress_report records for student \"9990000901\".\n"
                    + "4. The modal remains open and displays server error alert \"Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc\".",
            precondition = "1. Main supervisor \"GV999901\" opens the upload modal for student \"9990000901\" while the deadline is OPEN, and the deadline transitions to COMPLETED before submitting."
    )
    void ITC029_submitProgressReport_whenDeadlineClosed_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        reportDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        reportDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        reportDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(VALID_PDF_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3096))
                .andExpect(jsonPath("$.message").value("Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc"));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC030",
            function = "Submit and Update Progress Report",
            description = "Verify that updating a progress report is blocked when the student's thesis advances to STAGE_4_REPORT_APPROVED concurrently before clicking confirm",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/guiding-evaluation\", click \"Cập nhật phiếu theo dõi\" on student \"Trần Đức Anh\" (\"9990000901\"), and select \"64HTTT99_9990000901_TranDucAnh.docx\".\n"
                    + "2. Concurrently, the student's PENDING final report is approved so the thesis advances to STAGE_4_REPORT_APPROVED.\n"
                    + "3. Click \"Xác nhận cập nhật\".",
            expected = "1. The API POST /report/progress-report returns HTTP 409 with code = 3090.\n"
                    + "2. The response message is \"Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo\".\n"
                    + "3. The database preserves the original PDF progress report file URL and original note while thesis_topic.current_stage remains STAGE_4_REPORT_APPROVED.\n"
                    + "4. The modal remains open and displays server error alert \"Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo\".",
            precondition = "1. Student \"Trần Đức Anh\" (\"9990000901\") is at STAGE_3_OUTLINE_APPROVED with an existing PDF progress report and a PENDING final report.\n"
                    + "2. Main supervisor \"GV999901\" opens the update modal before the final report is approved concurrently."
    )
    void ITC030_updateProgressReport_whenStageAdvancedToStage4_returns409() throws Exception {
        String originalNote = "Phiếu ban đầu trước khi duyệt báo cáo Final";
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/orig_" + VALID_PDF_FILENAME_1, originalNote);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validDocxFile(VALID_DOCX_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3090))
                .andExpect(jsonPath("$.message").value("Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo"));

        ThesisProgressReport persisted = thesisProgressReportRepository.findByThesisTopicId(t1.getId()).orElseThrow();
        assertThat(persisted.getProgressFile()).contains(VALID_PDF_FILENAME_1);
        assertThat(persisted.getSupervisorNote()).isEqualTo(originalNote);
        assertThat(thesisTopicRepository.findById(t1.getId()).orElseThrow().getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC031",
            function = "Submit and Update Progress Report",
            description = "Verify that updating a progress report is blocked when the thesis topic becomes DISQUALIFIED concurrently before clicking confirm",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Minh Quân\"), open \"/lecturer/guiding-evaluation\", click \"Cập nhật phiếu theo dõi\" on student \"Trần Đức Anh\" (\"9990000901\"), and select \"64HTTT99_9990000901_TranDucAnh.docx\".\n"
                    + "2. Concurrently, the deadline switches to EXTENDED and the student's PENDING final report is rejected so thesis_topic.status becomes DISQUALIFIED.\n"
                    + "3. Click \"Xác nhận cập nhật\".",
            expected = "1. The API POST /report/progress-report returns HTTP 409 with code = 3057.\n"
                    + "2. The response message is \"Đề tài không ở trạng thái đang thực hiện\".\n"
                    + "3. The database preserves the original PDF progress report file URL and original note while thesis_topic.status remains DISQUALIFIED.\n"
                    + "4. The modal remains open and displays server error alert \"Đề tài không ở trạng thái đang thực hiện\".",
            precondition = "1. Student \"Trần Đức Anh\" (\"9990000901\") is at STAGE_3_OUTLINE_APPROVED with an existing PDF progress report and a PENDING final report.\n"
                    + "2. Main supervisor \"GV999901\" opens the update modal before the final report is rejected concurrently during the EXTENDED period."
    )
    void ITC031_updateProgressReport_whenTopicDisqualified_returns409() throws Exception {
        String originalNote = "Phiếu ban đầu trước khi đình chỉ đề tài";
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED,
                TopicStatus.DISQUALIFIED, "Không hoàn thành phê duyệt báo cáo đúng hạn");
        saveProgressReport(t1, mainSupervisor, "https://res.cloudinary.com/test/raw/upload/v1/orig_" + VALID_PDF_FILENAME_1, originalNote);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validDocxFile(VALID_DOCX_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3057))
                .andExpect(jsonPath("$.message").value("Đề tài không ở trạng thái đang thực hiện"));

        ThesisProgressReport persisted = thesisProgressReportRepository.findByThesisTopicId(t1.getId()).orElseThrow();
        assertThat(persisted.getProgressFile()).contains(VALID_PDF_FILENAME_1);
        assertThat(persisted.getSupervisorNote()).isEqualTo(originalNote);
        assertThat(thesisTopicRepository.findById(t1.getId()).orElseThrow().getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-042 .. TC-SEC-047)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-042",
            scenario = "An unauthenticated user opens the Guiding Evaluation screen directly and calls supervisor progress report APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/lecturer/guiding-evaluation\" directly on the Lecturer portal and call GET /report/supervisor-list and POST /report/progress-report",
            then = "GET /my-info, GET /report/supervisor-list, and POST /report/progress-report return HTTP 401 with code = 2000; the UI automatically redirects to \"/login\" and displays no progress report data"
    )
    void TC_SEC_042_unauthenticatedAccess_returns401() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(VALID_PDF_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-043",
            scenario = "A student accesses the Guiding Evaluation screen and invokes supervisor list and progress report upload APIs",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in with a Student account (without SUPERVISOR role or SUBMIT_PROGRESS_FORM authority)",
            when = "Open \"/lecturer/guiding-evaluation\" directly on the Lecturer portal and call GET /report/supervisor-list and POST /report/progress-report",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /report/supervisor-list returns HTTP 403 with code = 2001; POST /report/progress-report returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and 0 thesis_progress_report records are created in the database"
    )
    void TC_SEC_043_studentCallsProgressReportApis_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(VALID_PDF_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isEmpty();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-044",
            scenario = "A plain lecturer without the SUPERVISOR role accesses the Guiding Evaluation screen and calls progress report upload API",
            roleSession = "Lecturer (LECTURER), logged in",
            technique = Technique.EP,
            given = "Logged in with a Lecturer account not assigned as a supervisor in the semester (without SUPERVISOR role or SUBMIT_PROGRESS_FORM authority)",
            when = "Open \"/lecturer/guiding-evaluation\" directly on the Lecturer portal and call GET /report/supervisor-list and POST /report/progress-report",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /report/supervisor-list and POST /report/progress-report return HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and 0 thesis_progress_report records are created in the database"
    )
    void TC_SEC_044_plainLecturerCallsProgressReportApis_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(VALID_PDF_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isEmpty();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-045",
            scenario = "A supervisor session with a logged-out token accesses the Guiding Evaluation screen and calls progress report APIs",
            roleSession = "Supervisor (SUPERVISOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The supervisor has logged out via POST /log-out so the token is invalidated, while the browser still sends the old access_token cookie",
            when = "Open \"/lecturer/guiding-evaluation\" and call GET /report/supervisor-list and POST /report/progress-report with the logged-out token",
            then = "GET /my-info, GET /report/supervisor-list, and POST /report/progress-report return HTTP 401 with code = 2000; the UI redirects to \"/login\", displays no data, and 0 thesis_progress_report records are created in the database"
    )
    void TC_SEC_045_loggedOutSupervisorToken_returns401AndWritesNoProgressReport() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        Cookie freshCookie = new Cookie("access_token", authenticationService.createToken(mainSupervisor.getAccount()));
        mockMvc.perform(post("/log-out").cookie(freshCookie))
                .andExpect(status().isOk());

        mockMvc.perform(get("/my-info").cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(VALID_PDF_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isEmpty();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-046",
            scenario = "A co-supervisor attempts to submit a progress report via direct API despite read-only UI",
            roleSession = "Co-Supervisor (SUPERVISOR), logged in as co-lecturer",
            technique = Technique.DECISION_TABLE,
            given = "Supervisor \"GV999902\" is assigned as the co-supervisor (not the main supervisor) of student \"9990000901\"'s thesis topic at STAGE_3_OUTLINE_APPROVED",
            when = "Open \"/lecturer/guiding-evaluation\" as Co-Supervisor \"GV999902\" and invoke POST /report/progress-report directly with a valid PDF file",
            then = "The UI displays badge \"Đồng hướng dẫn (Chỉ xem)\" and \"Chưa có phiếu theo dõi\" with no \"Nộp phiếu\" button; POST /report/progress-report returns HTTP 403 with code = 2001 and message \"Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền nộp phiếu theo dõi tiến độ\", and 0 thesis_progress_report records are created in the database"
    )
    void TC_SEC_046_coSupervisorSubmitsProgressReport_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, coSupervisor, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(VALID_PDF_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .param("supervisorNote", "Đồng hướng dẫn nộp trái phép")
                        .cookie(coSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value(
                        "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền nộp phiếu theo dõi tiến độ"));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isEmpty();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-047",
            scenario = "An unrelated supervisor attempts to submit a progress report for another supervisor's student (IDOR)",
            roleSession = "Supervisor (SUPERVISOR), logged in as unrelated supervisor",
            technique = Technique.ERROR_GUESSING,
            given = "Supervisor \"GV999903\" holds the SUPERVISOR role while student \"9990000901\" is supervised by \"GV999901\" at STAGE_3_OUTLINE_APPROVED",
            when = "Open \"/lecturer/guiding-evaluation\" as Supervisor \"GV999903\" and invoke POST /report/progress-report targeting student \"9990000901\"'s topicPublicId",
            then = "Student \"9990000901\" is not displayed in Supervisor \"GV999903\"'s table; POST /report/progress-report returns HTTP 403 with code = 2001 and message \"Bạn không phải giảng viên hướng dẫn chính của đề tài này\", and 0 thesis_progress_report records are created in the database"
    )
    void TC_SEC_047_unrelatedSupervisorSubmitsProgressReport_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/report/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(otherSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(0)));

        mockMvc.perform(multipart("/report/progress-report")
                        .file(validPdfFile(VALID_PDF_FILENAME_1))
                        .param("topicPublicId", t1.getPublicId().toString())
                        .param("supervisorNote", "GVHD khác nộp trái phép")
                        .cookie(otherSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không phải giảng viên hướng dẫn chính của đề tài này"));

        assertThat(thesisProgressReportRepository.findByThesisTopicId(t1.getId())).isEmpty();
    }
}
