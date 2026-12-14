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
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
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
        name = "Student Submit Final Report",
        sheet = "NopBaoCao",
        requirement = "Verify viewing final report overview, progress report, and submission history; submitting and resubmitting final reports (first submission, pending overwrite, resubmission after REQUEST_CHANGES); file/business/deadline validation; notifications; and access control for the Student role",
        description = "Integration tests covering student final report overview, progress report display, stage/status/deadline states (OPEN/CLOSED/NOT_STARTED/EXTENDED), PDF/DOCX submission and resubmission, file format/naming/size validation, closed-deadline and finalized-report guards, notifications to main supervisor, and RBAC/session/IDOR security checks",
        precondition = "An ongoing semester exists with configured report submission deadline; students and main supervisors are assigned in the semester"
)
class NopBaoCaoIntegrationTest {

    private static final String OFFICIAL_TITLE_DEFAULT = "Hệ thống phân tích dữ liệu học tập sinh viên";
    private static final String VALID_PDF_FILENAME = "64HTTT99_9990000801_NguyenMinhAnh.pdf";
    private static final String VALID_DOCX_FILENAME = "64HTTT99_9990000801_NguyenMinhAnh.docx";
    private static final String PROGRESS_PDF_FILENAME = "64HTTT99_9990000801_TienDo.pdf";
    private static final String PLAGIARISM_PDF_FILENAME = "64HTTT99_9990000801_DaoVan.pdf";
    private static final String INVALID_EXT_FILENAME = "64HTTT99_9990000801_NguyenMinhAnh.txt";
    private static final String INVALID_NAME_FILENAME = "BaoCaoFinal.pdf";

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
    private Teacher headOfMajor;

    private Student student1;
    private Student student2;

    private Cookie student1Cookie;
    private Cookie student2Cookie;
    private Cookie mainSupervisorCookie;
    private Cookie headOfMajorCookie;

