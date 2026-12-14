package com.example.tlu_gpms_system.features.outline.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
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
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineHistoryRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Supervisor Feedback on Student Thesis Outline",
        sheet = "GopYDeCuong",
        requirement = "Verify viewing and filtering supervised students' outlines, inspecting submission history and outline preview metadata, submitting and updating supervisor feedback, enforcing deadline/business constraints, notifications, and access control for the Supervisor role",
        description = "Integration tests covering supervisor outline list, status filtering, co-supervisor read-only mode, deadline states (OPEN/EXTENDED/CLOSED/NOT_STARTED), outline detail & multi-version submission history, initial and updated advisor feedback, whitespace/unsubmitted/disqualified/deadline error guards, notifications, and RBAC/session/IDOR security checks",
        precondition = "An ongoing semester exists with configured outline submission/review deadline; supervisors, commenting lecturers, and students are assigned in the semester"
)
class GopYDeCuongIntegrationTest {

    private static final String SAMPLE_PDF_URL_1 =
            "https://res.cloudinary.com/demo/raw/upload/64HTTT99_9990000601_TranMinhQuang.pdf";
    private static final String SAMPLE_PDF_URL_2 =
            "https://res.cloudinary.com/demo/raw/upload/64HTTT99_9990000602_LeThiMai.pdf";
    private static final String SAMPLE_PDF_URL_3 =
            "https://res.cloudinary.com/demo/raw/upload/64HTTT99_9990000603_PhamQuocBao.pdf";
    private static final String SAMPLE_PDF_URL_4 =
            "https://res.cloudinary.com/demo/raw/upload/64HTTT99_9990000604_VuNgocAnh.pdf";

    @Autowired
    private MockMvc mockMvc;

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
    private AdvisorRegistrationRepository advisorRegistrationRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private Semester ongoingSemester;
    private SemesterDeadline outlineDeadline;
    private Major major;

