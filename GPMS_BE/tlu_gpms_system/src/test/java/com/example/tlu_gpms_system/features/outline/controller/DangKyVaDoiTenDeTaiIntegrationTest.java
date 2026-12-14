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
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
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
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Student Register/Confirm Initial Thesis Title and Request Thesis Title Change",
        sheet = "DangKyVaDoiTenDeTai",
        requirement = "Verify viewing topic title overview and status, confirming initial thesis title, requesting thesis title change, validation and deadline enforcement, notifications, and access control for the Student role",
        description = "Integration tests covering student topic title overview, stage/status/deadline states (OPEN/CLOSED/NOT_STARTED/EXTENDED), initial title confirmation and resubmission after rejection, title change request and resubmission, input/concurrency/deadline guards, notifications to supervisor, and RBAC/session security checks",
        precondition = "An ongoing semester exists with configured outline and topic title deadline; students and supervisors are assigned in the semester"
)
class DangKyVaDoiTenDeTaiIntegrationTest {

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
    private AdvisorRegistrationRepository advisorRegistrationRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private Semester ongoingSemester;
    private SemesterDeadline outlineDeadline;
    private Major major;

    private Teacher mainSupervisor;
    private Teacher coSupervisor;
    private Teacher headOfMajor;

    private Student student1;
    private Student student2;

    private Cookie student1Cookie;
    private Cookie student2Cookie;
    private Cookie mainSupervisorCookie;
    private Cookie headOfMajorCookie;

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
                    .name("Học kỳ Kiểm thử ITC Đăng Ký Và Đổi Tên Đề Tài 2026-2027")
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
        Role hodRole = roleRepository.findById("HEAD_OF_MAJOR").orElseThrow();

        // Khởi tạo giảng viên và trưởng bộ môn test sạch trong transaction (rollback cuối mỗi test)
        mainSupervisor = upsertTestTeacher(
                "GV999401", "itc.mock.svtopic.gv.999401@tlu.edu.vn", "Trần Quốc", "Bảo",
                "0989941401", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, mainSupervisor, 20);
        notificationRepository.deleteAllByAccountId(mainSupervisor.getAccount().getId());

        coSupervisor = upsertTestTeacher(
                "GV999402", "itc.mock.svtopic.gv.999402@tlu.edu.vn", "Phạm Thị", "Lan",
                "0989941402", thsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, coSupervisor, 20);

        headOfMajor = upsertTestTeacher(
                "GV999403", "itc.mock.svtopic.hod.999403@tlu.edu.vn", "Lê Văn", "Minh",
                "0989941403", tsTitle, major, hodRole);