    @BeforeEach
    void setUp() {
        when(cloudinaryFunction.uploadFile(any(MultipartFile.class))).thenAnswer(inv -> {
            MultipartFile f = inv.getArgument(0);
            String fileName = f != null && f.getOriginalFilename() != null ? f.getOriginalFilename() : "report.pdf";
            return "https://res.cloudinary.com/test/raw/upload/v1/00000000-0000-0000-0000-000000000001_" + fileName;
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
                    .name("Học kỳ Kiểm thử ITC Nộp Báo Cáo 2026-2027")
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
        Role hodRole = roleRepository.findById("HEAD_OF_MAJOR").orElseThrow();

        // Khởi tạo giảng viên hướng dẫn và trưởng bộ môn test sạch trong transaction
        mainSupervisor = upsertTestTeacher(
                "GV999801", "itc.mock.svreport.gv.999801@tlu.edu.vn", "Trần Minh", "Tuấn",
                "0989981801", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, mainSupervisor, 20);
        notificationRepository.deleteAllByAccountId(mainSupervisor.getAccount().getId());

        headOfMajor = upsertTestTeacher(
                "GV999803", "itc.mock.svreport.hod.999803@tlu.edu.vn", "Nguyễn Văn", "Bình",
                "0989981803", tsTitle, major, hodRole);

        // Khởi tạo 2 sinh viên test sạch trong transaction
        student1 = upsertTestStudent(
                "9990000801", "itc.mock.svreport.sv.9990000801@gmail.com", "Nguyễn Minh", "Anh",
                "0989981101", major, studentRole);
        student2 = upsertTestStudent(
                "9990000802", "itc.mock.svreport.sv.9990000802@gmail.com", "Vũ Hoàng", "Nam",
                "0989981102", major, studentRole);

        student1Cookie = new Cookie("access_token", authenticationService.createToken(student1.getAccount()));
        student2Cookie = new Cookie("access_token", authenticationService.createToken(student2.getAccount()));
        mainSupervisorCookie = new Cookie("access_token", authenticationService.createToken(mainSupervisor.getAccount()));
        headOfMajorCookie = new Cookie("access_token", authenticationService.createToken(headOfMajor.getAccount()));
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
            String officialName,
            ThesisStage stage,
            TopicStatus status,
            String disqualificationReason
    ) {
        ThesisTopic topic = ThesisTopic.builder()
                .student(student)
                .semester(ongoingSemester)
                .lecturer(supervisor)
                .name(officialName)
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
                .submittedAt(LocalDateTime.now().minusHours(3))
                .build();
        return thesisProgressReportRepository.saveAndFlush(progress);
    }

    private ThesisFinalReport saveFinalReport(
            ThesisTopic topic,
            Teacher supervisor,
            String fileUrl,
            FinalReportStatus status,
            Double plagiarismRate,
            String plagiarismFile,
            String feedback,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt
    ) {
        ThesisFinalReport report = ThesisFinalReport.builder()
                .thesisTopic(topic)
                .supervisor(supervisor)
                .deadline(reportDeadline)
                .finalReportFile(fileUrl)
                .status(status)
                .plagiarismRate(plagiarismRate)
                .plagiarismFile(plagiarismFile)
                .supervisorFeedback(feedback)
                .submittedAt(submittedAt)
                .reviewedAt(reviewedAt)
                .build();
        return thesisFinalReportRepository.saveAndFlush(report);
    }

    private ThesisFinalReportHistory saveFinalReportHistory(
            ThesisFinalReport report,
            String fileUrl,
            FinalReportStatus status,
            Double plagiarismRate,
            String plagiarismFile,
            String feedback,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt
    ) {
        ThesisFinalReportHistory history = ThesisFinalReportHistory.builder()
                .finalReport(report)
                .finalHistoryFile(fileUrl)
                .status(status)
                .plagiarismRate(plagiarismRate)
                .plagiarismHistoryFile(plagiarismFile)
                .supervisorFeedback(feedback)
                .submittedAt(submittedAt)
                .reviewedAt(reviewedAt)
                .build();
        return thesisFinalReportHistoryRepository.saveAndFlush(history);
    }

    private MockMultipartFile validPdfFile(String fileName) {
        return new MockMultipartFile(
                "file",
                fileName,
                "application/pdf",
                "%PDF-1.4\nTLU GPMS Test Final Report\n%%EOF".getBytes(StandardCharsets.UTF_8)
        );
    }

    private MockMultipartFile validDocxFile(String fileName) {
        return new MockMultipartFile(
                "file",
                fileName,
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "PK\u0003\u0004TLU GPMS Test Final Report DOCX".getBytes(StandardCharsets.UTF_8)
        );
    }

    // =========================================================================
    // FUNCTION 1: View Final Report Overview, Progress Report, and Submission History (ITC001..ITC007)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "View Final Report Overview, Progress Report, and Submission History",
            description = "Verify that a student whose outline has been approved can view the final report overview, empty submission history, and enabled submission button when the deadline is open",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\").\n"
                    + "2. Open the \"Nộp báo cáo\" screen (\"/student/reports\").",
            expected = "1. The API GET /report/my-report returns HTTP 200 with code = 1000, currentStage = \"STAGE_3_OUTLINE_APPROVED\", topicStatus = \"IN_PROGRESS\", status = null, lecturerName = \"Trần Minh Tuấn\", deadlineStatus = \"OPEN\", progressReport = null, and an empty histories list.\n"
                    + "2. The database confirms student \"9990000801\" is at STAGE_3_OUTLINE_APPROVED with 0 final report records and 0 progress report records.\n"
                    + "3. The UI displays topic name \"Hệ thống phân tích dữ liệu học tập sinh viên\", supervisor \"Trần Minh Tuấn\", deadline badge \"Đang mở\", empty notices \"Bạn chưa nộp báo cáo Final nào trong học kỳ này.\", \"Giảng viên hướng dẫn chưa tải lên phiếu theo dõi tiến độ.\", \"Chưa có lần nộp báo cáo Final nào trong học kỳ này.\", and an enabled \"NỘP BÁO CÁO\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") has topic \"Hệ thống phân tích dữ liệu học tập sinh viên\" at STAGE_3_OUTLINE_APPROVED (IN_PROGRESS) supervised by \"Trần Minh Tuấn\" (\"GV999801\"), with no final report and no progress report submitted yet."
    )
    void ITC001_viewReportOverview_stage3NotSubmitted_returnsOpenAndEmptyHistory() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/report/my-report").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.currentStage").value("STAGE_3_OUTLINE_APPROVED"))
                .andExpect(jsonPath("$.data.topicStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.status").value(nullValue()))
                .andExpect(jsonPath("$.data.lecturerName").value("Trần Minh Tuấn"))
                .andExpect(jsonPath("$.data.deadlineStatus").value("OPEN"))
                .andExpect(jsonPath("$.data.progressReport").value(nullValue()))
                .andExpect(jsonPath("$.data.histories", empty()));

        ThesisTopic persisted = thesisTopicRepository.findById(topic.getId()).orElseThrow();
        assertThat(persisted.getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        assertThat(thesisFinalReportRepository.findByThesisTopicId(topic.getId())).isEmpty();
        assertThat(thesisProgressReportRepository.findByThesisTopicId(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "View Final Report Overview, Progress Report, and Submission History",
            description = "Verify that the final report submission button is disabled when the student has not completed outline approval yet",
            procedure = "1. Log in as a Student (\"Vũ Hoàng Nam\") whose thesis topic is still at STAGE_2_TOPIC_CONFIRMED.\n"
                    + "2. Open the \"Nộp báo cáo\" screen (\"/student/reports\").",
            expected = "1. The API GET /report/my-report returns HTTP 200 with code = 1000, currentStage = \"STAGE_2_TOPIC_CONFIRMED\", topicStatus = \"IN_PROGRESS\", status = null, and an empty histories list.\n"
                    + "2. The database confirms student \"9990000802\"'s thesis topic is at STAGE_2_TOPIC_CONFIRMED with 0 final report records.\n"
                    + "3. The UI displays lock notice \"Đề tài chưa hoàn thành phê duyệt đề cương, chưa thể nộp báo cáo Final.\" and disables the \"NỘP BÁO CÁO\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Vũ Hoàng Nam\" (\"9990000802\") is at STAGE_2_TOPIC_CONFIRMED (outline not approved yet) with main supervisor \"Trần Minh Tuấn\" (\"GV999801\")."
    )
    void ITC002_viewReportOverview_stage2OutlineNotApproved_returnsStage2AndNoReport() throws Exception {
        ThesisTopic topic = saveTopic(student2, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(get("/report/my-report").cookie(student2Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.currentStage").value("STAGE_2_TOPIC_CONFIRMED"))
                .andExpect(jsonPath("$.data.topicStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.status").value(nullValue()))
                .andExpect(jsonPath("$.data.histories", empty()));

        ThesisTopic persisted = thesisTopicRepository.findById(topic.getId()).orElseThrow();
        assertThat(persisted.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        assertThat(thesisFinalReportRepository.findByThesisTopicId(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "View Final Report Overview, Progress Report, and Submission History",
            description = "Verify that a student can view the progress report file and note uploaded by the main supervisor on the final report screen",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") whose main supervisor has uploaded a progress report.\n"
                    + "2. Open the \"Nộp báo cáo\" screen (\"/student/reports\").",
            expected = "1. The API GET /report/my-report returns HTTP 200 with code = 1000, including progressReport with supervisorName = \"Trần Minh Tuấn\", supervisorNote = \"Sinh viên hoàn thành tốt tiến độ các tuần\", and progressFile containing \"64HTTT99_9990000801_TienDo.pdf\".\n"
                    + "2. The database confirms 1 progress report record exists for student \"9990000801\" with supervisor_note = \"Sinh viên hoàn thành tốt tiến độ các tuần\" and progress_file containing \"64HTTT99_9990000801_TienDo.pdf\".\n"
                    + "3. The UI displays the \"Phiếu theo dõi tiến độ\" card with file link containing \"64HTTT99_9990000801_TienDo.pdf\", supervisor \"Trần Minh Tuấn\", and note \"Sinh viên hoàn thành tốt tiến độ các tuần\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED and main supervisor \"Trần Minh Tuấn\" (\"GV999801\") has uploaded progress report \"64HTTT99_9990000801_TienDo.pdf\" with note \"Sinh viên hoàn thành tốt tiến độ các tuần\"."
    )
    void ITC003_viewReportOverview_withProgressReport_returnsProgressReportDetails() throws Exception {
        String note = "Sinh viên hoàn thành tốt tiến độ các tuần";
        String progressUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + PROGRESS_PDF_FILENAME;
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(topic, mainSupervisor, progressUrl, note);

        mockMvc.perform(get("/report/my-report").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.progressReport.supervisorName").value("Trần Minh Tuấn"))
                .andExpect(jsonPath("$.data.progressReport.supervisorNote").value(note))
                .andExpect(jsonPath("$.data.progressReport.progressFile", containsString(PROGRESS_PDF_FILENAME)));

        ThesisProgressReport persisted = thesisProgressReportRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getSupervisorNote()).isEqualTo(note);
        assertThat(persisted.getProgressFile()).contains(PROGRESS_PDF_FILENAME);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "View Final Report Overview, Progress Report, and Submission History",
            description = "Verify that a student whose final report requires changes can view plagiarism rate, plagiarism proof file, supervisor feedback, and keep the resubmit button enabled",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") whose final report was reviewed as REQUEST_CHANGES.\n"
                    + "2. Open the \"Nộp báo cáo\" screen (\"/student/reports\").",
            expected = "1. The API GET /report/my-report returns HTTP 200 with code = 1000, status = \"REQUEST_CHANGES\", plagiarismRate = 18.5, supervisorFeedback = \"Cần bổ sung phần đánh giá thực nghiệm và trích dẫn\", and 1 history record in REQUEST_CHANGES status.\n"
                    + "2. The database confirms student \"9990000801\"'s final report and its history record store REQUEST_CHANGES status, plagiarism_rate = 18.5, and supervisor feedback \"Cần bổ sung phần đánh giá thực nghiệm và trích dẫn\".\n"
                    + "3. The UI displays status badge \"Yêu cầu chỉnh sửa\", plagiarism rate \"18.5%\", proof file link containing \"64HTTT99_9990000801_DaoVan.pdf\", supervisor feedback \"Cần bổ sung phần đánh giá thực nghiệm và trích dẫn\", 1 row in \"Lịch sử nộp báo cáo\", and an enabled \"NỘP LẠI\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") submitted a final report; main supervisor \"GV999801\" uploaded a progress report and reviewed the final report as REQUEST_CHANGES with plagiarismRate = 18.5, proof file \"64HTTT99_9990000801_DaoVan.pdf\", and feedback \"Cần bổ sung phần đánh giá thực nghiệm và trích dẫn\"."
    )
    void ITC004_viewReportOverview_requestChangesWithFeedback_returnsPlagiarismAndFeedback() throws Exception {
        String feedback = "Cần bổ sung phần đánh giá thực nghiệm và trích dẫn";
        String reportUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + VALID_PDF_FILENAME;
        String plagiarismUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + PLAGIARISM_PDF_FILENAME;

        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        saveProgressReport(topic, mainSupervisor,
                "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + PROGRESS_PDF_FILENAME, "Đủ điều kiện");
        ThesisFinalReport report = saveFinalReport(topic, mainSupervisor, reportUrl,
                FinalReportStatus.REQUEST_CHANGES, 18.5, plagiarismUrl, feedback,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));
        saveFinalReportHistory(report, reportUrl, FinalReportStatus.REQUEST_CHANGES, 18.5, plagiarismUrl, feedback,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/report/my-report").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("REQUEST_CHANGES"))
                .andExpect(jsonPath("$.data.plagiarismRate").value(18.5))
                .andExpect(jsonPath("$.data.supervisorFeedback").value(feedback))
                .andExpect(jsonPath("$.data.histories", hasSize(1)))
                .andExpect(jsonPath("$.data.histories[0].status").value("REQUEST_CHANGES"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.REQUEST_CHANGES);
        assertThat(persisted.getPlagiarismRate()).isEqualTo(18.5);
        assertThat(persisted.getSupervisorFeedback()).isEqualTo(feedback);
        List<ThesisFinalReportHistory> histories =
                thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(report.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(FinalReportStatus.REQUEST_CHANGES);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "View Final Report Overview, Progress Report, and Submission History",
            description = "Verify that a student whose final report has been approved sees the approved status, lock notice, and disabled resubmit button",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") whose final report has been approved.\n"
                    + "2. Open the \"Nộp báo cáo\" screen (\"/student/reports\").",
            expected = "1. The API GET /report/my-report returns HTTP 200 with code = 1000, status = \"APPROVED\", currentStage = \"STAGE_4_REPORT_APPROVED\", plagiarismRate = 12.5, and supervisorFeedback = \"Báo cáo đạt yêu cầu, đủ điều kiện ra hội đồng\".\n"
                    + "2. The database confirms student \"9990000801\"'s final report status is APPROVED and thesis topic has advanced to STAGE_4_REPORT_APPROVED.\n"
                    + "3. The UI displays lock notice \"Báo cáo Final đã được phê duyệt đạt, không thể nộp lại.\", status badge \"Đã duyệt đạt\", plagiarism rate \"12.5%\", and disables the \"NỘP LẠI\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") submitted a final report and main supervisor \"GV999801\" approved it with plagiarismRate = 12.5 and feedback \"Báo cáo đạt yêu cầu, đủ điều kiện ra hội đồng\"."
    )
    void ITC005_viewReportOverview_approvedReport_returnsApprovedAndStage4() throws Exception {
        String approveFeedback = "Báo cáo đạt yêu cầu, đủ điều kiện ra hội đồng";
        String reportUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + VALID_PDF_FILENAME;
        String plagiarismUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + PLAGIARISM_PDF_FILENAME;

        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisFinalReport report = saveFinalReport(topic, mainSupervisor, reportUrl,
                FinalReportStatus.APPROVED, 12.5, plagiarismUrl, approveFeedback,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));
        saveFinalReportHistory(report, reportUrl, FinalReportStatus.APPROVED, 12.5, plagiarismUrl, approveFeedback,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/report/my-report").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.currentStage").value("STAGE_4_REPORT_APPROVED"))
                .andExpect(jsonPath("$.data.plagiarismRate").value(12.5))
                .andExpect(jsonPath("$.data.supervisorFeedback").value(approveFeedback));

        ThesisFinalReport persisted = thesisFinalReportRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(persisted.getThesisTopic().getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "View Final Report Overview, Progress Report, and Submission History",
            description = "Verify that a student whose final report was rejected and thesis disqualified sees the disqualification banner and disabled resubmit button",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") whose final report was rejected during the extended grading period.\n"
                    + "2. Open the \"Nộp báo cáo\" screen (\"/student/reports\").",
            expected = "1. The API GET /report/my-report returns HTTP 200 with code = 1000, status = \"REJECTED\", topicStatus = \"DISQUALIFIED\", and disqualificationReason = \"Không hoàn thành phê duyệt báo cáo đúng hạn\".\n"
                    + "2. The database confirms student \"9990000801\"'s final report status is REJECTED and thesis topic status is DISQUALIFIED.\n"
                    + "3. The UI displays disqualification alert \"Đề tài đã bị đình chỉ (DISQUALIFIED)\", reason \"Không hoàn thành phê duyệt báo cáo đúng hạn\", status badge \"Không đạt\", and disables the \"NỘP LẠI\" button.",
            precondition = "1. Student \"Nguyễn Minh Anh\" (\"9990000801\") submitted a final report while the deadline was open, and main supervisor \"GV999801\" rejected it during the EXTENDED grading period."
    )
    void ITC006_viewReportOverview_rejectedAndDisqualified_returnsDisqualified() throws Exception {
        String reason = "Không hoàn thành phê duyệt báo cáo đúng hạn";
        String reportUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + VALID_PDF_FILENAME;
        String plagiarismUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + PLAGIARISM_PDF_FILENAME;

        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.DISQUALIFIED, reason);
        ThesisFinalReport report = saveFinalReport(topic, mainSupervisor, reportUrl,
                FinalReportStatus.REJECTED, 20.0, plagiarismUrl,
                "Nội dung báo cáo chưa đáp ứng yêu cầu tối thiểu",
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));
        saveFinalReportHistory(report, reportUrl, FinalReportStatus.REJECTED, 20.0, plagiarismUrl,
                "Nội dung báo cáo chưa đáp ứng yêu cầu tối thiểu",
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/report/my-report").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.topicStatus").value("DISQUALIFIED"))
                .andExpect(jsonPath("$.data.disqualificationReason").value(reason));

        ThesisFinalReport persisted = thesisFinalReportRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.REJECTED);
        assertThat(persisted.getThesisTopic().getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "View Final Report Overview, Progress Report, and Submission History",
            description = "Verify that the final report submission button is disabled when the report deadline is closed, not started, or in extended grading period",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") and open the \"Nộp báo cáo\" screen while the deadline is CLOSED.\n"
                    + "2. Update the deadline to NOT_STARTED and reload the \"Nộp báo cáo\" screen.\n"
                    + "3. Update the deadline to EXTENDED and reload the \"Nộp báo cáo\" screen.",
            expected = "1. When CLOSED, GET /report/my-report returns HTTP 200 with code = 1000 and deadlineStatus = \"CLOSED\"; the UI displays badge \"Đã hết hạn\" and disables the \"NỘP BÁO CÁO\" button.\n"
                    + "2. When NOT_STARTED, GET /report/my-report returns HTTP 200 with code = 1000 and deadlineStatus = \"NOT_STARTED\"; the UI displays badge \"Chưa mở\" and disables the \"NỘP BÁO CÁO\" button.\n"
                    + "3. When EXTENDED, GET /report/my-report returns HTTP 200 with code = 1000 and deadlineStatus = \"EXTENDED\"; the UI displays \"Đã hết hạn nộp của sinh viên — Đang trong thời gian giảng viên chấm.\" and disables the \"NỘP BÁO CÁO\" button.",
            precondition = "1. Student \"Nguyễn Minh Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED.\n"
                    + "2. The \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline is configured sequentially as CLOSED, NOT_STARTED, and EXTENDED."
    )
    void ITC007_viewReportOverview_closedNotStartedExtendedDeadlines_returnsMatchingStatuses() throws Exception {
        saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        // 1. CLOSED
        reportDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        reportDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        reportDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(get("/report/my-report").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("CLOSED"));

        // 2. NOT_STARTED
        reportDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        reportDeadline.setEndDate(LocalDateTime.now().plusDays(4));
        reportDeadline.setStatus(DeadlineStatus.NOT_STARTED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(get("/report/my-report").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("NOT_STARTED"));

        // 3. EXTENDED
        reportDeadline.setStartDate(LocalDateTime.now().minusDays(3));
        reportDeadline.setEndDate(LocalDateTime.now().plusDays(2));
        reportDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(get("/report/my-report").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("EXTENDED"));
    }

    // =========================================================================
    // FUNCTION 2: Submit and Resubmit Final Report (ITC008..ITC015)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Submit and Resubmit Final Report",
            description = "Verify that a student can successfully submit a valid PDF final report for the first time",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") and open the \"Nộp báo cáo\" screen.\n"
                    + "2. Click \"NỘP BÁO CÁO\", select the valid PDF file \"64HTTT99_9990000801_NguyenMinhAnh.pdf\", and click \"Xác nhận nộp\".",
            expected = "1. The API POST /report/submit returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp báo cáo Final thành công\".\n"
                    + "3. The database creates 1 final report record for student \"9990000801\" in PENDING status with a PDF file URL, creates 1 PENDING final report history record, and stores a notification for main supervisor \"GV999801\".\n"
                    + "4. The UI shows toast \"Nộp báo cáo Final thành công!\", closes the \"Nộp báo cáo Final\" modal, changes the action button label to \"NỘP LẠI\", and displays 1 row in \"Lịch sử nộp báo cáo\" with file name containing \"64HTTT99_9990000801_NguyenMinhAnh.pdf\" and status \"Đã nộp, chờ nhận xét\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED with main supervisor \"Trần Minh Tuấn\" (\"GV999801\") and has not submitted any final report yet."
    )
    void ITC008_submitFinalReport_firstTimeValidPdf_savesReportHistoryAndNotifiesSupervisor() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(multipart("/report/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp báo cáo Final thành công"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(persisted.getFinalReportFile()).contains(VALID_PDF_FILENAME);

        List<ThesisFinalReportHistory> histories =
                thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(persisted.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(histories.get(0).getFinalHistoryFile()).contains(VALID_PDF_FILENAME);

        List<Notification> notifs = notificationRepository.findNotifications(mainSupervisor.getAccount().getId(), null);
        assertThat(notifs).anyMatch(n -> n.getContent().contains("Nguyễn Minh Anh")
                && n.getContent().contains("đã nộp báo cáo hoàn thiện (Final Report)"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Submit and Resubmit Final Report",
            description = "Verify that resubmitting a valid DOCX final report while the current submission is still PENDING updates the existing pending history record in place",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") who already has a PENDING PDF final report submission, and open the \"Nộp báo cáo\" screen.\n"
                    + "2. Click \"NỘP LẠI\", select the valid DOCX file \"64HTTT99_9990000801_NguyenMinhAnh.docx\", and click \"Xác nhận nộp\".",
            expected = "1. The API POST /report/submit returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp báo cáo Final thành công\".\n"
                    + "3. The database keeps student \"9990000801\"'s final report in PENDING status with the updated DOCX file URL and retains exactly 1 PENDING history record updated in place without creating a duplicate row.\n"
                    + "4. The UI shows toast \"Nộp báo cáo Final thành công!\" and updates the single row in \"Lịch sử nộp báo cáo\" to display \"64HTTT99_9990000801_NguyenMinhAnh.docx\" with status \"Đã nộp, chờ nhận xét\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") has 1 PENDING final report submission (\"64HTTT99_9990000801_NguyenMinhAnh.pdf\")."
    )
    void ITC009_submitFinalReport_resubmitWhilePending_updatesExistingPendingHistoryInPlace() throws Exception {
        String oldUrl = "https://res.cloudinary.com/test/raw/upload/v1/old_" + VALID_PDF_FILENAME;
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisFinalReport report = saveFinalReport(topic, mainSupervisor, oldUrl,
                FinalReportStatus.PENDING, null, null, null, LocalDateTime.now().minusHours(1), null);
        saveFinalReportHistory(report, oldUrl, FinalReportStatus.PENDING, null, null, null,
                LocalDateTime.now().minusHours(1), null);

        mockMvc.perform(multipart("/report/submit")
                        .file(validDocxFile(VALID_DOCX_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp báo cáo Final thành công"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(persisted.getFinalReportFile()).contains(VALID_DOCX_FILENAME);

        List<ThesisFinalReportHistory> histories =
                thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(persisted.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(histories.get(0).getFinalHistoryFile()).contains(VALID_DOCX_FILENAME);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Submit and Resubmit Final Report",
            description = "Verify that a student can resubmit a revised PDF final report after REQUEST_CHANGES, creating a second history record and resetting current review fields",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") whose final report is in REQUEST_CHANGES status with plagiarism rate and supervisor feedback, and open the \"Nộp báo cáo\" screen.\n"
                    + "2. Click \"NỘP LẠI\", select the revised file \"64HTTT99_9990000801_NguyenMinhAnh.pdf\", and click \"Xác nhận nộp\".",
            expected = "1. The API POST /report/submit returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Nộp báo cáo Final thành công\".\n"
                    + "3. The database transitions the main final report back to PENDING with plagiarism_rate = NULL, plagiarism_file = NULL, supervisor_feedback = NULL, and reviewed_at = NULL, while final report history stores 2 records (the newest PENDING and the previous REQUEST_CHANGES preserving plagiarism_rate = 18.5 and supervisor feedback).\n"
                    + "4. The UI shows toast \"Nộp báo cáo Final thành công!\", displays \"Chưa chấm\" on the current report card, and displays 2 rows in \"Lịch sử nộp báo cáo\" with the newest row in status \"Đã nộp, chờ nhận xét\" and the older row in status \"Yêu cầu chỉnh sửa\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") has 1 final report reviewed as REQUEST_CHANGES by main supervisor \"GV999801\" with plagiarismRate = 18.5 and feedback \"Cần chỉnh sửa lại chương 3 và biểu đồ kết quả\"."
    )
    void ITC010_submitFinalReport_resubmitAfterRequestChanges_createsSecondHistoryAndResetsReview() throws Exception {
        String oldFeedback = "Cần chỉnh sửa lại chương 3 và biểu đồ kết quả";
        String oldUrl = "https://res.cloudinary.com/test/raw/upload/v1/old_" + VALID_PDF_FILENAME;
        String plagiarismUrl = "https://res.cloudinary.com/test/raw/upload/v1/old_" + PLAGIARISM_PDF_FILENAME;

        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisFinalReport report = saveFinalReport(topic, mainSupervisor, oldUrl,
                FinalReportStatus.REQUEST_CHANGES, 18.5, plagiarismUrl, oldFeedback,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));
        saveFinalReportHistory(report, oldUrl, FinalReportStatus.REQUEST_CHANGES, 18.5, plagiarismUrl, oldFeedback,
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusHours(1));

        mockMvc.perform(multipart("/report/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp báo cáo Final thành công"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(persisted.getPlagiarismRate()).isNull();
        assertThat(persisted.getPlagiarismFile()).isNull();
        assertThat(persisted.getSupervisorFeedback()).isNull();
        assertThat(persisted.getReviewedAt()).isNull();

        List<ThesisFinalReportHistory> histories =
                thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(persisted.getId());
        assertThat(histories).hasSize(2);
        assertThat(histories.get(0).getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(histories.get(1).getStatus()).isEqualTo(FinalReportStatus.REQUEST_CHANGES);
        assertThat(histories.get(1).getPlagiarismRate()).isEqualTo(18.5);
        assertThat(histories.get(1).getSupervisorFeedback()).isEqualTo(oldFeedback);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC011",
            function = "Submit and Resubmit Final Report",
            description = "Verify that selecting an unsupported file format (.txt) is blocked by validation and does not create a final report submission",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") and open the \"Nộp báo cáo\" screen.\n"
                    + "2. Click \"NỘP BÁO CÁO\", select the invalid file \"64HTTT99_9990000801_NguyenMinhAnh.txt\", and click \"Xác nhận nộp\".",
            expected = "1. No request is sent to POST /report/submit.\n"
                    + "2. The modal displays validation error \"File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf.\".\n"
                    + "3. The database contains 0 final report records for student \"9990000801\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED with no final report submissions."
    )
    void ITC011_submitFinalReport_invalidExtensionTxt_rejectedWith400() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        MockMultipartFile txtFile = new MockMultipartFile(
                "file", INVALID_EXT_FILENAME, "text/plain", "Plain text content".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/report/submit")
                        .file(txtFile)
                        .cookie(student1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf"));

        assertThat(thesisFinalReportRepository.findByThesisTopicId(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC012",
            function = "Submit and Resubmit Final Report",
            description = "Verify that selecting a PDF file whose name violates the Tenlop_MaSV_HoVaTen convention is blocked by validation",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") and open the \"Nộp báo cáo\" screen.\n"
                    + "2. Click \"NỘP BÁO CÁO\", select the improperly named file \"BaoCaoFinal.pdf\", and click \"Xác nhận nộp\".",
            expected = "1. No request is sent to POST /report/submit.\n"
                    + "2. The modal displays validation error \"Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)\".\n"
                    + "3. The database contains 0 final report records for student \"9990000801\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED with no final report submissions."
    )
    void ITC012_submitFinalReport_invalidFileNameConvention_rejectedWith400() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        mockMvc.perform(multipart("/report/submit")
                        .file(validPdfFile(INVALID_NAME_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)"));

        assertThat(thesisFinalReportRepository.findByThesisTopicId(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC013",
            function = "Submit and Resubmit Final Report",
            description = "Verify that selecting an empty (0-byte) file or a file of 10 MB or larger is blocked by validation",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") and open the \"Nộp báo cáo\" screen.\n"
                    + "2. Click \"NỘP BÁO CÁO\", select a 0-byte file \"64HTTT99_9990000801_NguyenMinhAnh.pdf\", and click \"Xác nhận nộp\".\n"
                    + "3. Select a 10 MB file \"64HTTT99_9990000801_NguyenMinhAnh.pdf\" and click \"Xác nhận nộp\".",
            expected = "1. No request is sent to POST /report/submit in either attempt.\n"
                    + "2. The modal displays \"File tải lên không được để trống.\" for the 0-byte file and \"File tải lên phải nhỏ hơn 10MB.\" for the 10 MB file.\n"
                    + "3. The database contains 0 final report records for student \"9990000801\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Nộp báo cáo và phiếu theo dõi tiến độ\" deadline.\n"
                    + "2. Student \"Nguyễn Minh Anh\" (\"9990000801\") is at STAGE_3_OUTLINE_APPROVED with no final report submissions."
    )
    void ITC013_submitFinalReport_emptyOrOversizedFile_rejectedWith400() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        MockMultipartFile emptyFile = new MockMultipartFile("file", VALID_PDF_FILENAME, "application/pdf", new byte[0]);
        mockMvc.perform(multipart("/report/submit")
                        .file(emptyFile)
                        .cookie(student1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File tải lên không được để trống"));

        MockMultipartFile tenMbFile = new MockMultipartFile(
                "file", VALID_PDF_FILENAME, "application/pdf", new byte[10 * 1024 * 1024]);
        mockMvc.perform(multipart("/report/submit")
                        .file(tenMbFile)
                        .cookie(student1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("File tải lên phải nhỏ hơn 10MB"));

        assertThat(thesisFinalReportRepository.findByThesisTopicId(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC014",
            function = "Submit and Resubmit Final Report",
            description = "Verify that submitting a final report file is blocked when the submission deadline closes concurrently before clicking submit",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\"), open the \"Nộp báo cáo\" screen while the deadline is open, click \"NỘP BÁO CÁO\", and select \"64HTTT99_9990000801_NguyenMinhAnh.pdf\".\n"
                    + "2. The \"NOP_BAO_CAO_VA_PHIEU_THEO_DOI\" deadline transitions to COMPLETED before clicking submit.\n"
                    + "3. Click \"Xác nhận nộp\".",
            expected = "1. The API POST /report/submit returns HTTP 403 with code = 3095.\n"
                    + "2. The response message is \"Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc\".\n"
                    + "3. The database contains 0 final report records for student \"9990000801\".\n"
                    + "4. The modal remains open and displays server error alert \"Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc\".",
            precondition = "1. Student \"Nguyễn Minh Anh\" (\"9990000801\") opens the final report modal while the deadline is OPEN, and the deadline transitions to COMPLETED before submission."
    )
    void ITC014_submitFinalReport_whenDeadlineClosed_returns403() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        reportDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        reportDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        reportDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(reportDeadline);

        mockMvc.perform(multipart("/report/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3095))
                .andExpect(jsonPath("$.message").value("Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc"));

        assertThat(thesisFinalReportRepository.findByThesisTopicId(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC015",
            function = "Submit and Resubmit Final Report",
            description = "Verify that resubmitting a final report file is blocked when the report is approved concurrently before clicking submit",
            procedure = "1. Log in as a Student (\"Nguyễn Minh Anh\") with a PENDING final report, open the \"Nộp báo cáo\" screen, click \"NỘP LẠI\", and select \"64HTTT99_9990000801_NguyenMinhAnh.docx\".\n"
                    + "2. Concurrently, main supervisor \"GV999801\" approves the pending final report.\n"
                    + "3. Click \"Xác nhận nộp\".",
            expected = "1. The API POST /report/submit returns HTTP 409 with code = 3091.\n"
                    + "2. The response message is \"Báo cáo đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại\".\n"
                    + "3. The database preserves the APPROVED final report status and retains only the 1 APPROVED history record.\n"
                    + "4. The modal remains open and displays server error alert \"Báo cáo đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại\".",
            precondition = "1. Student \"Nguyễn Minh Anh\" (\"9990000801\") has 1 PENDING final report submission and a progress report, and opens the resubmit modal before main supervisor \"GV999801\" approves the report."
    )
    void ITC015_submitFinalReport_whenAlreadyApproved_returns409() throws Exception {
        String existingUrl = "https://res.cloudinary.com/test/raw/upload/v1/approved_" + VALID_PDF_FILENAME;
        String plagiarismUrl = "https://res.cloudinary.com/test/raw/upload/v1/approved_" + PLAGIARISM_PDF_FILENAME;

        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisFinalReport report = saveFinalReport(topic, mainSupervisor, existingUrl,
                FinalReportStatus.APPROVED, 12.5, plagiarismUrl, "Đã duyệt đạt trong phiên đồng thời",
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusMinutes(5));
        saveFinalReportHistory(report, existingUrl, FinalReportStatus.APPROVED, 12.5, plagiarismUrl,
                "Đã duyệt đạt trong phiên đồng thời",
                LocalDateTime.now().minusHours(2), LocalDateTime.now().minusMinutes(5));

        mockMvc.perform(multipart("/report/submit")
                        .file(validDocxFile(VALID_DOCX_FILENAME))
                        .cookie(student1Cookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3091))
                .andExpect(jsonPath("$.message").value(
                        "Báo cáo đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại"));

        ThesisFinalReport persisted = thesisFinalReportRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(thesisFinalReportHistoryRepository
                .findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(report.getId())).hasSize(1);
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-037 .. TC-SEC-041)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-037",
            scenario = "An unauthenticated user opens the Student final report screen directly and calls student report APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/student/reports\" directly on the Student portal and call GET /report/my-report, GET /report/my-progress-report, and POST /report/submit",
            then = "GET /my-info, GET /report/my-report, GET /report/my-progress-report, and POST /report/submit return HTTP 401 with code = 2000; the UI automatically redirects to \"/login\" and displays no final report data"
    )
    void TC_SEC_037_unauthenticatedAccess_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/report/my-report"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/report/my-progress-report"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart("/report/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-038",
            scenario = "A supervisor accesses the Student final report screen and calls POST /report/submit",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Supervisor account (without STUDENT role or SUBMIT_REPORT authority)",
            when = "Open \"/student/reports\" directly on the Student portal and call POST /report/submit with a valid PDF file",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; POST /report/submit returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\""
    )
    void TC_SEC_038_supervisorCallsSubmitReport_returns403() throws Exception {
        mockMvc.perform(multipart("/report/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-039",
            scenario = "A Head of Major accesses the Student final report screen and calls POST /report/submit",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Head of Major account (without STUDENT role or SUBMIT_REPORT authority)",
            when = "Open \"/student/reports\" directly on the Student portal and call POST /report/submit with a valid PDF file",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; POST /report/submit returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\""
    )
    void TC_SEC_039_headOfMajorCallsSubmitReport_returns403() throws Exception {
        mockMvc.perform(multipart("/report/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(headOfMajorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-040",
            scenario = "A student session with a logged-out token accesses the final report screen and calls student report APIs",
            roleSession = "Student (STUDENT), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The student has logged out via POST /log-out so the token is invalidated, while the browser still sends the old access_token cookie",
            when = "Open \"/student/reports\" and call GET /report/my-report and POST /report/submit with the logged-out token",
            then = "GET /my-info, GET /report/my-report, and POST /report/submit return HTTP 401 with code = 2000; the UI redirects to \"/login\", displays no report data, and 0 final report records are created in the database"
    )
    void TC_SEC_040_loggedOutStudentToken_returns401AndWritesNoReport() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);

        String rawToken = authenticationService.createToken(student1.getAccount());
        Cookie loggedOutCookie = new Cookie("access_token", rawToken);

        mockMvc.perform(post("/log-out").cookie(loggedOutCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/my-info").cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/report/my-report").cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart("/report/submit")
                        .file(validPdfFile(VALID_PDF_FILENAME))
                        .cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        assertThat(thesisFinalReportRepository.findByThesisTopicId(topic.getId())).isEmpty();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-041",
            scenario = "A student attempts to view another student's final report detail by publicId (IDOR check)",
            roleSession = "Student (STUDENT), logged in as non-owner",
            technique = Technique.EP,
            given = "Student \"Nguyễn Minh Anh\" (\"9990000801\") has a final report record with a valid publicId; another student \"Vũ Hoàng Nam\" (\"9990000802\") is logged in",
            when = "Student \"Vũ Hoàng Nam\" opens \"/student/reports\" and calls GET /report/{publicId} using student \"9990000801\"'s final report publicId",
            then = "Student \"Vũ Hoàng Nam\"'s own screen does not display student \"9990000801\"'s report data, and GET /report/{publicId} returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập thông tin báo cáo này\""
    )
    void TC_SEC_041_anotherStudentAccessesFinalReportDetail_returns403() throws Exception {
        String reportUrl = "https://res.cloudinary.com/test/raw/upload/v1/uuid_" + VALID_PDF_FILENAME;
        ThesisTopic ownerTopic = saveTopic(student1, mainSupervisor, OFFICIAL_TITLE_DEFAULT,
                ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, null);
        ThesisFinalReport ownerReport = saveFinalReport(ownerTopic, mainSupervisor, reportUrl,
                FinalReportStatus.PENDING, null, null, null, LocalDateTime.now().minusMinutes(10), null);
        saveFinalReportHistory(ownerReport, reportUrl, FinalReportStatus.PENDING, null, null, null,
                LocalDateTime.now().minusMinutes(10), null);

        mockMvc.perform(get("/report/{publicId}", ownerReport.getPublicId())
                        .cookie(student2Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập thông tin báo cáo này"));
    }
}