    private Teacher mainSupervisor;
    private Teacher coSupervisor;
    private Teacher otherSupervisor;
    private Teacher plainLecturer;
    private Teacher reviewer;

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
                    .name("Học kỳ Kiểm thử ITC Góp Ý Đề Cương 2026-2027")
                    .academicYear("2026-2027")
                    .term("Học kỳ 2")
                    .startDate(LocalDate.now().minusMonths(1))
                    .endDate(LocalDate.now().plusMonths(3))
                    .status(SemesterStatus.ONGOING)
                    .isAdvisorAssignmentLocked(false)
                    .build();
            ongoingSemester = semesterRepository.save(ongoingSemester);
        }

        DeadlineTemplate outlineTemplate = deadlineTemplateRepository
                .findByCode(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG)
                .orElseGet(() -> deadlineTemplateRepository.save(
                        DeadlineTemplate.builder()
                                .code(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG)
                                .name("Hạn sinh viên chỉnh sửa & nộp lại đề cương")
                                .stage(DeadlineStage.GIAO_NHAN)
                                .orderIndex(3)
                                .build()
                ));

        List<SemesterDeadline> existingDeadlines = semesterDeadlineRepository
                .findBySemesterIdAndTemplateCode(ongoingSemester.getId(), DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG);
        if (!existingDeadlines.isEmpty()) {
            outlineDeadline = existingDeadlines.get(0);
        } else {
            outlineDeadline = SemesterDeadline.builder()
                    .semester(ongoingSemester)
                    .template(outlineTemplate)
                    .build();
        }
        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(3));
        outlineDeadline.setStatus(DeadlineStatus.IN_PROGRESS);
        outlineDeadline = semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        major = majorRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No major exists in the system"));

        AcademicTitle tsTitle = academicTitleRepository.findByAbbreviation("TS.").orElse(null);
        AcademicTitle thsTitle = academicTitleRepository.findByAbbreviation("ThS.").orElse(null);

        Role studentRole = roleRepository.findById("STUDENT").orElseThrow();
        Role supervisorRole = roleRepository.findById("SUPERVISOR").orElseThrow();
        Role lecturerRole = roleRepository.findById("LECTURER").orElseThrow();
        Role commentingRole = roleRepository.findById("COMMENTING_LECTURER").orElseThrow();

        mainSupervisor = upsertTestTeacher(
                "GV999601", "itc.mock.gopy.gv.999601@tlu.edu.vn", "Nguyễn Văn", "Hùng",
                "0989961601", tsTitle, major, Set.of(supervisorRole));
        upsertSemesterAdvisor(ongoingSemester, mainSupervisor, 20);

        coSupervisor = upsertTestTeacher(
                "GV999602", "itc.mock.gopy.gv.999602@tlu.edu.vn", "Đỗ Thị", "Lan",
                "0989961602", thsTitle, major, Set.of(supervisorRole));
        upsertSemesterAdvisor(ongoingSemester, coSupervisor, 20);

        otherSupervisor = upsertTestTeacher(
                "GV999603", "itc.mock.gopy.gv.999603@tlu.edu.vn", "Lê Hoàng", "Long",
                "0989961603", thsTitle, major, Set.of(supervisorRole));
        upsertSemesterAdvisor(ongoingSemester, otherSupervisor, 10);

        plainLecturer = upsertTestTeacher(
                "GV999604", "itc.mock.gopy.gv.999604@tlu.edu.vn", "Vũ Minh", "Tuấn",
                "0989961604", thsTitle, major, Set.of(lecturerRole));

        reviewer = upsertTestTeacher(
                "GV999605", "itc.mock.gopy.gv.999605@tlu.edu.vn", "Hoàng Thị", "Thu",
                "0989961605", thsTitle, major, Set.of(supervisorRole, commentingRole));
        upsertSemesterAdvisor(ongoingSemester, reviewer, 20);

        student1 = upsertTestStudent(
                "9990000601", "itc.mock.gopy.sv.9990000601@gmail.com", "Trần Minh", "Quang",
                "0989961101", major, studentRole);
        student2 = upsertTestStudent(
                "9990000602", "itc.mock.gopy.sv.9990000602@gmail.com", "Lê Thị", "Mai",
                "0989961102", major, studentRole);
        student3 = upsertTestStudent(
                "9990000603", "itc.mock.gopy.sv.9990000603@gmail.com", "Phạm Quốc", "Bảo",
                "0989961103", major, studentRole);
        student4 = upsertTestStudent(
                "9990000604", "itc.mock.gopy.sv.9990000604@gmail.com", "Vũ Ngọc", "Ánh",
                "0989961104", major, studentRole);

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
            Set<Role> roles
    ) {
        return teacherRepository.findByTeacherCode(teacherCode)
                .map(existing -> {
                    // Xóa các đề cương gắn với giảng viên test trong kỳ (rollback cuối test)
                    List<ThesisOutline> existingOutlines = thesisOutlineRepository
                            .findForSupervisorView(existing.getId(), ongoingSemester.getPublicId(), null);
                    for (ThesisOutline o : existingOutlines) {
                        List<ThesisOutlineHistory> hList =
                                thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(o.getId());
                        thesisOutlineHistoryRepository.deleteAll(hList);
                    }
                    thesisOutlineHistoryRepository.flush();
                    thesisOutlineRepository.deleteAll(existingOutlines);
                    thesisOutlineRepository.flush();

                    Account acc = existing.getAccount();
                    acc.setFirstName(firstName);
                    acc.setLastName(lastName);
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(roles));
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
                                    .roles(new HashSet<>(roles))
                                    .build()));
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(roles));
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
                        thesisOutlineRepository.findByThesisTopicId(topic.getId())
                                .ifPresent(outline -> {
                                    List<ThesisOutlineHistory> hList = thesisOutlineHistoryRepository
                                            .findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId());
                                    thesisOutlineHistoryRepository.deleteAll(hList);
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
            advisorRegistrationRepository.findHistoryForStudentAndSemester(existingStudent.getId(), ongoingSemester.getId())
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
            Teacher lecturer,
            Teacher coLecturer,
            String officialName,
            ThesisStage stage,
            TopicStatus status
    ) {
        return thesisTopicRepository.saveAndFlush(ThesisTopic.builder()
                .student(student)
                .lecturer(lecturer)
                .coLecturer(coLecturer)
                .semester(ongoingSemester)
                .name(officialName)
                .currentStage(stage)
                .status(status)
                .build());
    }

    private ThesisOutline saveOutline(
            ThesisTopic topic,
            String fileUrl,
            OutlineStatus status,
            String reviewFeedback,
            String advisorFeedback,
            LocalDateTime submittedAt
    ) {
        return thesisOutlineRepository.saveAndFlush(ThesisOutline.builder()
                .thesisTopic(topic)
                .reviewer(reviewer)
                .deadline(outlineDeadline)
                .title(topic.getName())
                .outlineFile(fileUrl)
                .status(status)
                .reviewFeedback(reviewFeedback)
                .advisorFeedback(advisorFeedback)
                .submittedAt(submittedAt)
                .reviewedAt(reviewFeedback != null ? submittedAt.plusMinutes(30) : null)
                .build());
    }

    private ThesisOutlineHistory saveOutlineHistory(
            ThesisOutline outline,
            String fileUrl,
            String submissionNote,
            OutlineStatus status,
            String reviewFeedback,
            String advisorFeedback,
            LocalDateTime submittedAt
    ) {
        return thesisOutlineHistoryRepository.saveAndFlush(ThesisOutlineHistory.builder()
                .thesisOutline(outline)
                .outlineHistoryFile(fileUrl)
                .submissionNote(submissionNote)
                .status(status)
                .reviewer(reviewFeedback != null ? reviewer : null)
                .reviewFeedback(reviewFeedback)
                .advisorFeedback(advisorFeedback)
                .submittedAt(submittedAt)
                .reviewedAt(reviewFeedback != null ? submittedAt.plusMinutes(30) : null)
                .build());
    }

    // =========================================================================
    // FUNCTION 1: View and Filter Supervised Outlines (ITC052..ITC056)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC052",
            function = "View and Filter Supervised Outlines",
            description = "Verify that a main supervisor can view supervised students' outlines across all statuses with accurate tab counters and enabled feedback actions when the deadline is open",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Văn Hùng\").\n"
                    + "2. Open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and an OPEN \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline.\n"
                    + "2. The API GET /outline/supervisor-list returns HTTP 200 with code = 1000 and 4 outlines (1 PENDING, 1 REQUEST_CHANGES, 1 APPROVED, 1 REJECTED), all with canWriteAdvisorFeedback = true.\n"
                    + "3. The database contains 4 thesis outline records for supervisor \"GV999601\" in the current semester (1 PENDING, 1 REQUEST_CHANGES, 1 APPROVED, 1 REJECTED).\n"
                    + "4. The \"Sinh viên đang hướng dẫn\" tab badge shows 4, the open deadline banner displays \"(Đang mở)\", the \"Chờ duyệt\" tab is active displaying student \"Trần Minh Quang\" (\"9990000601\") with an enabled \"Góp ý\" button, and tab counters show \"Chờ duyệt\" = 1, \"Đã duyệt\" = 1, \"Yêu cầu sửa\" = 1, \"Không đạt\" = 1, and \"Tất cả\" = 4.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Main supervisor \"Nguyễn Văn Hùng\" (\"GV999601\") supervises 4 students with assigned commenting lecturer \"Hoàng Thị Thu\" (\"GV999605\"): \"9990000601\" (PENDING), \"9990000602\" (REQUEST_CHANGES with reviewer and supervisor feedback), \"9990000603\" (APPROVED), and \"9990000604\" (REJECTED)."
    )
    void ITC052_viewSupervisedOutlinesAndDeadline_whenDeadlineOpen() throws Exception {
        LocalDateTime now = LocalDateTime.now().minusHours(2);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số ứng dụng AI", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic t3 = saveTopic(student3, mainSupervisor, null, "Ứng dụng theo dõi tiến độ học tập trực tuyến", ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic t4 = saveTopic(student4, mainSupervisor, null, "Hệ thống gợi ý việc làm sinh viên CNTT", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.DISQUALIFIED);

        saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, now.plusMinutes(30));
        saveOutline(t2, SAMPLE_PDF_URL_2, OutlineStatus.REQUEST_CHANGES, "Cần bổ sung sơ đồ kiến trúc tổng thể", "Em cần làm rõ phạm vi hệ thống", now.plusMinutes(20));
        saveOutline(t3, SAMPLE_PDF_URL_3, OutlineStatus.APPROVED, "Đề cương đạt yêu cầu", null, now.plusMinutes(10));
        saveOutline(t4, SAMPLE_PDF_URL_4, OutlineStatus.REJECTED, "Nội dung chưa đáp ứng yêu cầu", null, now);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("IN_PROGRESS")));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(4)))
                .andExpect(jsonPath("$.data[*].canWriteAdvisorFeedback", everyItem(is(true))))
                .andExpect(jsonPath("$.data[?(@.status=='PENDING')]", hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.status=='REQUEST_CHANGES')]", hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.status=='APPROVED')]", hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.status=='REJECTED')]", hasSize(1)));

        List<ThesisOutline> dbList = thesisOutlineRepository
                .findForSupervisorView(mainSupervisor.getId(), ongoingSemester.getPublicId(), null);
        assertThat(dbList).hasSize(4);
        assertThat(dbList.stream().filter(o -> o.getStatus() == OutlineStatus.PENDING).count()).isEqualTo(1);
        assertThat(dbList.stream().filter(o -> o.getStatus() == OutlineStatus.REQUEST_CHANGES).count()).isEqualTo(1);
        assertThat(dbList.stream().filter(o -> o.getStatus() == OutlineStatus.APPROVED).count()).isEqualTo(1);
        assertThat(dbList.stream().filter(o -> o.getStatus() == OutlineStatus.REJECTED).count()).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC053",
            function = "View and Filter Supervised Outlines",
            description = "Verify that a supervisor can switch status tabs, search by student code, and see the empty state for a non-matching keyword",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").\n"
                    + "2. Click the \"Yêu cầu sửa\" tab, then click the \"Đã duyệt\" tab, then click the \"Không đạt\" tab, and then click the \"Tất cả\" tab.\n"
                    + "3. Enter \"9990000602\" into the \"Tìm theo mã sinh viên, tên hoặc đề tài...\" search box.\n"
                    + "4. Replace the search keyword with \"KHONGTONTAI9999\".",
            expected = "1. The API GET /outline/supervisor-list returns HTTP 200 with code = 1000 and 4 supervised outlines for the current semester.\n"
                    + "2. The \"Yêu cầu sửa\" tab displays student \"Lê Thị Mai\" (\"9990000602\") with reviewer feedback, supervisor feedback, and button \"Sửa góp ý\"; the \"Đã duyệt\" tab displays \"Phạm Quốc Bảo\" (\"9990000603\"); the \"Không đạt\" tab displays \"Vũ Ngọc Ánh\" (\"9990000604\").\n"
                    + "3. Searching \"9990000602\" under \"Tất cả\" displays only student \"Lê Thị Mai\" (\"9990000602\").\n"
                    + "4. Searching \"KHONGTONTAI9999\" displays empty state message \"Không tìm thấy đề cương nào trong mục này.\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Main supervisor \"GV999601\" has 4 supervised outlines across PENDING (\"9990000601\"), REQUEST_CHANGES (\"9990000602\"), APPROVED (\"9990000603\"), and REJECTED (\"9990000604\")."
    )
    void ITC053_filterSupervisedOutlinesByStatus() throws Exception {
        LocalDateTime now = LocalDateTime.now().minusHours(2);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số ứng dụng AI", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic t3 = saveTopic(student3, mainSupervisor, null, "Ứng dụng theo dõi tiến độ học tập trực tuyến", ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic t4 = saveTopic(student4, mainSupervisor, null, "Hệ thống gợi ý việc làm sinh viên CNTT", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.DISQUALIFIED);

        saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, now.plusMinutes(30));
        saveOutline(t2, SAMPLE_PDF_URL_2, OutlineStatus.REQUEST_CHANGES, "Cần bổ sung sơ đồ kiến trúc tổng thể", "Em cần làm rõ phạm vi hệ thống", now.plusMinutes(20));
        saveOutline(t3, SAMPLE_PDF_URL_3, OutlineStatus.APPROVED, "Đề cương đạt yêu cầu", null, now.plusMinutes(10));
        saveOutline(t4, SAMPLE_PDF_URL_4, OutlineStatus.REJECTED, "Nội dung chưa đáp ứng yêu cầu", null, now);

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .param("status", "REQUEST_CHANGES")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000602"))
                .andExpect(jsonPath("$.data[0].reviewFeedback").value("Cần bổ sung sơ đồ kiến trúc tổng thể"))
                .andExpect(jsonPath("$.data[0].advisorFeedback").value("Em cần làm rõ phạm vi hệ thống"));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .param("status", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000603"));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .param("status", "REJECTED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000604"));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(4)));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC054",
            function = "View and Filter Supervised Outlines",
            description = "Verify that a co-supervisor can view supervised students' outlines in read-only mode without the feedback button",
            procedure = "1. Log in as a Co-Supervisor (\"Đỗ Thị Lan\").\n"
                    + "2. Open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").",
            expected = "1. The API GET /outline/supervisor-list returns HTTP 200 with code = 1000 and includes student \"Trần Minh Quang\" (\"9990000601\") with canWriteAdvisorFeedback = false.\n"
                    + "2. The database confirms supervisor \"GV999602\" is assigned as the co-supervisor of student \"9990000601\"'s thesis topic.\n"
                    + "3. The row of student \"Trần Minh Quang\" displays badge \"Đồng GVHD (Chỉ xem)\" and an enabled \"Lịch sử\" button, with no \"Góp ý\" or \"Sửa góp ý\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000601\") has main supervisor \"GV999601\", co-supervisor \"GV999602\", and 1 PENDING submitted outline."
    )
    void ITC054_coSupervisorViewsListWithCanWriteAdvisorFeedbackFalse() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, coSupervisor, "Hệ thống giám sát năng lượng thông minh", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(coSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000601"))
                .andExpect(jsonPath("$.data[0].canWriteAdvisorFeedback").value(false));

        ThesisTopic reloaded = thesisTopicRepository.findByPublicId(t1.getPublicId()).orElseThrow();
        assertThat(reloaded.getCoLecturer()).isNotNull();
        assertThat(reloaded.getCoLecturer().getTeacherCode()).isEqualTo("GV999602");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC055",
            function = "View and Filter Supervised Outlines",
            description = "Verify that supervisor feedback is locked and a closed-deadline badge is displayed when the outline review deadline has closed",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Văn Hùng\").\n"
                    + "2. Open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\") after the outline review deadline has closed.",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline in COMPLETED status.\n"
                    + "2. The API GET /outline/supervisor-list returns HTTP 200 with code = 1000 and includes student \"Trần Minh Quang\"'s PENDING outline.\n"
                    + "3. The deadline banner displays \"Đã hết hạn\", and student \"Trần Minh Quang\"'s row displays \"Đã khóa góp ý\" with no \"Góp ý\" button.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is COMPLETED (past end date).\n"
                    + "2. Main supervisor \"GV999601\" has a PENDING submitted outline from student \"Trần Minh Quang\" (\"9990000601\")."
    )
    void ITC055_viewDeadlineAndOutlines_whenDeadlineClosed() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống kiểm thử khóa góp ý khi hết hạn", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusDays(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(10));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("COMPLETED")));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC056",
            function = "View and Filter Supervised Outlines",
            description = "Verify that supervisor feedback is locked and a not-started deadline badge is displayed before the outline review period opens",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Văn Hùng\").\n"
                    + "2. Open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\") while the outline review deadline has not started yet.",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline in NOT_STARTED status.\n"
                    + "2. The API GET /outline/supervisor-list returns HTTP 200 with code = 1000 and includes student \"Trần Minh Quang\"'s PENDING outline.\n"
                    + "3. The deadline banner displays \"Chưa mở\", and student \"Trần Minh Quang\"'s row displays \"Đã khóa góp ý\" with no \"Góp ý\" button.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline has a future start date (NOT_STARTED).\n"
                    + "2. Main supervisor \"GV999601\" has a PENDING submitted outline from student \"Trần Minh Quang\" (\"9990000601\")."
    )
    void ITC056_viewDeadlineAndOutlines_whenDeadlineNotStarted() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống kiểm thử khóa góp ý khi chưa mở hạn", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        outlineDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(5));
        outlineDeadline.setStatus(DeadlineStatus.NOT_STARTED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("NOT_STARTED")));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));
    }

    // =========================================================================
    // FUNCTION 2: View Outline Detail and Submission History (ITC057..ITC058)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC057",
            function = "View Outline Detail and Submission History",
            description = "Verify that a supervisor can open the submission history modal and view multiple outline submission versions with reviewer and supervisor feedback",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").\n"
                    + "2. Click the \"Lịch sử\" button on the row of student \"Lê Thị Mai\" (\"9990000602\").",
            expected = "1. The API GET /outline/{publicId} returns HTTP 200 with code = 1000 and 2 history records ordered newest first (version 2 in PENDING status followed by version 1 in REQUEST_CHANGES status with both reviewer and supervisor feedback).\n"
                    + "2. The database contains 2 thesis outline history records for student \"9990000602\" in the current semester.\n"
                    + "3. The modal \"Lịch sử các lần nộp đề cương — Lê Thị Mai (9990000602)\" displays \"Lần 2\" with badge \"Đã nộp, chờ nhận xét\" and \"Lần 1\" with badge \"Yêu cầu chỉnh sửa\", reviewer feedback \"Cần bổ sung sơ đồ kiến trúc tổng thể\" (\"Bởi: Hoàng Thị Thu\"), and supervisor feedback \"Bổ sung sơ đồ phân rã chức năng ở bản 1\" (\"Bởi: Nguyễn Văn Hùng\").",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Mai\" (\"9990000602\") submitted version 1 (commented by GVHD and requested changes by GVNX) and resubmitted version 2 (PENDING)."
    )
    void ITC057_getOutlineDetail_returnsOrderedMultiVersionHistory() throws Exception {
        LocalDateTime t0 = LocalDateTime.now().minusHours(3);
        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số ứng dụng AI", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t2, SAMPLE_PDF_URL_2, OutlineStatus.PENDING, null, null, t0.plusHours(1));
        saveOutlineHistory(outline, SAMPLE_PDF_URL_2, "Bản nộp lần 1", OutlineStatus.REQUEST_CHANGES, "Cần bổ sung sơ đồ kiến trúc tổng thể", "Bổ sung sơ đồ phân rã chức năng ở bản 1", t0);
        saveOutlineHistory(outline, SAMPLE_PDF_URL_2, "Bản nộp lần 2 sau chỉnh sửa", OutlineStatus.PENDING, null, null, t0.plusHours(1));

        mockMvc.perform(get("/outline/{publicId}", outline.getPublicId())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.histories", hasSize(2)))
                .andExpect(jsonPath("$.data.histories[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.histories[0].statusDescription").value("Đã nộp, chờ nhận xét"))
                .andExpect(jsonPath("$.data.histories[1].status").value("REQUEST_CHANGES"))
                .andExpect(jsonPath("$.data.histories[1].statusDescription").value("Yêu cầu chỉnh sửa"))
                .andExpect(jsonPath("$.data.histories[1].reviewFeedback").value("Cần bổ sung sơ đồ kiến trúc tổng thể"))
                .andExpect(jsonPath("$.data.histories[1].reviewerName").value("Hoàng Thị Thu"))
                .andExpect(jsonPath("$.data.histories[1].advisorFeedback").value("Bổ sung sơ đồ phân rã chức năng ở bản 1"));

        assertThat(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())).hasSize(2);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC058",
            function = "View Outline Detail and Submission History",
            description = "Verify that a supervisor can open the outline preview modal from the supervised outline table and view student metadata and existing advisor feedback",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").\n"
                    + "2. Click the outline file link on the row of student \"Trần Minh Quang\" (\"9990000601\").",
            expected = "1. The API GET /outline/supervisor-list returns HTTP 200 with code = 1000 including student \"Trần Minh Quang\"'s outline file URL and existing supervisor feedback \"Góp ý xem trước cho bản đề cương hiện tại\".\n"
                    + "2. The database confirms student \"9990000601\"'s outline stores a non-empty file URL and the supervisor feedback.\n"
                    + "3. The preview modal opens displaying student \"Trần Minh Quang (9990000601)\", supervisor \"Nguyễn Văn Hùng\", commenting lecturer \"Hoàng Thị Thu\", existing supervisor feedback \"Góp ý xem trước cho bản đề cương hiện tại\", a PDF preview iframe, and toast \"Đã đọc đề cương của sinh viên Trần Minh Quang!\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000601\") has a PENDING PDF outline with existing supervisor feedback \"Góp ý xem trước cho bản đề cương hiện tại\"."
    )
    void ITC058_getSupervisedOutlineMetadata_forPreviewModal() throws Exception {
        String existingFeedback = "Góp ý xem trước cho bản đề cương hiện tại";
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống phân tích cảm xúc bài đánh giá sản phẩm", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, existingFeedback, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000601"))
                .andExpect(jsonPath("$.data[0].studentName").value("Trần Minh Quang"))
                .andExpect(jsonPath("$.data[0].lecturerName").value("Nguyễn Văn Hùng"))
                .andExpect(jsonPath("$.data[0].reviewerName").value("Hoàng Thị Thu"))
                .andExpect(jsonPath("$.data[0].outlineFile").value(notNullValue()))
                .andExpect(jsonPath("$.data[0].advisorFeedback").value(existingFeedback));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getOutlineFile()).isEqualTo(SAMPLE_PDF_URL_1);
        assertThat(reloaded.getAdvisorFeedback()).isEqualTo(existingFeedback);
    }

    // =========================================================================
    // FUNCTION 3: Submit and Update Supervisor Feedback (ITC059..ITC067)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC059",
            function = "Submit and Update Supervisor Feedback",
            description = "Verify that a main supervisor can submit initial feedback on a pending student outline when the deadline is open",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").\n"
                    + "2. Click \"Góp ý\" on the pending row of student \"Trần Minh Quang\" (\"9990000601\").\n"
                    + "3. Enter \"  Bố cục đề cương rõ ràng, em cần bổ sung thêm sơ đồ ERD chi tiết.  \" into the feedback field and click \"Lưu nhận xét\".",
            expected = "1. The API PUT /outline/{publicId}/advisor-feedback with trimmed feedback returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Gửi nhận xét góp ý đề cương thành công\".\n"
                    + "3. The database updates thesis_outline.advisor_feedback and the latest thesis_outline_history.advisor_feedback to \"Bố cục đề cương rõ ràng, em cần bổ sung thêm sơ đồ ERD chi tiết.\", preserves outline status as PENDING and thesis stage as STAGE_2_TOPIC_CONFIRMED, and stores notification \"GVHD đã nhận xét đề cương của bạn.\" for student \"9990000601\".\n"
                    + "4. The UI shows toast \"Đã gửi nhận xét góp ý cho sinh viên Trần Minh Quang thành công!\", displays the feedback under \"GÓP Ý CỦA GVHD\", and changes the action button label to \"Sửa góp ý\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000601\") has a PENDING submitted outline with no supervisor feedback yet, supervised by \"GV999601\"."
    )
    void ITC059_submitInitialAdvisorFeedback_whenDeadlineOpen() throws Exception {
        LocalDateTime submittedAt = LocalDateTime.now().minusHours(1);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, submittedAt);
        ThesisOutlineHistory history = saveOutlineHistory(outline, SAMPLE_PDF_URL_1, "Bản nộp lần đầu", OutlineStatus.PENDING, null, null, submittedAt);

        String rawFeedback = "  Bố cục đề cương rõ ràng, em cần bổ sung thêm sơ đồ ERD chi tiết.  ";
        String expectedTrimmed = rawFeedback.trim();

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"" + rawFeedback + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi nhận xét góp ý đề cương thành công"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getAdvisorFeedback()).isEqualTo(expectedTrimmed);
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(reloaded.getThesisTopic().getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        ThesisOutlineHistory reloadedHistory = thesisOutlineHistoryRepository.findById(history.getId()).orElseThrow();
        assertThat(reloadedHistory.getAdvisorFeedback()).isEqualTo(expectedTrimmed);

        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications).anyMatch(n -> "GVHD đã nhận xét đề cương của bạn.".equals(n.getContent()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC060",
            function = "Submit and Update Supervisor Feedback",
            description = "Verify that a main supervisor can edit existing supervisor feedback and sync the updated feedback to the latest submission history",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").\n"
                    + "2. Click \"Sửa góp ý\" on the row of student \"Trần Minh Quang\" (\"9990000601\").\n"
                    + "3. Replace the pre-filled feedback with \"Đã cập nhật góp ý: bổ sung phân tích yêu cầu phi chức năng và kế hoạch tuần.\" and click \"Lưu nhận xét\".",
            expected = "1. The modal pre-fills the existing feedback \"Góp ý ban đầu về chương 1.\".\n"
                    + "2. The API PUT /outline/{publicId}/advisor-feedback returns HTTP 200 with code = 1000 and message \"Gửi nhận xét góp ý đề cương thành công\".\n"
                    + "3. The database overwrites advisor_feedback on both the outline and its latest submission history record with \"Đã cập nhật góp ý: bổ sung phân tích yêu cầu phi chức năng và kế hoạch tuần.\" and records a new student notification.\n"
                    + "4. The UI shows toast \"Đã gửi nhận xét góp ý cho sinh viên Trần Minh Quang thành công!\" and displays the updated feedback text in the row.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000601\") has a PENDING submitted outline with existing supervisor feedback \"Góp ý ban đầu về chương 1.\"."
    )
    void ITC060_editExistingAdvisorFeedback_updatesOutlineAndLatestHistory() throws Exception {
        LocalDateTime submittedAt = LocalDateTime.now().minusHours(1);
        String oldFeedback = "Góp ý ban đầu về chương 1.";
        String updatedFeedback = "Đã cập nhật góp ý: bổ sung phân tích yêu cầu phi chức năng và kế hoạch tuần.";

        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, oldFeedback, submittedAt);
        ThesisOutlineHistory history = saveOutlineHistory(outline, SAMPLE_PDF_URL_1, "Bản nộp đã có góp ý cũ", OutlineStatus.PENDING, null, oldFeedback, submittedAt);

        int notifBefore = notificationRepository.findNotifications(student1.getAccount().getId(), null).size();

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"" + updatedFeedback + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi nhận xét góp ý đề cương thành công"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getAdvisorFeedback()).isEqualTo(updatedFeedback);
        ThesisOutlineHistory reloadedHistory = thesisOutlineHistoryRepository.findById(history.getId()).orElseThrow();
        assertThat(reloadedHistory.getAdvisorFeedback()).isEqualTo(updatedFeedback);
        assertThat(notificationRepository.findNotifications(student1.getAccount().getId(), null)).hasSize(notifBefore + 1);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC061",
            function = "Submit and Update Supervisor Feedback",
            description = "Verify that a main supervisor can submit feedback on an outline in REQUEST_CHANGES status while viewing the commenting lecturer's review feedback",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").\n"
                    + "2. Click the \"Yêu cầu sửa\" tab and click \"Góp ý\" on student \"Lê Thị Mai\" (\"9990000602\")'s row.\n"
                    + "3. Verify the commenting lecturer's review feedback is displayed in the modal, enter \"Em sửa theo góp ý của GVNX và bổ sung thêm đặc tả API.\", and click \"Lưu nhận xét\".",
            expected = "1. The feedback modal displays the commenting lecturer's feedback \"Cần bổ sung sơ đồ kiến trúc tổng thể\".\n"
                    + "2. The API PUT /outline/{publicId}/advisor-feedback returns HTTP 200 with code = 1000 and message \"Gửi nhận xét góp ý đề cương thành công\".\n"
                    + "3. The database updates advisor_feedback on the outline and latest history record while preserving status = REQUEST_CHANGES and review_feedback = \"Cần bổ sung sơ đồ kiến trúc tổng thể\".\n"
                    + "4. The UI shows toast \"Đã gửi nhận xét góp ý cho sinh viên Lê Thị Mai thành công!\" and displays the new supervisor feedback in the \"Yêu cầu sửa\" tab.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thị Mai\" (\"9990000602\") has an outline in REQUEST_CHANGES status with reviewer feedback \"Cần bổ sung sơ đồ kiến trúc tổng thể\" and no supervisor feedback yet."
    )
    void ITC061_submitAdvisorFeedback_onRequestChangesOutline() throws Exception {
        LocalDateTime submittedAt = LocalDateTime.now().minusHours(2);
        String reviewerNote = "Cần bổ sung sơ đồ kiến trúc tổng thể";
        String advisorNote = "Em sửa theo góp ý của GVNX và bổ sung thêm đặc tả API.";

        ThesisTopic t2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số ứng dụng AI", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t2, SAMPLE_PDF_URL_2, OutlineStatus.REQUEST_CHANGES, reviewerNote, null, submittedAt);
        ThesisOutlineHistory history = saveOutlineHistory(outline, SAMPLE_PDF_URL_2, "Bản nộp chờ sửa", OutlineStatus.REQUEST_CHANGES, reviewerNote, null, submittedAt);

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"" + advisorNote + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi nhận xét góp ý đề cương thành công"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(reloaded.getReviewFeedback()).isEqualTo(reviewerNote);
        assertThat(reloaded.getAdvisorFeedback()).isEqualTo(advisorNote);
        assertThat(thesisOutlineHistoryRepository.findById(history.getId()).orElseThrow().getAdvisorFeedback())
                .isEqualTo(advisorNote);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC062",
            function = "Submit and Update Supervisor Feedback",
            description = "Verify that a main supervisor can submit feedback on a student outline during the extended grading period",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\") while the outline deadline is in EXTENDED status.\n"
                    + "2. Click \"Góp ý\" on student \"Trần Minh Quang\" (\"9990000601\")'s row.\n"
                    + "3. Enter \"Góp ý bổ sung trong thời gian gia hạn chấm.\" and click \"Lưu nhận xét\".",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and status EXTENDED; the deadline banner displays \"Đã hết hạn nộp — Đang gia hạn chấm đến\".\n"
                    + "2. The API PUT /outline/{publicId}/advisor-feedback returns HTTP 200 with code = 1000 and message \"Gửi nhận xét góp ý đề cương thành công\".\n"
                    + "3. The database updates advisor_feedback on the outline and latest history record to \"Góp ý bổ sung trong thời gian gia hạn chấm.\" and creates a student notification.\n"
                    + "4. The UI shows toast \"Đã gửi nhận xét góp ý cho sinh viên Trần Minh Quang thành công!\" and displays the feedback in the row.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is in EXTENDED status within its allowed date range.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000601\") has a PENDING submitted outline supervised by \"GV999601\"."
    )
    void ITC062_submitAdvisorFeedback_duringExtendedGradingPeriod() throws Exception {
        String extendedFeedback = "Góp ý bổ sung trong thời gian gia hạn chấm.";
        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(3));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(2));
        outlineDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        LocalDateTime submittedAt = LocalDateTime.now().minusDays(1);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống kiểm thử góp ý trong giai đoạn gia hạn chấm", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, submittedAt);
        ThesisOutlineHistory history = saveOutlineHistory(outline, SAMPLE_PDF_URL_1, "Bản nộp trước gia hạn", OutlineStatus.PENDING, null, null, submittedAt);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("EXTENDED")));

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"" + extendedFeedback + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi nhận xét góp ý đề cương thành công"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getAdvisorFeedback())
                .isEqualTo(extendedFeedback);
        assertThat(thesisOutlineHistoryRepository.findById(history.getId()).orElseThrow().getAdvisorFeedback())
                .isEqualTo(extendedFeedback);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC063",
            function = "Submit and Update Supervisor Feedback",
            description = "Verify that submitting blank or whitespace-only supervisor feedback is blocked by client-side validation and rejected by the backend API",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").\n"
                    + "2. Click \"Góp ý\" on student \"Trần Minh Quang\" (\"9990000601\")'s row.\n"
                    + "3. Enter only spaces \"     \" into the feedback field and click \"Lưu nhận xét\".\n"
                    + "4. Verify the backend API rejects a whitespace-only feedback payload on PUT /outline/{publicId}/advisor-feedback.",
            expected = "1. The UI blocks submission on the client side, keeps the feedback modal open, and displays inline validation message \"Vui lòng nhập nội dung góp ý đề cương!\".\n"
                    + "2. Direct API PUT /outline/{publicId}/advisor-feedback with whitespace-only feedback returns HTTP 400 with code = 4000 and message \"Vui lòng nhập ý kiến nhận xét đề cương\".\n"
                    + "3. The database keeps advisor_feedback as NULL on both the outline and its latest submission history record.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000601\") has a PENDING submitted outline with no supervisor feedback yet."
    )
    void ITC063_submitBlankAdvisorFeedback_returns400() throws Exception {
        LocalDateTime submittedAt = LocalDateTime.now().minusHours(1);
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống kiểm thử validate góp ý rỗng", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, submittedAt);
        ThesisOutlineHistory history = saveOutlineHistory(outline, SAMPLE_PDF_URL_1, "Bản nộp kiểm thử", OutlineStatus.PENDING, null, null, submittedAt);

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Vui lòng nhập ý kiến nhận xét đề cương"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getAdvisorFeedback()).isNull();
        assertThat(thesisOutlineHistoryRepository.findById(history.getId()).orElseThrow().getAdvisorFeedback()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC064",
            function = "Submit and Update Supervisor Feedback",
            description = "Verify that submitting supervisor feedback for a student who has not uploaded an outline file yet is blocked with a conflict error",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").\n"
                    + "2. Click the \"Tất cả\" tab and locate student \"Trần Minh Quang\" (\"9990000601\") with badge \"Chưa nộp\".\n"
                    + "3. Click \"Góp ý\", enter \"Góp ý khi sinh viên chưa nộp file\", and click \"Lưu nhận xét\".",
            expected = "1. The API PUT /outline/{publicId}/advisor-feedback returns HTTP 409 with code = 3082.\n"
                    + "2. The response message is \"Sinh viên chưa nộp file đề cương\".\n"
                    + "3. The database keeps advisor_feedback as NULL and status as NULL for student \"9990000601\"'s outline.\n"
                    + "4. The UI displays error toast \"Sinh viên chưa nộp file đề cương\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Quang\" (\"9990000601\") has an assigned commenting lecturer (outline record exists) but has not uploaded any outline file yet."
    )
    void ITC064_submitAdvisorFeedback_whenOutlineNotSubmitted_returns409() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống kiểm thử sinh viên chưa nộp file đề cương", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, null, null, null, null, null);

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Góp ý khi sinh viên chưa nộp file\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3082))
                .andExpect(jsonPath("$.message").value("Sinh viên chưa nộp file đề cương"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isNull();
        assertThat(reloaded.getAdvisorFeedback()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC065",
            function = "Submit and Update Supervisor Feedback",
            description = "Verify that submitting supervisor feedback on a disqualified thesis outline (REJECTED) is blocked because the thesis topic is no longer in progress",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt đề cương\" screen (\"/lecturer/outline-review\").\n"
                    + "2. Click the \"Không đạt\" tab and click \"Góp ý\" on student \"Vũ Ngọc Ánh\" (\"9990000604\")'s row.\n"
                    + "3. Enter \"Góp ý cho đề tài đã bị đình chỉ\" and click \"Lưu nhận xét\".",
            expected = "1. The API PUT /outline/{publicId}/advisor-feedback returns HTTP 409 with code = 3057.\n"
                    + "2. The response message is \"Đề tài không ở trạng thái đang thực hiện\".\n"
                    + "3. The database keeps advisor_feedback as NULL and thesis topic status as DISQUALIFIED for student \"9990000604\".\n"
                    + "4. The UI displays error toast \"Đề tài không ở trạng thái đang thực hiện\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Vũ Ngọc Ánh\" (\"9990000604\") has a REJECTED outline and a DISQUALIFIED thesis topic supervised by \"GV999601\"."
    )
    void ITC065_submitAdvisorFeedback_whenTopicDisqualified_returns409() throws Exception {
        ThesisTopic t4 = saveTopic(student4, mainSupervisor, null, "Hệ thống kiểm thử đề tài đã bị đình chỉ", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.DISQUALIFIED);
        ThesisOutline outline = saveOutline(t4, SAMPLE_PDF_URL_4, OutlineStatus.REJECTED, "Không đáp ứng yêu cầu đề cương", null, LocalDateTime.now().minusHours(2));

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Góp ý cho đề tài đã bị đình chỉ\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3057))
                .andExpect(jsonPath("$.message").value("Đề tài không ở trạng thái đang thực hiện"));

        ThesisOutline reloaded = thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow();
        assertThat(reloaded.getAdvisorFeedback()).isNull();
        assertThat(reloaded.getThesisTopic().getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC066",
            function = "Submit and Update Supervisor Feedback",
            description = "Verify that submitting supervisor feedback is blocked when the grading deadline closes after the feedback modal is already open",
            procedure = "1. Log in as a main Supervisor, open the \"Duyệt đề cương\" screen, and click \"Góp ý\" on student \"Trần Minh Quang\"'s row while the deadline is open.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline transitions to COMPLETED before clicking save.\n"
                    + "3. Enter \"Góp ý sau khi hết hạn chấm\" and click \"Lưu nhận xét\".",
            expected = "1. The API PUT /outline/{publicId}/advisor-feedback returns HTTP 403 with code = 3086.\n"
                    + "2. The response message is \"Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn\".\n"
                    + "3. The database keeps advisor_feedback as NULL on student \"9990000601\"'s outline.\n"
                    + "4. The UI displays error toast \"Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn\".",
            precondition = "1. Main supervisor \"GV999601\" opens the feedback modal on student \"9990000601\"'s PENDING outline while the deadline is OPEN, and the deadline transitions to COMPLETED before saving."
    )
    void ITC066_submitAdvisorFeedback_whenGradingDeadlineClosed_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống kiểm thử đóng hạn chấm trước khi lưu góp ý", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusDays(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Góp ý sau khi hết hạn chấm\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3086))
                .andExpect(jsonPath("$.message").value("Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getAdvisorFeedback()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC067",
            function = "Submit and Update Supervisor Feedback",
            description = "Verify that submitting supervisor feedback is blocked when the outline deadline has not started before saving",
            procedure = "1. Log in as a main Supervisor, open the \"Duyệt đề cương\" screen, and click \"Góp ý\" on student \"Trần Minh Quang\"'s row while the deadline is open.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline transitions to NOT_STARTED (future start date) before clicking save.\n"
                    + "3. Enter \"Góp ý trước thời điểm mở hạn\" and click \"Lưu nhận xét\".",
            expected = "1. The API PUT /outline/{publicId}/advisor-feedback returns HTTP 403 with code = 3085.\n"
                    + "2. The response message is \"Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc\".\n"
                    + "3. The database keeps advisor_feedback as NULL on student \"9990000601\"'s outline.\n"
                    + "4. The UI displays error toast \"Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc\".",
            precondition = "1. Main supervisor \"GV999601\" opens the feedback modal on student \"9990000601\"'s PENDING outline while the deadline is OPEN, and the deadline transitions to NOT_STARTED before saving."
    )
    void ITC067_submitAdvisorFeedback_whenDeadlineNotStarted_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Hệ thống kiểm thử hạn chưa mở trước khi lưu góp ý", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        outlineDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(5));
        outlineDeadline.setStatus(DeadlineStatus.NOT_STARTED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Góp ý trước thời điểm mở hạn\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3085))
                .andExpect(jsonPath("$.message").value("Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getAdvisorFeedback()).isNull();
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-025 .. TC-SEC-030)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-025",
            scenario = "An unauthenticated user opens the outline review screen directly and calls supervisor outline APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/lecturer/outline-review\" directly on the Lecturer portal and call GET /outline/supervisor-list and PUT /outline/{publicId}/advisor-feedback",
            then = "GET /my-info, GET /outline/supervisor-list, and PUT /outline/{publicId}/advisor-feedback return HTTP 401 with code = 2000; the UI automatically redirects to \"/login\" and displays no outline data"
    )
    void TC_SEC_025_unauthenticatedAccess_returns401() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Đề tài kiểm thử truy cập ẩn danh", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Góp ý ẩn danh\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-026",
            scenario = "A student accesses the outline review screen and invokes supervisor outline list and advisor feedback APIs",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in with a Student account (without SUPERVISOR role or VIEW_ADVISED_STUDENT authority)",
            when = "Open \"/lecturer/outline-review\" directly on the Lecturer portal and call GET /outline/supervisor-list and PUT /outline/{publicId}/advisor-feedback",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /outline/supervisor-list returns HTTP 403 with code = 2001 and message \"Tài khoản hiện tại không phải là giảng viên\"; PUT /outline/{publicId}/advisor-feedback returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and advisor_feedback remains NULL in the database"
    )
    void TC_SEC_026_studentCallsSupervisorOutlineApis_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Đề tài kiểm thử phân quyền sinh viên", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Tài khoản hiện tại không phải là giảng viên"));

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Sinh viên tự góp ý trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getAdvisorFeedback()).isNull();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-027",
            scenario = "A plain lecturer without the SUPERVISOR role accesses the outline review screen and calls advisor feedback APIs",
            roleSession = "Lecturer (LECTURER), logged in",
            technique = Technique.EP,
            given = "Logged in with a Lecturer account not assigned as a supervisor in the semester (without SUPERVISOR role)",
            when = "Open \"/lecturer/outline-review\" directly on the Lecturer portal and call GET /outline/{publicId} and PUT /outline/{publicId}/advisor-feedback",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /outline/{publicId} returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập thông tin đề cương này\"; PUT /outline/{publicId}/advisor-feedback returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and advisor_feedback remains NULL in the database"
    )
    void TC_SEC_027_plainLecturerCallsAdvisorFeedbackApis_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Đề tài kiểm thử phân quyền giảng viên thường", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/{publicId}", outline.getPublicId())
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập thông tin đề cương này"));

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(plainLecturerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Giảng viên thường gửi góp ý trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getAdvisorFeedback()).isNull();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-028",
            scenario = "A supervisor session with a logged-out token accesses the outline review screen and advisor feedback APIs",
            roleSession = "Supervisor (SUPERVISOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The supervisor has logged out via POST /log-out so the token is invalidated, while the browser still sends the old access_token cookie",
            when = "Open \"/lecturer/outline-review\" and call GET /outline/supervisor-list and PUT /outline/{publicId}/advisor-feedback with the logged-out token",
            then = "GET /my-info, GET /outline/supervisor-list, and PUT /outline/{publicId}/advisor-feedback return HTTP 401 with code = 2000; the UI redirects to \"/login\", displays no data, and advisor_feedback remains NULL in the database"
    )
    void TC_SEC_028_loggedOutSupervisorToken_returns401() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Đề tài kiểm thử token đã đăng xuất", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        Cookie freshCookie = new Cookie("access_token", authenticationService.createToken(mainSupervisor.getAccount()));
        mockMvc.perform(post("/log-out").cookie(freshCookie))
                .andExpect(status().isOk());

        mockMvc.perform(get("/my-info").cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(freshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(freshCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Góp ý với token đã đăng xuất\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getAdvisorFeedback()).isNull();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-029",
            scenario = "A co-supervisor attempts to submit advisor feedback via direct API despite read-only UI",
            roleSession = "Co-Supervisor (SUPERVISOR), logged in as co-lecturer",
            technique = Technique.DECISION_TABLE,
            given = "Supervisor \"GV999602\" is assigned as the co-supervisor (not the main supervisor) of student \"9990000601\"'s thesis topic with a PENDING submitted outline",
            when = "Open \"/lecturer/outline-review\" as Co-Supervisor \"GV999602\" and invoke PUT /outline/{publicId}/advisor-feedback directly",
            then = "The UI displays badge \"Đồng GVHD (Chỉ xem)\" with no \"Góp ý\" button; PUT /outline/{publicId}/advisor-feedback returns HTTP 403 with code = 2001 and message \"Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền ghi nhận xét đề cương\", and advisor_feedback remains NULL in the database"
    )
    void TC_SEC_029_coSupervisorSubmitsAdvisorFeedback_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, coSupervisor, "Đề tài kiểm thử quyền đồng hướng dẫn", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(coSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"Đồng hướng dẫn gửi góp ý trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền ghi nhận xét đề cương"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getAdvisorFeedback()).isNull();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-030",
            scenario = "An unrelated supervisor attempts to view detail or submit advisor feedback for another supervisor's student outline",
            roleSession = "Supervisor (SUPERVISOR), logged in as unrelated supervisor",
            technique = Technique.ERROR_GUESSING,
            given = "Supervisor \"GV999603\" is logged in while student \"9990000601\" is supervised by \"GV999601\" and has a PENDING submitted outline",
            when = "Open \"/lecturer/outline-review\" as Supervisor \"GV999603\" and invoke GET /outline/{publicId} and PUT /outline/{publicId}/advisor-feedback targeting student \"9990000601\"'s outline",
            then = "Student \"9990000601\" is not displayed in Supervisor \"GV999603\"'s list; GET /outline/{publicId} returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập thông tin đề cương này\"; PUT /outline/{publicId}/advisor-feedback returns HTTP 403 with code = 2001 and message \"Bạn không có quyền nhận xét đề cương của đề tài này\", and advisor_feedback remains NULL in the database"
    )
    void TC_SEC_030_unrelatedSupervisorAccessesOtherStudentOutline_returns403() throws Exception {
        ThesisTopic t1 = saveTopic(student1, mainSupervisor, null, "Đề tài thuộc GV999601 không cho GV999603 thao tác", ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisOutline outline = saveOutline(t1, SAMPLE_PDF_URL_1, OutlineStatus.PENDING, null, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/outline/supervisor-list")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(otherSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(0)));

        mockMvc.perform(get("/outline/{publicId}", outline.getPublicId())
                        .cookie(otherSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập thông tin đề cương này"));

        mockMvc.perform(put("/outline/{publicId}/advisor-feedback", outline.getPublicId())
                        .cookie(otherSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feedback\":\"GVHD khác gửi góp ý trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền nhận xét đề cương của đề tài này"));

        assertThat(thesisOutlineRepository.findByPublicId(outline.getPublicId()).orElseThrow().getAdvisorFeedback()).isNull();
    }
}