        // Khởi tạo 2 sinh viên test sạch trong transaction
        student1 = upsertTestStudent(
                "9990000401", "itc.mock.svtopic.sv.9990000401@gmail.com", "Nguyễn Thị", "Mai",
                "0989941101", major, studentRole);
        student2 = upsertTestStudent(
                "9990000402", "itc.mock.svtopic.sv.9990000402@gmail.com", "Vũ Minh", "Quân",
                "0989941102", major, studentRole);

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
                        List<TopicTitleHistory> histories =
                                topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
                        topicTitleHistoryRepository.deleteAll(histories);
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
            ThesisStage stage
    ) {
        return thesisTopicRepository.saveAndFlush(ThesisTopic.builder()
                .student(student)
                .lecturer(lecturer)
                .coLecturer(coLecturer)
                .semester(ongoingSemester)
                .name(officialName)
                .currentStage(stage)
                .status(TopicStatus.IN_PROGRESS)
                .build());
    }

    private TopicTitleHistory saveHistory(
            ThesisTopic topic,
            String oldName,
            String newName,
            TopicTitleChangeStatus status,
            Teacher reviewer,
            LocalDateTime requestedAt
    ) {
        return topicTitleHistoryRepository.saveAndFlush(TopicTitleHistory.builder()
                .thesisTopic(topic)
                .oldName(oldName)
                .newName(newName)
                .status(status)
                .reviewer(reviewer)
                .requestedAt(requestedAt)
                .reviewedAt(status == TopicTitleChangeStatus.PENDING ? null : requestedAt.plusMinutes(15))
                .build());
    }

    // =========================================================================
    // FUNCTION 1: View Topic Title Overview and Status (ITC017..ITC022)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC017",
            function = "View Topic Title Overview and Status",
            description = "Verify that a student assigned a main supervisor and co-supervisor without an official title can view the initial title confirmation form when the deadline is open",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\").\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\").",
            expected = "1. The API GET /topic/my-title-history returns HTTP 200 with code = 1000, officialName = null, deadlineStatus = \"OPEN\", lecturerName = \"Trần Quốc Bảo\", coLecturerName = \"Phạm Thị Lan\", and an empty histories list.\n"
                    + "2. The database confirms student \"9990000401\" has a thesis topic with official name = NULL, main supervisor \"GV999401\", co-supervisor \"GV999402\", and 0 topic title history records.\n"
                    + "3. The UI displays heading \"Chốt tên đề tài chính thức\", an enabled empty topic input with placeholder \"Nhập tên đề tài chính thức lần đầu...\", an enabled \"Chốt tên đề tài\" button, supervisor \"Trần Quốc Bảo\", co-supervisor \"Phạm Thị Lan\", and open deadline \"(Đang mở)\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has main supervisor \"Trần Quốc Bảo\" (\"GV999401\"), co-supervisor \"Phạm Thị Lan\" (\"GV999402\"), no official title yet, and no topic title requests."
    )
    void ITC017_viewInitialTitleForm_whenAssignedSupervisorAndDeadlineOpen() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, coSupervisor, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        mockMvc.perform(get("/topic/my-title-history").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.officialName").value(nullValue()))
                .andExpect(jsonPath("$.data.deadlineStatus").value("OPEN"))
                .andExpect(jsonPath("$.data.lecturerName").value("Trần Quốc Bảo"))
                .andExpect(jsonPath("$.data.coLecturerName").value("Phạm Thị Lan"))
                .andExpect(jsonPath("$.data.histories", empty()));

        ThesisTopic reloaded = thesisTopicRepository.findByPublicId(topic.getPublicId()).orElseThrow();
        assertThat(reloaded.getName()).isNull();
        assertThat(reloaded.getLecturer().getTeacherCode()).isEqualTo("GV999401");
        assertThat(reloaded.getCoLecturer().getTeacherCode()).isEqualTo("GV999402");
        assertThat(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(reloaded.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC018",
            function = "View Topic Title Overview and Status",
            description = "Verify that the topic title input and submit button are disabled when the student has not been assigned a supervisor yet",
            procedure = "1. Log in as a Student (\"Vũ Minh Quân\") who has not been assigned a supervisor yet.\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\").",
            expected = "1. The API GET /topic/my-title-history returns HTTP 200 with code = 1000, currentStage = \"STAGE_1_REGISTERING_ADVISOR\", officialName = null, and lecturerName = null.\n"
                    + "2. The database confirms student \"9990000402\"'s thesis topic is at stage STAGE_1_REGISTERING_ADVISOR with no assigned supervisor and official name = NULL.\n"
                    + "3. The UI displays label \"Tên đề tài tốt nghiệp\", supervisor \"Chưa phân công\", a disabled topic title input, and a disabled \"Gửi yêu cầu\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Vũ Minh Quân\" (\"9990000402\") is in STAGE_1_REGISTERING_ADVISOR with no assigned supervisor and no official title."
    )
    void ITC018_viewOverview_whenUnassignedSupervisor_returnsStage1AndNoLecturer() throws Exception {
        ThesisTopic topic = saveTopic(student2, null, null, null, ThesisStage.STAGE_1_REGISTERING_ADVISOR);

        mockMvc.perform(get("/topic/my-title-history").cookie(student2Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.currentStage").value("STAGE_1_REGISTERING_ADVISOR"))
                .andExpect(jsonPath("$.data.officialName").value(nullValue()))
                .andExpect(jsonPath("$.data.lecturerName").value(nullValue()));

        ThesisTopic reloaded = thesisTopicRepository.findByPublicId(topic.getPublicId()).orElseThrow();
        assertThat(reloaded.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        assertThat(reloaded.getLecturer()).isNull();
        assertThat(reloaded.getName()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC019",
            function = "View Topic Title Overview and Status",
            description = "Verify that a student with a pending topic title request sees the pending badge and cannot edit or submit another request",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") who has a pending initial title request.\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\").",
            expected = "1. The API GET /topic/my-title-history returns HTTP 200 with code = 1000, officialName = null, and 1 PENDING history record with newName = \"Hệ thống quản lý đồ án tốt nghiệp ứng dụng AI\".\n"
                    + "2. The database contains 1 PENDING topic title history record for student \"9990000401\" and keeps the official thesis title as NULL.\n"
                    + "3. The UI displays badge \"Đang chờ GVHD duyệt tên đề tài\", fills the disabled input with \"Hệ thống quản lý đồ án tốt nghiệp ứng dụng AI\", and disables the \"Chốt tên đề tài\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has 1 PENDING initial title request for \"Hệ thống quản lý đồ án tốt nghiệp ứng dụng AI\"."
    )
    void ITC019_viewOverview_whenPendingRequestExists() throws Exception {
        String pendingTitle = "Hệ thống quản lý đồ án tốt nghiệp ứng dụng AI";
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, pendingTitle, TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusMinutes(20));

        mockMvc.perform(get("/topic/my-title-history").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.officialName").value(nullValue()))
                .andExpect(jsonPath("$.data.histories", hasSize(1)))
                .andExpect(jsonPath("$.data.histories[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.histories[0].newName").value(pendingTitle));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(thesisTopicRepository.findByPublicId(topic.getPublicId()).orElseThrow().getName()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC020",
            function = "View Topic Title Overview and Status",
            description = "Verify that a student whose latest title request was rejected sees the rejection notice and can edit and resubmit",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") whose initial title request was rejected by the supervisor.\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\").",
            expected = "1. The API GET /topic/my-title-history returns HTTP 200 with code = 1000, officialName = null, and the latest history record in REJECTED status.\n"
                    + "2. The database contains 1 REJECTED topic title history record for student \"9990000401\" and keeps the official thesis title as NULL.\n"
                    + "3. The UI displays rejection notice \"Yêu cầu tên đề tài \\\"Tên đề tài quá chung chung\\\" đã bị GVHD từ chối. Vui lòng chỉnh sửa và gửi lại.\" and keeps the topic input and \"Chốt tên đề tài\" button enabled.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has 1 REJECTED initial title request (\"Tên đề tài quá chung chung\") and no official title."
    )
    void ITC020_viewOverview_whenLatestRequestRejected() throws Exception {
        String rejectedTitle = "Tên đề tài quá chung chung";
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, rejectedTitle, TopicTitleChangeStatus.REJECTED, mainSupervisor, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/topic/my-title-history").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.officialName").value(nullValue()))
                .andExpect(jsonPath("$.data.histories", hasSize(1)))
                .andExpect(jsonPath("$.data.histories[0].status").value("REJECTED"))
                .andExpect(jsonPath("$.data.histories[0].newName").value(rejectedTitle));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(TopicTitleChangeStatus.REJECTED);
        assertThat(thesisTopicRepository.findByPublicId(topic.getPublicId()).orElseThrow().getName()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC021",
            function = "View Topic Title Overview and Status",
            description = "Verify that the topic title input and submit button are disabled when the outline and topic title deadline is closed or not started",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") and open the \"Nộp đề cương\" screen while the deadline is CLOSED.\n"
                    + "2. Update the deadline to NOT_STARTED and reload the \"Nộp đề cương\" screen.",
            expected = "1. When CLOSED, GET /topic/my-title-history returns HTTP 200 with code = 1000 and deadlineStatus = \"CLOSED\"; the UI displays \"Đã hết hạn\" and disables both the topic input and \"Chốt tên đề tài\" button.\n"
                    + "2. When NOT_STARTED, GET /topic/my-title-history returns HTTP 200 with code = 1000 and deadlineStatus = \"NOT_STARTED\"; the UI displays \"Chưa mở\" and \"Hạn nộp đề cương chưa mở\", and disables both the topic input and \"Chốt tên đề tài\" button.",
            precondition = "1. Student \"Nguyễn Thị Mai\" (\"9990000401\") has an assigned supervisor and no official title.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is configured as CLOSED, then NOT_STARTED."
    )
    void ITC021_viewOverview_whenDeadlineClosedAndNotStarted() throws Exception {
        saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        // 1. Trạng thái CLOSED
        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/topic/my-title-history").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("CLOSED"));

        // 2. Trạng thái NOT_STARTED
        outlineDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(5));
        outlineDeadline.setStatus(DeadlineStatus.NOT_STARTED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/topic/my-title-history").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("NOT_STARTED"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC022",
            function = "View Topic Title Overview and Status",
            description = "Verify that the topic title input and submit button are disabled for students during the lecturer extended grading period",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\").\n"
                    + "2. Open the \"Nộp đề cương\" screen (\"/student/outline\") while the deadline is in EXTENDED grading status.",
            expected = "1. The API GET /topic/my-title-history returns HTTP 200 with code = 1000 and deadlineStatus = \"EXTENDED\".\n"
                    + "2. The UI displays \"Đã hết hạn nộp — Đang trong thời gian gia hạn chấm của giảng viên\" and \"Đã hết hạn nộp đề cương cho sinh viên\", and disables both the topic input and \"Chốt tên đề tài\" button.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is in EXTENDED status.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has an assigned supervisor and no official title."
    )
    void ITC022_viewOverview_whenDeadlineExtended() throws Exception {
        saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(2));
        outlineDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/topic/my-title-history").cookie(student1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("EXTENDED"));
    }

    // =========================================================================
    // FUNCTION 2: Confirm Initial Thesis Title (ITC023..ITC028)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC023",
            function = "Confirm Initial Thesis Title",
            description = "Verify that a student can successfully confirm an initial thesis title with leading and trailing whitespace trimmed",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") and open the \"Nộp đề cương\" screen.\n"
                    + "2. Enter \"  Xây dựng hệ thống gợi ý đề tài đồ án tốt nghiệp  \" into the topic title input and click \"Chốt tên đề tài\".",
            expected = "1. The API POST /topic/confirm-title sends trimmed newName = \"Xây dựng hệ thống gợi ý đề tài đồ án tốt nghiệp\" and returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Gửi tên đề tài chính thức thành công\".\n"
                    + "3. The database stores 1 new PENDING topic title history record with old_name = NULL and new_name = \"Xây dựng hệ thống gợi ý đề tài đồ án tốt nghiệp\", keeps the official thesis title as NULL pending supervisor approval, and stores a notification for supervisor \"GV999401\".\n"
                    + "4. The UI shows toast \"Gửi tên đề tài chính thức thành công!\", displays badge \"Đang chờ GVHD duyệt tên đề tài\", and disables the topic input and \"Chốt tên đề tài\" button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has main supervisor \"GV999401\", no official title yet, and no PENDING title requests."
    )
    void ITC023_confirmInitialTitle_validInput_savesPendingAndNotifiesSupervisor() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        String trimmedTitle = "Xây dựng hệ thống gợi ý đề tài đồ án tốt nghiệp";

        mockMvc.perform(post("/topic/confirm-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"  " + trimmedTitle + "  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi tên đề tài chính thức thành công"));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getOldName()).isNull();
        assertThat(histories.get(0).getNewName()).isEqualTo(trimmedTitle);
        assertThat(histories.get(0).getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);

        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isNull();

        List<Notification> notifs = notificationRepository.findNotifications(mainSupervisor.getAccount().getId(), null);
        assertThat(notifs).anyMatch(n -> n.getContent().contains("Nguyễn Thị Mai")
                && n.getContent().contains("đã gửi tên đề tài chính thức chờ bạn xác nhận"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC024",
            function = "Confirm Initial Thesis Title",
            description = "Verify that a student can resubmit a new initial thesis title after a previous initial title request was rejected",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") whose previous initial title request was rejected, and open the \"Nộp đề cương\" screen.\n"
                    + "2. Enter \"Hệ thống hỗ trợ quản lý tiến độ đồ án tốt nghiệp TLU\" and click \"Chốt tên đề tài\".",
            expected = "1. The API POST /topic/confirm-title returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Gửi tên đề tài chính thức thành công\".\n"
                    + "3. The database contains 2 topic title history records for student \"9990000401\" (1 REJECTED and 1 new PENDING with old_name = NULL and new_name = \"Hệ thống hỗ trợ quản lý tiến độ đồ án tốt nghiệp TLU\").\n"
                    + "4. The UI shows toast \"Gửi tên đề tài chính thức thành công!\", hides the rejection notice, displays badge \"Đang chờ GVHD duyệt tên đề tài\", and disables the input and button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has 1 REJECTED initial title request (\"Tên đề tài sơ bộ chưa đạt\") and no official title."
    )
    void ITC024_confirmInitialTitle_resubmitAfterRejection_createsNewPendingRecord() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, "Tên đề tài sơ bộ chưa đạt", TopicTitleChangeStatus.REJECTED,
                mainSupervisor, LocalDateTime.now().minusHours(2));

        String resubmittedTitle = "Hệ thống hỗ trợ quản lý tiến độ đồ án tốt nghiệp TLU";
        mockMvc.perform(post("/topic/confirm-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"" + resubmittedTitle + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi tên đề tài chính thức thành công"));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(2);
        assertThat(histories.get(0).getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(histories.get(0).getOldName()).isNull();
        assertThat(histories.get(0).getNewName()).isEqualTo(resubmittedTitle);
        assertThat(histories.get(1).getStatus()).isEqualTo(TopicTitleChangeStatus.REJECTED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC025",
            function = "Confirm Initial Thesis Title",
            description = "Verify that submitting a blank or whitespace-only initial thesis title is blocked by client-side validation without calling the API",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") and open the \"Nộp đề cương\" screen.\n"
                    + "2. Enter whitespace only (\"   \") into the topic title input and click \"Chốt tên đề tài\".",
            expected = "1. No request is sent to POST /topic/confirm-title.\n"
                    + "2. The UI displays inline validation error \"Vui lòng nhập tên đề tài!\".\n"
                    + "3. The database contains 0 topic title history records for student \"9990000401\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has an assigned supervisor and no official title."
    )
    void ITC025_confirmInitialTitle_blankTitle_rejectedWith400AndNoHistory() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        mockMvc.perform(post("/topic/confirm-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Tên đề tài không được để trống"));

        assertThat(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC026",
            function = "Confirm Initial Thesis Title",
            description = "Verify that submitting an initial thesis title exceeding 500 characters is blocked by client-side validation without calling the API",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") and open the \"Nộp đề cương\" screen.\n"
                    + "2. Enter a 501-character thesis title and click \"Chốt tên đề tài\".",
            expected = "1. No request is sent to POST /topic/confirm-title.\n"
                    + "2. The UI displays inline validation error \"Tên đề tài không được vượt quá 500 ký tự!\".\n"
                    + "3. The database contains 0 topic title history records for student \"9990000401\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has an assigned supervisor and no official title."
    )
    void ITC026_confirmInitialTitle_exceeds500Chars_rejectedWith400AndNoHistory() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        String longTitle = "A".repeat(501);

        mockMvc.perform(post("/topic/confirm-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"" + longTitle + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3048))
                .andExpect(jsonPath("$.message").value("Tên đề tài không được vượt quá 500 ký tự"));

        assertThat(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC027",
            function = "Confirm Initial Thesis Title",
            description = "Verify that confirming an initial thesis title is blocked when another pending request is submitted concurrently before clicking submit",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") and open the \"Nộp đề cương\" screen.\n"
                    + "2. Concurrently in another session, submit an initial title request so the thesis topic already has a PENDING record.\n"
                    + "3. Enter \"Tên đề tài gửi trùng lặp\" into the input and click \"Chốt tên đề tài\".",
            expected = "1. The API POST /topic/confirm-title returns HTTP 409 with code = 3051.\n"
                    + "2. The response message is \"Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận\".\n"
                    + "3. The database retains only the 1 existing PENDING history record and creates no duplicate.\n"
                    + "4. The UI displays error toast \"Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận\".",
            precondition = "1. Student \"Nguyễn Thị Mai\" (\"9990000401\") opens \"Nộp đề cương\" with no PENDING request, and a PENDING request is concurrently created before clicking submit."
    )
    void ITC027_confirmInitialTitle_whenPendingExists_returns409() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, "Tên đề tài đã gửi ở phiên khác", TopicTitleChangeStatus.PENDING,
                null, LocalDateTime.now().minusMinutes(5));

        mockMvc.perform(post("/topic/confirm-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"Tên đề tài gửi trùng lặp\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3051))
                .andExpect(jsonPath("$.message").value("Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận"));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getNewName()).isEqualTo("Tên đề tài đã gửi ở phiên khác");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC028",
            function = "Confirm Initial Thesis Title",
            description = "Verify that confirming an initial thesis title is blocked when the deadline closes before clicking submit",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") and open the \"Nộp đề cương\" screen while the deadline is open.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline closes before clicking submit.\n"
                    + "3. Enter \"Tên đề tài nộp sau khi hết hạn\" and click \"Chốt tên đề tài\".",
            expected = "1. The API POST /topic/confirm-title returns HTTP 403 with code = 3054.\n"
                    + "2. The response message is \"Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc\".\n"
                    + "3. The database contains 0 topic title history records for student \"9990000401\".\n"
                    + "4. The UI displays error toast \"Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc\".",
            precondition = "1. Student \"Nguyễn Thị Mai\" (\"9990000401\") opens \"Nộp đề cương\" while the deadline is OPEN, and the deadline transitions to COMPLETED before clicking submit."
    )
    void ITC028_confirmInitialTitle_whenDeadlineClosed_returns403() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(post("/topic/confirm-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"Tên đề tài nộp sau khi hết hạn\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3054))
                .andExpect(jsonPath("$.message").value("Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc"));

        assertThat(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId())).isEmpty();
    }

    // =========================================================================
    // FUNCTION 3: Request Thesis Title Change (ITC029..ITC034)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC029",
            function = "Request Thesis Title Change",
            description = "Verify that a student with an approved official title can successfully submit a thesis title change request",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") who has an approved official title, and open the \"Nộp đề cương\" screen.\n"
                    + "2. Replace the input value with \"Hệ thống quản lý thư viện số tích hợp tìm kiếm ngữ nghĩa\" and click \"Gửi yêu cầu\".",
            expected = "1. The API POST /topic/change-title sends newName = \"Hệ thống quản lý thư viện số tích hợp tìm kiếm ngữ nghĩa\" and returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Gửi yêu cầu đổi tên đề tài thành công\".\n"
                    + "3. The database stores a new PENDING history record with old_name = \"Hệ thống quản lý thư viện số\" and new_name = \"Hệ thống quản lý thư viện số tích hợp tìm kiếm ngữ nghĩa\", preserves the official title \"Hệ thống quản lý thư viện số\" until supervisor approval, and stores a notification for supervisor \"GV999401\".\n"
                    + "4. The UI shows toast \"Gửi yêu cầu đổi tên đề tài thành công!\", displays badge \"Đang chờ GVHD duyệt tên đề tài\" and \"Tên hiện tại: Hệ thống quản lý thư viện số\", and disables the input and button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has approved official title \"Hệ thống quản lý thư viện số\" at STAGE_2_TOPIC_CONFIRMED and no PENDING title requests."
    )
    void ITC029_requestChangeTitle_validInput_savesPendingAndNotifiesSupervisor() throws Exception {
        String officialTitle = "Hệ thống quản lý thư viện số";
        String newTitle = "Hệ thống quản lý thư viện số tích hợp tìm kiếm ngữ nghĩa";
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, officialTitle, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, officialTitle, TopicTitleChangeStatus.APPROVED,
                mainSupervisor, LocalDateTime.now().minusHours(2));

        mockMvc.perform(post("/topic/change-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"" + newTitle + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi yêu cầu đổi tên đề tài thành công"));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(2);
        assertThat(histories.get(0).getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(histories.get(0).getOldName()).isEqualTo(officialTitle);
        assertThat(histories.get(0).getNewName()).isEqualTo(newTitle);

        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isEqualTo(officialTitle);

        List<Notification> notifs = notificationRepository.findNotifications(mainSupervisor.getAccount().getId(), null);
        assertThat(notifs).anyMatch(n -> n.getContent().contains("Nguyễn Thị Mai")
                && n.getContent().contains("đã gửi yêu cầu xin đổi tên đề tài"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC030",
            function = "Request Thesis Title Change",
            description = "Verify that submitting a title change identical to the current official title (ignoring case and outer whitespace) is blocked by client-side validation",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") who has approved official title \"Hệ thống quản lý thư viện số\", and open the \"Nộp đề cương\" screen.\n"
                    + "2. Enter \"  hệ thống quản lý thư viện số  \" into the input and click \"Gửi yêu cầu\".",
            expected = "1. No request is sent to POST /topic/change-title.\n"
                    + "2. The UI displays inline validation error \"Tên đề tài mới phải khác với tên hiện tại!\".\n"
                    + "3. The database retains only the 1 original APPROVED history record and creates no PENDING record.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has approved official title \"Hệ thống quản lý thư viện số\" at STAGE_2_TOPIC_CONFIRMED."
    )
    void ITC030_requestChangeTitle_unchangedTitle_rejectedWith400() throws Exception {
        String officialTitle = "Hệ thống quản lý thư viện số";
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, officialTitle, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, officialTitle, TopicTitleChangeStatus.APPROVED,
                mainSupervisor, LocalDateTime.now().minusHours(2));

        mockMvc.perform(post("/topic/change-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"  hệ thống quản lý thư viện số  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3058))
                .andExpect(jsonPath("$.message").value("Tên đề tài mới trùng với tên đề tài hiện tại"));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC031",
            function = "Request Thesis Title Change",
            description = "Verify that submitting a blank or over-500-character thesis title change is blocked by client-side validation without calling the API",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") who has approved official title \"Hệ thống quản lý thư viện số\", and open the \"Nộp đề cương\" screen.\n"
                    + "2. Clear the input to whitespace only (\"   \") and click \"Gửi yêu cầu\".\n"
                    + "3. Enter a 501-character title and click \"Gửi yêu cầu\".",
            expected = "1. No request is sent to POST /topic/change-title in either attempt.\n"
                    + "2. The UI displays inline error \"Vui lòng nhập tên đề tài!\" for the blank input and \"Tên đề tài không được vượt quá 500 ký tự!\" for the 501-character input.\n"
                    + "3. The database contains no new PENDING topic title history record.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has approved official title \"Hệ thống quản lý thư viện số\" at STAGE_2_TOPIC_CONFIRMED."
    )
    void ITC031_requestChangeTitle_blankOrOver500Chars_rejectedWith400() throws Exception {
        String officialTitle = "Hệ thống quản lý thư viện số";
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, officialTitle, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, officialTitle, TopicTitleChangeStatus.APPROVED,
                mainSupervisor, LocalDateTime.now().minusHours(2));

        mockMvc.perform(post("/topic/change-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Tên đề tài không được để trống"));

        String longTitle = "B".repeat(501);
        mockMvc.perform(post("/topic/change-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"" + longTitle + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3048))
                .andExpect(jsonPath("$.message").value("Tên đề tài không được vượt quá 500 ký tự"));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC032",
            function = "Request Thesis Title Change",
            description = "Verify that a student can submit a new thesis title change request after a previous title change request was rejected",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") whose previous title change request was rejected, and open the \"Nộp đề cương\" screen.\n"
                    + "2. Enter \"Hệ thống quản lý thư viện số đa nền tảng\" and click \"Gửi yêu cầu\".",
            expected = "1. The API POST /topic/change-title returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Gửi yêu cầu đổi tên đề tài thành công\".\n"
                    + "3. The database contains 3 topic title history records (1 APPROVED, 1 REJECTED, and 1 new PENDING with old_name = \"Hệ thống quản lý thư viện số\" and new_name = \"Hệ thống quản lý thư viện số đa nền tảng\").\n"
                    + "4. The UI shows toast \"Gửi yêu cầu đổi tên đề tài thành công!\", hides the rejection notice, displays badge \"Đang chờ GVHD duyệt tên đề tài\", and disables the input and button.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Nguyễn Thị Mai\" (\"9990000401\") has approved official title \"Hệ thống quản lý thư viện số\" and 1 REJECTED title change request (\"Tên đổi lần 1 bị từ chối\")."
    )
    void ITC032_requestChangeTitle_resubmitAfterRejectedChange_savesThirdRecord() throws Exception {
        String officialTitle = "Hệ thống quản lý thư viện số";
        String newChangeTitle = "Hệ thống quản lý thư viện số đa nền tảng";
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, officialTitle, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, officialTitle, TopicTitleChangeStatus.APPROVED,
                mainSupervisor, LocalDateTime.now().minusHours(3));
        saveHistory(topic, officialTitle, "Tên đổi lần 1 bị từ chối", TopicTitleChangeStatus.REJECTED,
                mainSupervisor, LocalDateTime.now().minusHours(1));

        mockMvc.perform(post("/topic/change-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"" + newChangeTitle + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi yêu cầu đổi tên đề tài thành công"));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(3);
        assertThat(histories.get(0).getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(histories.get(0).getOldName()).isEqualTo(officialTitle);
        assertThat(histories.get(0).getNewName()).isEqualTo(newChangeTitle);
        assertThat(histories.get(1).getStatus()).isEqualTo(TopicTitleChangeStatus.REJECTED);
        assertThat(histories.get(2).getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC033",
            function = "Request Thesis Title Change",
            description = "Verify that requesting a title change is blocked when another pending change request exists concurrently before clicking submit",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") who has approved official title \"Hệ thống quản lý thư viện số\", and open the \"Nộp đề cương\" screen.\n"
                    + "2. Concurrently in another session, submit a title change request so a PENDING record exists.\n"
                    + "3. Enter \"Tên đề tài đổi bị trùng phiên\" and click \"Gửi yêu cầu\".",
            expected = "1. The API POST /topic/change-title returns HTTP 409 with code = 3051.\n"
                    + "2. The response message is \"Đề tài đang có yêu cầu đổi tên chờ giảng viên hướng dẫn xác nhận\".\n"
                    + "3. The database retains only 1 PENDING change request and does not insert a duplicate.\n"
                    + "4. The UI displays error toast \"Đề tài đang có yêu cầu đổi tên chờ giảng viên hướng dẫn xác nhận\".",
            precondition = "1. Student \"Nguyễn Thị Mai\" (\"9990000401\") opens \"Nộp đề cương\" with official title \"Hệ thống quản lý thư viện số\" and no PENDING request, then concurrently submits a PENDING title change request before clicking submit."
    )
    void ITC033_requestChangeTitle_whenPendingExists_returns409() throws Exception {
        String officialTitle = "Hệ thống quản lý thư viện số";
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, officialTitle, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, officialTitle, TopicTitleChangeStatus.APPROVED,
                mainSupervisor, LocalDateTime.now().minusHours(2));
        saveHistory(topic, officialTitle, "Tên đề tài đổi gửi trước từ phiên khác", TopicTitleChangeStatus.PENDING,
                null, LocalDateTime.now().minusMinutes(5));

        mockMvc.perform(post("/topic/change-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"Tên đề tài đổi bị trùng phiên\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3051))
                .andExpect(jsonPath("$.message").value("Đề tài đang có yêu cầu đổi tên chờ giảng viên hướng dẫn xác nhận"));

        List<TopicTitleHistory> pendingList = topicTitleHistoryRepository
                .findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId()).stream()
                .filter(h -> h.getStatus() == TopicTitleChangeStatus.PENDING)
                .toList();
        assertThat(pendingList).hasSize(1);
        assertThat(pendingList.get(0).getNewName()).isEqualTo("Tên đề tài đổi gửi trước từ phiên khác");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC034",
            function = "Request Thesis Title Change",
            description = "Verify that requesting a title change is blocked when the deadline transitions to extended grading period before clicking submit",
            procedure = "1. Log in as a Student (\"Nguyễn Thị Mai\") who has approved official title \"Hệ thống quản lý thư viện số\", and open the \"Nộp đề cương\" screen while the deadline is open.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline transitions to EXTENDED status before clicking submit.\n"
                    + "3. Enter \"Tên đề tài đổi trong thời gian gia hạn chấm\" and click \"Gửi yêu cầu\".",
            expected = "1. The API POST /topic/change-title returns HTTP 403 with code = 3054.\n"
                    + "2. The response message is \"Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc\".\n"
                    + "3. The database contains no new PENDING history record and preserves official title \"Hệ thống quản lý thư viện số\".\n"
                    + "4. The UI displays error toast \"Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc\".",
            precondition = "1. Student \"Nguyễn Thị Mai\" (\"9990000401\") opens \"Nộp đề cương\" with official title \"Hệ thống quản lý thư viện số\" while the deadline is OPEN, and the deadline transitions to EXTENDED before clicking submit."
    )
    void ITC034_requestChangeTitle_whenDeadlineExtended_returns403() throws Exception {
        String officialTitle = "Hệ thống quản lý thư viện số";
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, officialTitle, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic, null, officialTitle, TopicTitleChangeStatus.APPROVED,
                mainSupervisor, LocalDateTime.now().minusHours(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(2));
        outlineDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(post("/topic/change-title")
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"Tên đề tài đổi trong thời gian gia hạn chấm\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3054))
                .andExpect(jsonPath("$.message").value("Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc"));

        List<TopicTitleHistory> histories = topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId());
        assertThat(histories).hasSize(1);
        assertThat(histories.get(0).getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
        assertThat(thesisTopicRepository.findByPublicId(topic.getPublicId()).orElseThrow().getName()).isEqualTo(officialTitle);
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-016 .. TC-SEC-019)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-016",
            scenario = "An unauthenticated user opens the Student outline screen directly and calls student topic title APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/student/outline\" directly on the Student portal and call GET /topic/my-title-history, POST /topic/confirm-title, and POST /topic/change-title",
            then = "GET /my-info, GET /topic/my-title-history, POST /topic/confirm-title, and POST /topic/change-title return HTTP 401 with code = 2000; the UI automatically redirects to \"/login\" and displays no topic title data"
    )
    void TC_SEC_016_unauthenticatedAccess_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/topic/my-title-history"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(post("/topic/confirm-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"Truy cập trái phép không token\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(post("/topic/change-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"Đổi tên trái phép không token\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-017",
            scenario = "A supervisor accesses the Student outline screen and calls student topic title APIs",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Supervisor account (without STUDENT role or VIEW_TOPIC, REGISTER_TOPIC, UPDATE_TOPIC authorities)",
            when = "Open \"/student/outline\" directly on the Student portal and call GET /topic/my-title-history, POST /topic/confirm-title, and POST /topic/change-title",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; all three APIs return HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\""
    )
    void TC_SEC_017_supervisorCallsStudentTopicApis_returns403() throws Exception {
        mockMvc.perform(get("/topic/my-title-history").cookie(mainSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(post("/topic/confirm-title")
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"GVHD gọi API sinh viên\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(post("/topic/change-title")
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"GVHD gọi API đổi tên sinh viên\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-018",
            scenario = "A Head of Major accesses the Student outline screen and calls student topic title APIs",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Head of Major account (without STUDENT role)",
            when = "Open \"/student/outline\" directly on the Student portal and call GET /topic/my-title-history, POST /topic/confirm-title, and POST /topic/change-title",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; all three APIs return HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\""
    )
    void TC_SEC_018_headOfMajorCallsStudentTopicApis_returns403() throws Exception {
        mockMvc.perform(get("/topic/my-title-history").cookie(headOfMajorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(post("/topic/confirm-title")
                        .cookie(headOfMajorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"TBM gọi API sinh viên\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(post("/topic/change-title")
                        .cookie(headOfMajorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"TBM gọi API đổi tên sinh viên\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-019",
            scenario = "A student session with a logged-out token accesses the outline screen and student topic title APIs",
            roleSession = "Student (STUDENT), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The student has logged out via POST /log-out so the token is invalidated, while the browser still sends the old access_token cookie",
            when = "Open \"/student/outline\" and call GET /topic/my-title-history, POST /topic/confirm-title, and POST /topic/change-title with the logged-out token",
            then = "GET /my-info, GET /topic/my-title-history, POST /topic/confirm-title, and POST /topic/change-title return HTTP 401 with code = 2000; the UI redirects to \"/login\", displays no topic title data, and no topic title history record is created in the database"
    )
    void TC_SEC_019_loggedOutStudentToken_returns401AndWritesNoHistory() throws Exception {
        ThesisTopic topic = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        String rawToken = authenticationService.createToken(student1.getAccount());
        Cookie loggedOutCookie = new Cookie("access_token", rawToken);

        mockMvc.perform(post("/log-out").cookie(loggedOutCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/my-info").cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/topic/my-title-history").cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(post("/topic/confirm-title")
                        .cookie(loggedOutCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"Gửi chốt tên bằng token đã đăng xuất\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(post("/topic/change-title")
                        .cookie(loggedOutCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newName\":\"Gửi đổi tên bằng token đã đăng xuất\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        assertThat(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId())).isEmpty();
    }
}
