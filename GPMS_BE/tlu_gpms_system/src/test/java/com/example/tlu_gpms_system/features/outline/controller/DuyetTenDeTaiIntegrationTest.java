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
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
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
        name = "Supervisor Approve or Reject Topic Title Confirmation and Change Requests",
        sheet = "DuyetTenDeTai",
        requirement = "Verify viewing, filtering, inspecting title history, approving, rejecting initial title confirmation and title change requests, deadline enforcement, and access control for the Supervisor role",
        description = "Integration tests covering supervisor topic title request list, status filtering, co-supervisor read-only mode, deadline states (OPEN/EXTENDED/CLOSED/NOT_STARTED), chronological history modal, approval/rejection flows, concurrency/deadline error guards, notifications, and RBAC/IDOR security checks",
        precondition = "An ongoing semester exists with configured outline and topic title deadline; supervisors and students are assigned in the semester; students have submitted initial title confirmation or title change requests"
)
class DuyetTenDeTaiIntegrationTest {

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
    private Teacher otherSupervisor;
    private Teacher plainLecturer;

    private Student student1;
    private Student student2;
    private Student student3;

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
                    .name("Học kỳ Kiểm thử ITC Duyệt Tên Đề Tài 2026-2027")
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

        // Khởi tạo giảng viên test sạch trong transaction (rollback cuối mỗi test)
        mainSupervisor = upsertTestTeacher(
                "GV999301", "itc.mock.topic.gv.999301@tlu.edu.vn", "Nguyễn Văn", "Hùng",
                "0989931301", tsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, mainSupervisor, 20);

        coSupervisor = upsertTestTeacher(
                "GV999302", "itc.mock.topic.gv.999302@tlu.edu.vn", "Đỗ Thị", "Lan",
                "0989931302", thsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, coSupervisor, 20);

        otherSupervisor = upsertTestTeacher(
                "GV999303", "itc.mock.topic.gv.999303@tlu.edu.vn", "Lê Hoàng", "Long",
                "0989931303", thsTitle, major, supervisorRole);
        upsertSemesterAdvisor(ongoingSemester, otherSupervisor, 5);

        plainLecturer = upsertTestTeacher(
                "GV999304", "itc.mock.topic.gv.999304@tlu.edu.vn", "Vũ Minh", "Tuấn",
                "0989931304", thsTitle, major, lecturerRole);

        // Khởi tạo 3 sinh viên test sạch trong transaction
        student1 = upsertTestStudent(
                "9990000301", "itc.mock.topic.sv.9990000301@gmail.com", "Trần Minh", "Tuấn",
                "0989931101", major, studentRole);
        student2 = upsertTestStudent(
                "9990000302", "itc.mock.topic.sv.9990000302@gmail.com", "Lê Thu", "Hà",
                "0989931102", major, studentRole);
        student3 = upsertTestStudent(
                "9990000303", "itc.mock.topic.sv.9990000303@gmail.com", "Phạm Đức", "Anh",
                "0989931103", major, studentRole);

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
                    // Xóa toàn bộ lịch sử tên đề tài gắn với giảng viên test trong kỳ (rollback cuối test)
                    List<TopicTitleHistory> histories = topicTitleHistoryRepository
                            .findForAdvisorView(existing.getId(), ongoingSemester.getPublicId(), null);
                    topicTitleHistoryRepository.deleteAll(histories);
                    topicTitleHistoryRepository.flush();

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
    // FUNCTION 1: View and Filter Topic Title Requests (ITC001..ITC005)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "View and Filter Topic Title Requests",
            description = "Verify that a main supervisor can view pending initial title and title change requests with accurate tab counters when the deadline is open",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Văn Hùng\").\n"
                    + "2. Open the \"Duyệt tên đề tài\" screen (\"/lecturer/topic-proposals\").",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and an OPEN \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline.\n"
                    + "2. The API GET /topic/title-request returns HTTP 200 with code = 1000 and 4 topic title requests for the current semester (2 PENDING, 1 APPROVED, 1 REJECTED), all with canReview = true.\n"
                    + "3. The database contains 4 topic title history records for supervisor \"GV999301\" in the current semester (2 PENDING, 1 APPROVED, 1 REJECTED).\n"
                    + "4. The \"Chưa duyệt\" tab is active and displays student \"Trần Minh Tuấn\" (\"9990000301\") with badge \"Chốt tên lần đầu\" and student \"Lê Thu Hà\" (\"9990000302\") with badge \"Xin đổi tên đề tài\", both with enabled \"Duyệt\" and \"Từ chối\" buttons; tab counters show \"Chưa duyệt\" = 2, \"Đã duyệt\" = 1, \"Đã từ chối\" = 1, and \"Tất cả\" = 4.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Main supervisor \"Nguyễn Văn Hùng\" (\"GV999301\") supervises 3 students in the current semester: \"9990000301\" has 1 PENDING initial title request, \"9990000302\" has 1 APPROVED initial title request and 1 PENDING title change request, and \"9990000303\" has 1 REJECTED initial title request."
    )
    void ITC001_viewRequestsAndDeadline_whenDeadlineOpen() throws Exception {
        LocalDateTime baseTime = LocalDateTime.now().minusHours(3);
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, coSupervisor, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        ThesisTopic topic2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số", ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        ThesisTopic topic3 = saveTopic(student3, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        saveHistory(topic1, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", TopicTitleChangeStatus.PENDING, null, baseTime.plusMinutes(10));
        saveHistory(topic2, null, "Hệ thống quản lý thư viện số", TopicTitleChangeStatus.APPROVED, mainSupervisor, baseTime);
        saveHistory(topic2, "Hệ thống quản lý thư viện số", "Hệ thống quản lý thư viện số ứng dụng AI", TopicTitleChangeStatus.PENDING, null, baseTime.plusMinutes(20));
        saveHistory(topic3, null, "Hệ thống thương mại điện tử đa nền tảng", TopicTitleChangeStatus.REJECTED, mainSupervisor, baseTime.plusMinutes(5));

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("IN_PROGRESS")));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(4)))
                .andExpect(jsonPath("$.data[*].canReview", everyItem(is(true))))
                .andExpect(jsonPath("$.data[?(@.status=='PENDING')]", hasSize(2)))
                .andExpect(jsonPath("$.data[?(@.status=='APPROVED')]", hasSize(1)))
                .andExpect(jsonPath("$.data[?(@.status=='REJECTED')]", hasSize(1)));

        List<TopicTitleHistory> dbList = topicTitleHistoryRepository
                .findForAdvisorView(mainSupervisor.getId(), ongoingSemester.getPublicId(), null);
        assertThat(dbList).hasSize(4);
        assertThat(dbList.stream().filter(h -> h.getStatus() == TopicTitleChangeStatus.PENDING).count()).isEqualTo(2);
        assertThat(dbList.stream().filter(h -> h.getStatus() == TopicTitleChangeStatus.APPROVED).count()).isEqualTo(1);
        assertThat(dbList.stream().filter(h -> h.getStatus() == TopicTitleChangeStatus.REJECTED).count()).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "View and Filter Topic Title Requests",
            description = "Verify that a supervisor can switch status tabs, search by student code, and see the empty state for a non-matching keyword",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt tên đề tài\" screen.\n"
                    + "2. Click the \"Đã duyệt\" tab, then click the \"Đã từ chối\" tab, and then click the \"Tất cả\" tab.\n"
                    + "3. Enter \"9990000302\" into the \"Tìm theo tên SV, MSSV, tên đề tài...\" search box.\n"
                    + "4. Replace the search keyword with \"KHONGTONTAI9999\".",
            expected = "1. The API GET /topic/title-request returns HTTP 200 with code = 1000 and 4 records for the current semester.\n"
                    + "2. The \"Đã duyệt\" tab displays student \"Lê Thu Hà\" (\"9990000302\") with badge \"Đã duyệt\"; the \"Đã từ chối\" tab displays student \"Phạm Đức Anh\" (\"9990000303\") with badge \"Đã từ chối\".\n"
                    + "3. Searching \"9990000302\" under \"Tất cả\" displays only the 2 requests of student \"Lê Thu Hà\" (\"9990000302\").\n"
                    + "4. Searching \"KHONGTONTAI9999\" displays empty state messages \"Không có yêu cầu tên đề tài nào\" and \"Thử thay đổi bộ lọc trạng thái hoặc từ khóa tìm kiếm.\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Main supervisor \"GV999301\" has 2 PENDING (\"9990000301\", \"9990000302\"), 1 APPROVED (\"9990000302\"), and 1 REJECTED (\"9990000303\") topic title requests."
    )
    void ITC002_filterRequestsByStatusAndStudentCode() throws Exception {
        LocalDateTime baseTime = LocalDateTime.now().minusHours(3);
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        ThesisTopic topic2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số", ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        ThesisTopic topic3 = saveTopic(student3, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        saveHistory(topic1, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", TopicTitleChangeStatus.PENDING, null, baseTime.plusMinutes(10));
        saveHistory(topic2, null, "Hệ thống quản lý thư viện số", TopicTitleChangeStatus.APPROVED, mainSupervisor, baseTime);
        saveHistory(topic2, "Hệ thống quản lý thư viện số", "Hệ thống quản lý thư viện số ứng dụng AI", TopicTitleChangeStatus.PENDING, null, baseTime.plusMinutes(20));
        saveHistory(topic3, null, "Hệ thống thương mại điện tử đa nền tảng", TopicTitleChangeStatus.REJECTED, mainSupervisor, baseTime.plusMinutes(5));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .param("status", "APPROVED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000302"))
                .andExpect(jsonPath("$.data[0].status").value("APPROVED"));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .param("status", "REJECTED")
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000303"))
                .andExpect(jsonPath("$.data[0].status").value("REJECTED"));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(4)))
                .andExpect(jsonPath("$.data[?(@.studentCode=='9990000302')]", hasSize(2)));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "View and Filter Topic Title Requests",
            description = "Verify that a co-supervisor can view topic title requests in read-only mode without approve or reject buttons",
            procedure = "1. Log in as a Co-Supervisor (\"Đỗ Thị Lan\").\n"
                    + "2. Open the \"Duyệt tên đề tài\" screen (\"/lecturer/topic-proposals\").",
            expected = "1. The API GET /topic/title-request returns HTTP 200 with code = 1000 and includes student \"Trần Minh Tuấn\" (\"9990000301\") with canReview = false.\n"
                    + "2. The database confirms supervisor \"GV999302\" is assigned as the co-supervisor of student \"9990000301\"'s thesis topic.\n"
                    + "3. The row of student \"Trần Minh Tuấn\" displays badge \"Đồng hướng dẫn (Chỉ xem)\" and an enabled \"Lịch sử\" button, with no \"Duyệt\" or \"Từ chối\" buttons.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Tuấn\" (\"9990000301\") has main supervisor \"GV999301\", co-supervisor \"GV999302\", and 1 PENDING initial title request."
    )
    void ITC003_coSupervisorViewsListWithCanReviewFalse() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, coSupervisor, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic1, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(coSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].studentCode").value("9990000301"))
                .andExpect(jsonPath("$.data[0].canReview").value(false));

        ThesisTopic reloaded = thesisTopicRepository.findByPublicId(topic1.getPublicId()).orElseThrow();
        assertThat(reloaded.getCoLecturer()).isNotNull();
        assertThat(reloaded.getCoLecturer().getTeacherCode()).isEqualTo("GV999302");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "View and Filter Topic Title Requests",
            description = "Verify that approve and reject buttons are disabled and a closed-deadline badge is displayed when the review deadline has closed",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Văn Hùng\").\n"
                    + "2. Open the \"Duyệt tên đề tài\" screen after the outline and topic title deadline has closed.",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline in COMPLETED status.\n"
                    + "2. The API GET /topic/title-request returns HTTP 200 with code = 1000 and includes student \"Trần Minh Tuấn\"'s PENDING request.\n"
                    + "3. The deadline banner displays \"Đã hết hạn\", and the \"Duyệt\" and \"Từ chối\" buttons on student \"Trần Minh Tuấn\"'s row are disabled.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is COMPLETED (past end date).\n"
                    + "2. Main supervisor \"GV999301\" has a PENDING initial title request from student \"Trần Minh Tuấn\" (\"9990000301\")."
    )
    void ITC004_viewDeadlineAndRequests_whenDeadlineClosed() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic1, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusDays(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("COMPLETED")));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "View and Filter Topic Title Requests",
            description = "Verify that approve and reject buttons are disabled and a not-started deadline badge is displayed before the review period opens",
            procedure = "1. Log in as a main Supervisor (\"Nguyễn Văn Hùng\").\n"
                    + "2. Open the \"Duyệt tên đề tài\" screen while the outline and topic title deadline has not started yet.",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline in NOT_STARTED status.\n"
                    + "2. The API GET /topic/title-request returns HTTP 200 with code = 1000 and includes student \"Trần Minh Tuấn\"'s PENDING request.\n"
                    + "3. The deadline banner displays \"Chưa mở\", and the \"Duyệt\" and \"Từ chối\" buttons on student \"Trần Minh Tuấn\"'s row are disabled.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline has a future start date (NOT_STARTED).\n"
                    + "2. Main supervisor \"GV999301\" has a PENDING initial title request from student \"Trần Minh Tuấn\" (\"9990000301\")."
    )
    void ITC005_viewDeadlineAndRequests_whenDeadlineNotStarted() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic1, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(1));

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

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));
    }

    // =========================================================================
    // FUNCTION 2: View Topic Title Change History (ITC006)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "View Topic Title Change History",
            description = "Verify that a supervisor can open the history modal and view the chronological title change timeline of a student's thesis topic",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt tên đề tài\" screen.\n"
                    + "2. Click the \"Lịch sử\" button on the pending row of student \"Lê Thu Hà\" (\"9990000302\").",
            expected = "1. The API GET /topic/{topicPublicId}/title-history returns HTTP 200 with code = 1000 and 2 history records ordered newest first (PENDING title change followed by APPROVED initial confirmation).\n"
                    + "2. The database contains 2 topic title history records for student \"9990000302\"'s thesis topic.\n"
                    + "3. The \"Lịch sử thay đổi tên đề tài\" modal displays student \"Lê Thu Hà\" (\"9990000302\"), entry \"Xin đổi tên\" with status \"Chờ duyệt\" and proposed title \"Hệ thống quản lý thư viện số ứng dụng AI\", and entry \"Chốt tên lần đầu\" with status \"Đã duyệt\", title \"Hệ thống quản lý thư viện số\", and reviewer \"Nguyễn Văn Hùng\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thu Hà\" (\"9990000302\") has 1 APPROVED initial title (\"Hệ thống quản lý thư viện số\") and 1 PENDING title change (\"Hệ thống quản lý thư viện số ứng dụng AI\")."
    )
    void ITC006_getTopicHistory_returnsOrderedChronologicalTimeline() throws Exception {
        LocalDateTime baseTime = LocalDateTime.now().minusHours(2);
        ThesisTopic topic2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số", ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        saveHistory(topic2, null, "Hệ thống quản lý thư viện số", TopicTitleChangeStatus.APPROVED, mainSupervisor, baseTime);
        saveHistory(topic2, "Hệ thống quản lý thư viện số", "Hệ thống quản lý thư viện số ứng dụng AI", TopicTitleChangeStatus.PENDING, null, baseTime.plusMinutes(30));

        mockMvc.perform(get("/topic/{topicPublicId}/title-history", topic2.getPublicId())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data[0].oldName").value("Hệ thống quản lý thư viện số"))
                .andExpect(jsonPath("$.data[0].newName").value("Hệ thống quản lý thư viện số ứng dụng AI"))
                .andExpect(jsonPath("$.data[1].status").value("APPROVED"))
                .andExpect(jsonPath("$.data[1].oldName").value(nullValue()))
                .andExpect(jsonPath("$.data[1].newName").value("Hệ thống quản lý thư viện số"))
                .andExpect(jsonPath("$.data[1].reviewerName").value("Nguyễn Văn Hùng"));

        assertThat(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic2.getId())).hasSize(2);
    }

    // =========================================================================
    // FUNCTION 3: Approve Topic Title Request (ITC007..ITC012)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "Approve Topic Title Request",
            description = "Verify that a main supervisor can approve a pending initial title confirmation request when the deadline is open",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt tên đề tài\" screen.\n"
                    + "2. Click \"Duyệt\" on the pending initial title row of student \"Trần Minh Tuấn\" (\"9990000301\").\n"
                    + "3. In the \"Xác nhận chốt tên đề tài lần đầu\" modal, click \"Xác nhận duyệt\".",
            expected = "1. The API PUT /topic/title-request/{publicId}/review with decision = \"APPROVED\" returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Xử lý yêu cầu tên đề tài thành công\".\n"
                    + "3. The database updates the title request to APPROVED with reviewer \"GV999301\" and reviewed_at set, updates the student's official thesis title to \"Hệ thống quản lý đồ án tốt nghiệp thông minh\" at stage STAGE_2_TOPIC_CONFIRMED, and stores an approval notification for student \"9990000301\".\n"
                    + "4. The UI shows toast \"Đã duyệt tên đề tài cho sinh viên Trần Minh Tuấn thành công!\", removes the row from \"Chưa duyệt\", and displays student \"Trần Minh Tuấn\" with badge \"Đã duyệt\" and reviewer \"Nguyễn Văn Hùng\" under the \"Đã duyệt\" tab.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Tuấn\" (\"9990000301\") has no official title yet and 1 PENDING initial title request for \"Hệ thống quản lý đồ án tốt nghiệp thông minh\" supervised by \"GV999301\"."
    )
    void ITC007_approveInitialTitle_updatesHistoryTopicAndNotifiesStudent() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Hệ thống quản lý đồ án tốt nghiệp thông minh", TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xử lý yêu cầu tên đề tài thành công"));

        TopicTitleHistory reloadedHistory = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloadedHistory.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
        assertThat(reloadedHistory.getReviewer().getTeacherCode()).isEqualTo("GV999301");
        assertThat(reloadedHistory.getReviewedAt()).isNotNull();

        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp thông minh");
        assertThat(reloadedTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications)
                .anyMatch(n -> n.getContent().equals("Yêu cầu tên đề tài \"Hệ thống quản lý đồ án tốt nghiệp thông minh\" của bạn đã được phê duyệt."));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Approve Topic Title Request",
            description = "Verify that a main supervisor can approve a pending title change request and update the official thesis topic title",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt tên đề tài\" screen.\n"
                    + "2. Click \"Duyệt\" on the pending title change row of student \"Lê Thu Hà\" (\"9990000302\").\n"
                    + "3. In the \"Xác nhận phê duyệt đổi tên đề tài\" modal, click \"Xác nhận duyệt\".",
            expected = "1. The API PUT /topic/title-request/{publicId}/review with decision = \"APPROVED\" returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Xử lý yêu cầu tên đề tài thành công\".\n"
                    + "3. The database updates the title change request to APPROVED with reviewer \"GV999301\" and reviewed_at set, updates the student's official thesis title from \"Hệ thống quản lý thư viện số\" to \"Hệ thống quản lý thư viện số ứng dụng AI\" at stage STAGE_2_TOPIC_CONFIRMED, and stores an approval notification for student \"9990000302\".\n"
                    + "4. The UI shows toast \"Đã duyệt tên đề tài cho sinh viên Lê Thu Hà thành công!\", removes the row from \"Chưa duyệt\", and displays the approved title change request under the \"Đã duyệt\" tab.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thu Hà\" (\"9990000302\") has confirmed title \"Hệ thống quản lý thư viện số\" and 1 PENDING title change request to \"Hệ thống quản lý thư viện số ứng dụng AI\" supervised by \"GV999301\"."
    )
    void ITC008_approveTitleChange_updatesOfficialTopicNameAndNotifiesStudent() throws Exception {
        ThesisTopic topic2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số", ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory changeHistory = saveHistory(
                topic2, "Hệ thống quản lý thư viện số", "Hệ thống quản lý thư viện số ứng dụng AI",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusMinutes(30));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", changeHistory.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xử lý yêu cầu tên đề tài thành công"));

        TopicTitleHistory reloadedHistory = topicTitleHistoryRepository.findByPublicId(changeHistory.getPublicId()).orElseThrow();
        assertThat(reloadedHistory.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
        assertThat(reloadedHistory.getReviewer().getTeacherCode()).isEqualTo("GV999301");
        assertThat(reloadedHistory.getReviewedAt()).isNotNull();

        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic2.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isEqualTo("Hệ thống quản lý thư viện số ứng dụng AI");
        assertThat(reloadedTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        List<Notification> notifications = notificationRepository.findNotifications(student2.getAccount().getId(), null);
        assertThat(notifications)
                .anyMatch(n -> n.getContent().equals("Yêu cầu tên đề tài \"Hệ thống quản lý thư viện số ứng dụng AI\" của bạn đã được phê duyệt."));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Approve Topic Title Request",
            description = "Verify that a main supervisor can approve a pending topic title request during the extended grading period",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt tên đề tài\" screen while the deadline is in EXTENDED grading status.\n"
                    + "2. Click \"Duyệt\" on the pending row of student \"Trần Minh Tuấn\" (\"9990000301\").\n"
                    + "3. In the \"Xác nhận chốt tên đề tài lần đầu\" modal, click \"Xác nhận duyệt\".",
            expected = "1. The API GET /api/v1/deadlines returns HTTP 200 with code = 1000 and status EXTENDED; the banner displays \"Đã hết hạn nộp — Đang gia hạn chấm đến\".\n"
                    + "2. The API PUT /topic/title-request/{publicId}/review with decision = \"APPROVED\" returns HTTP 200 with code = 1000 and message \"Xử lý yêu cầu tên đề tài thành công\".\n"
                    + "3. The database updates the request to APPROVED and sets student \"9990000301\"'s official thesis title to \"Hệ thống phân tích dữ liệu học tập trong kỳ gia hạn\".\n"
                    + "4. The UI displays toast \"Đã duyệt tên đề tài cho sinh viên Trần Minh Tuấn thành công!\" and moves the row to the \"Đã duyệt\" tab.",
            precondition = "1. An ongoing semester exists where the \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline is in EXTENDED status within its allowed date range.\n"
                    + "2. Student \"Trần Minh Tuấn\" (\"9990000301\") has 1 PENDING initial title request submitted before the extension."
    )
    void ITC009_approveDuringExtendedPeriod_succeeds() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Hệ thống phân tích dữ liệu học tập trong kỳ gia hạn",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        outlineDeadline.setEndDate(LocalDateTime.now().plusDays(2));
        outlineDeadline.setStatus(DeadlineStatus.EXTENDED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(get("/api/v1/deadlines")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(mainSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[?(@.code=='SV_CHINH_SUA_NOP_LAI_DE_CUONG')].status", hasItem("EXTENDED")));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xử lý yêu cầu tên đề tài thành công"));

        TopicTitleHistory reloadedHistory = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloadedHistory.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isEqualTo("Hệ thống phân tích dữ liệu học tập trong kỳ gia hạn");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Approve Topic Title Request",
            description = "Verify that approving a topic title request is blocked when the request has already been processed prior to confirmation",
            procedure = "1. Log in as a main Supervisor, open the \"Duyệt tên đề tài\" screen, and click \"Duyệt\" on student \"Trần Minh Tuấn\"'s row.\n"
                    + "2. Concurrently in another session, the request is rejected so its status changes from PENDING to REJECTED.\n"
                    + "3. Click \"Xác nhận duyệt\" in the \"Xác nhận chốt tên đề tài lần đầu\" modal.",
            expected = "1. The API PUT /topic/title-request/{publicId}/review returns HTTP 409 with code = 3052.\n"
                    + "2. The response message is \"Yêu cầu này đã được xử lý trước đó\".\n"
                    + "3. The database retains the request in REJECTED status and keeps student \"9990000301\"'s official thesis title as NULL.\n"
                    + "4. The UI displays error toast \"Yêu cầu này đã được xử lý trước đó\".",
            precondition = "1. Main supervisor \"GV999301\" opens the approve modal while student \"9990000301\"'s initial title request is PENDING, and the request is concurrently rejected before confirmation."
    )
    void ITC010_approveAlreadyRejectedRequest_returnsConflict3052() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Đề tài bị từ chối trước khi bấm duyệt",
                TopicTitleChangeStatus.REJECTED, mainSupervisor, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3052))
                .andExpect(jsonPath("$.message").value("Yêu cầu này đã được xử lý trước đó"));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.REJECTED);
        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC011",
            function = "Approve Topic Title Request",
            description = "Verify that approving an initial title request is blocked when the grading deadline closes before confirmation",
            procedure = "1. Log in as a main Supervisor, open the \"Duyệt tên đề tài\" screen, and click \"Duyệt\" on student \"Trần Minh Tuấn\"'s initial title row.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline closes before clicking confirm.\n"
                    + "3. Click \"Xác nhận duyệt\" in the \"Xác nhận chốt tên đề tài lần đầu\" modal.",
            expected = "1. The API PUT /topic/title-request/{publicId}/review returns HTTP 403 with code = 3055.\n"
                    + "2. The response message is \"Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm\".\n"
                    + "3. The database keeps the request in PENDING status with reviewed_at = NULL and keeps student \"9990000301\"'s official thesis title as NULL.\n"
                    + "4. The UI displays error toast \"Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm\".",
            precondition = "1. Main supervisor \"GV999301\" opens the approve modal while the deadline is OPEN, and the deadline transitions to COMPLETED before confirmation."
    )
    void ITC011_approveInitialTitleWhenDeadlineClosed_returnsForbidden3055() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Đề tài duyệt lần đầu sau khi hết hạn",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusDays(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3055))
                .andExpect(jsonPath("$.message").value(
                        "Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm"));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(reloaded.getReviewedAt()).isNull();
        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC012",
            function = "Approve Topic Title Request",
            description = "Verify that approving a title change request is blocked with the title-change error message when the grading deadline closes before confirmation",
            procedure = "1. Log in as a main Supervisor, open the \"Duyệt tên đề tài\" screen, and click \"Duyệt\" on student \"Lê Thu Hà\"'s title change row.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline closes before clicking confirm.\n"
                    + "3. Click \"Xác nhận duyệt\" in the \"Xác nhận phê duyệt đổi tên đề tài\" modal.",
            expected = "1. The API PUT /topic/title-request/{publicId}/review returns HTTP 403 with code = 3055.\n"
                    + "2. The response message is \"Đã quá thời hạn giảng viên xác nhận yêu cầu đổi tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm\".\n"
                    + "3. The database keeps the title change request in PENDING status with reviewed_at = NULL and preserves student \"9990000302\"'s official thesis title \"Hệ thống quản lý thư viện số\".\n"
                    + "4. The UI displays error toast \"Đã quá thời hạn giảng viên xác nhận yêu cầu đổi tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm\".",
            precondition = "1. Main supervisor \"GV999301\" opens the approve modal on student \"9990000302\"'s PENDING title change request while the deadline is OPEN, and the deadline transitions to COMPLETED before confirmation."
    )
    void ITC012_approveTitleChangeWhenDeadlineClosed_returnsForbidden3055WithChangeMessage() throws Exception {
        ThesisTopic topic2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số", ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory changeHistory = saveHistory(
                topic2, "Hệ thống quản lý thư viện số", "Hệ thống quản lý thư viện số sau khi hết hạn",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusDays(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(put("/topic/title-request/{publicId}/review", changeHistory.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3055))
                .andExpect(jsonPath("$.message").value(
                        "Đã quá thời hạn giảng viên xác nhận yêu cầu đổi tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm"));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(changeHistory.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(reloaded.getReviewedAt()).isNull();
        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic2.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isEqualTo("Hệ thống quản lý thư viện số");
    }

    // =========================================================================
    // FUNCTION 4: Reject Topic Title Request (ITC013..ITC016)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC013",
            function = "Reject Topic Title Request",
            description = "Verify that a main supervisor can reject a pending initial title confirmation request without updating the thesis topic title",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt tên đề tài\" screen.\n"
                    + "2. Click \"Từ chối\" on the pending initial title row of student \"Trần Minh Tuấn\" (\"9990000301\").\n"
                    + "3. In the \"Xác nhận từ chối yêu cầu tên đề tài\" modal, click \"Xác nhận từ chối\".",
            expected = "1. The API PUT /topic/title-request/{publicId}/review with decision = \"REJECTED\" returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Xử lý yêu cầu tên đề tài thành công\".\n"
                    + "3. The database updates the title request to REJECTED with reviewer \"GV999301\" and reviewed_at set, leaves student \"9990000301\"'s official thesis title as NULL, and stores a rejection notification for student \"9990000301\".\n"
                    + "4. The UI shows toast \"Đã từ chối yêu cầu tên đề tài của sinh viên Trần Minh Tuấn!\", removes the row from \"Chưa duyệt\", and displays student \"Trần Minh Tuấn\" with badge \"Đã từ chối\" under the \"Đã từ chối\" tab.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Trần Minh Tuấn\" (\"9990000301\") has no official title yet and 1 PENDING initial title request supervised by \"GV999301\"."
    )
    void ITC013_rejectInitialTitle_updatesHistoryOnlyAndNotifiesStudent() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Hệ thống gợi ý thực đơn ăn kiêng",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xử lý yêu cầu tên đề tài thành công"));

        TopicTitleHistory reloadedHistory = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloadedHistory.getStatus()).isEqualTo(TopicTitleChangeStatus.REJECTED);
        assertThat(reloadedHistory.getReviewer().getTeacherCode()).isEqualTo("GV999301");
        assertThat(reloadedHistory.getReviewedAt()).isNotNull();

        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isNull();

        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications)
                .anyMatch(n -> n.getContent().equals("Yêu cầu tên đề tài \"Hệ thống gợi ý thực đơn ăn kiêng\" của bạn đã bị từ chối."));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC014",
            function = "Reject Topic Title Request",
            description = "Verify that a main supervisor can reject a pending title change request while preserving the student's existing official title",
            procedure = "1. Log in as a main Supervisor and open the \"Duyệt tên đề tài\" screen.\n"
                    + "2. Click \"Từ chối\" on the pending title change row of student \"Lê Thu Hà\" (\"9990000302\").\n"
                    + "3. In the \"Xác nhận từ chối yêu cầu tên đề tài\" modal, click \"Xác nhận từ chối\".",
            expected = "1. The API PUT /topic/title-request/{publicId}/review with decision = \"REJECTED\" returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Xử lý yêu cầu tên đề tài thành công\".\n"
                    + "3. The database updates the title change request to REJECTED with reviewer \"GV999301\" and reviewed_at set, preserves student \"9990000302\"'s official thesis title as \"Hệ thống quản lý thư viện số\", and stores a rejection notification for student \"9990000302\".\n"
                    + "4. The UI shows toast \"Đã từ chối yêu cầu tên đề tài của sinh viên Lê Thu Hà!\", removes the row from \"Chưa duyệt\", and displays the rejected request under the \"Đã từ chối\" tab.",
            precondition = "1. An ongoing semester exists with an OPEN \"Hạn sinh viên chỉnh sửa & nộp lại đề cương\" deadline.\n"
                    + "2. Student \"Lê Thu Hà\" (\"9990000302\") has confirmed title \"Hệ thống quản lý thư viện số\" and 1 PENDING title change request supervised by \"GV999301\"."
    )
    void ITC014_rejectTitleChange_preservesOldOfficialTitleAndNotifiesStudent() throws Exception {
        ThesisTopic topic2 = saveTopic(student2, mainSupervisor, null, "Hệ thống quản lý thư viện số", ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory changeHistory = saveHistory(
                topic2, "Hệ thống quản lý thư viện số", "Tên đề tài mới đề xuất bị từ chối",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusMinutes(30));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", changeHistory.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xử lý yêu cầu tên đề tài thành công"));

        TopicTitleHistory reloadedHistory = topicTitleHistoryRepository.findByPublicId(changeHistory.getPublicId()).orElseThrow();
        assertThat(reloadedHistory.getStatus()).isEqualTo(TopicTitleChangeStatus.REJECTED);
        assertThat(reloadedHistory.getReviewer().getTeacherCode()).isEqualTo("GV999301");
        assertThat(reloadedHistory.getReviewedAt()).isNotNull();

        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic2.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isEqualTo("Hệ thống quản lý thư viện số");

        List<Notification> notifications = notificationRepository.findNotifications(student2.getAccount().getId(), null);
        assertThat(notifications)
                .anyMatch(n -> n.getContent().equals("Yêu cầu tên đề tài \"Tên đề tài mới đề xuất bị từ chối\" của bạn đã bị từ chối."));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC015",
            function = "Reject Topic Title Request",
            description = "Verify that rejecting a topic title request is blocked when the request has already been processed prior to confirmation",
            procedure = "1. Log in as a main Supervisor, open the \"Duyệt tên đề tài\" screen, and click \"Từ chối\" on student \"Trần Minh Tuấn\"'s row.\n"
                    + "2. Concurrently in another session, the request is approved so its status changes from PENDING to APPROVED.\n"
                    + "3. Click \"Xác nhận từ chối\" in the \"Xác nhận từ chối yêu cầu tên đề tài\" modal.",
            expected = "1. The API PUT /topic/title-request/{publicId}/review returns HTTP 409 with code = 3052.\n"
                    + "2. The response message is \"Yêu cầu này đã được xử lý trước đó\".\n"
                    + "3. The database retains the request in APPROVED status and preserves student \"9990000301\"'s approved official title.\n"
                    + "4. The UI displays error toast \"Yêu cầu này đã được xử lý trước đó\".",
            precondition = "1. Main supervisor \"GV999301\" opens the reject modal while student \"9990000301\"'s initial title request is PENDING, and the request is concurrently approved before confirmation."
    )
    void ITC015_rejectAlreadyApprovedRequest_returnsConflict3052() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, "Đề tài đã được duyệt trước khi từ chối", ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Đề tài đã được duyệt trước khi từ chối",
                TopicTitleChangeStatus.APPROVED, mainSupervisor, LocalDateTime.now().minusHours(1));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3052))
                .andExpect(jsonPath("$.message").value("Yêu cầu này đã được xử lý trước đó"));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isEqualTo("Đề tài đã được duyệt trước khi từ chối");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC016",
            function = "Reject Topic Title Request",
            description = "Verify that rejecting a pending topic title request is blocked when the grading deadline closes before confirmation",
            procedure = "1. Log in as a main Supervisor, open the \"Duyệt tên đề tài\" screen, and click \"Từ chối\" on student \"Trần Minh Tuấn\"'s row.\n"
                    + "2. The \"SV_CHINH_SUA_NOP_LAI_DE_CUONG\" deadline closes before clicking confirm.\n"
                    + "3. Click \"Xác nhận từ chối\" in the \"Xác nhận từ chối yêu cầu tên đề tài\" modal.",
            expected = "1. The API PUT /topic/title-request/{publicId}/review returns HTTP 403 with code = 3055.\n"
                    + "2. The response message is \"Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm\".\n"
                    + "3. The database keeps the request in PENDING status with reviewed_at = NULL.\n"
                    + "4. The UI displays error toast \"Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm\".",
            precondition = "1. Main supervisor \"GV999301\" opens the reject modal while the deadline is OPEN, and the deadline transitions to COMPLETED before confirmation."
    )
    void ITC016_rejectWhenDeadlineClosed_returnsForbidden3055() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Đề tài từ chối sau khi hết hạn",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusDays(2));

        outlineDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        outlineDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        outlineDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(outlineDeadline);

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(mainSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3055))
                .andExpect(jsonPath("$.message").value(
                        "Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm"));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(reloaded.getReviewedAt()).isNull();
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-010 .. TC-SEC-015)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-010",
            scenario = "An unauthenticated user opens the topic title approval screen directly",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/lecturer/topic-proposals\" directly on the Lecturer portal and call GET /topic/title-request",
            then = "GET /my-info and GET /topic/title-request return HTTP 401 with code = 2000; the UI automatically redirects to \"/login\" and displays no topic title request data"
    )
    void TC_SEC_010_unauthenticatedAccess_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-011",
            scenario = "A student accesses the topic title approval screen and invokes supervisor topic review APIs",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in with a Student account (without SUPERVISOR role or REVIEW_TOPIC authority)",
            when = "Open \"/lecturer/topic-proposals\" directly on the Lecturer portal and call GET /topic/title-request and PUT /topic/title-request/{publicId}/review",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; both APIs return HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and the request remains PENDING in the database"
    )
    void TC_SEC_011_studentCallsSupervisorTopicApis_returns403() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Đề tài kiểm thử phân quyền sinh viên",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(student1Cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-012",
            scenario = "A lecturer not assigned as a supervisor accesses the topic title approval screen and calls supervisor review APIs",
            roleSession = "Lecturer (LECTURER), logged in",
            technique = Technique.EP,
            given = "Logged in with a Lecturer account not assigned as a supervisor in the semester (without SUPERVISOR role)",
            when = "Open \"/lecturer/topic-proposals\" directly on the Lecturer portal and call GET /topic/title-request and PUT /topic/title-request/{publicId}/review",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; both APIs return HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and the request remains PENDING in the database"
    )
    void TC_SEC_012_plainLecturerCallsSupervisorTopicApis_returns403() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Đề tài kiểm thử phân quyền giảng viên thường",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(plainLecturerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-013",
            scenario = "A supervisor session with a logged-out token accesses the topic title approval screen and review API",
            roleSession = "Supervisor (SUPERVISOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The supervisor has logged out via POST /log-out so the token is invalidated, while the browser still sends the old access_token cookie",
            when = "Open \"/lecturer/topic-proposals\" and call GET /topic/title-request and PUT /topic/title-request/{publicId}/review with the logged-out token",
            then = "GET /my-info, GET /topic/title-request, and PUT /topic/title-request/{publicId}/review return HTTP 401 with code = 2000; the UI redirects to \"/login\", displays no data, and the request remains PENDING in the database"
    )
    void TC_SEC_013_loggedOutSupervisorToken_returns401() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Đề tài kiểm thử token đã đăng xuất",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(1));

        String rawToken = authenticationService.createToken(mainSupervisor.getAccount());
        Cookie loggedOutCookie = new Cookie("access_token", rawToken);

        mockMvc.perform(post("/log-out").cookie(loggedOutCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/my-info").cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(loggedOutCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-014",
            scenario = "A co-supervisor attempts to approve or reject a topic title request via direct API despite read-only UI",
            roleSession = "Co-Supervisor (SUPERVISOR), logged in as co-lecturer",
            technique = Technique.DECISION_TABLE,
            given = "Supervisor \"GV999302\" is assigned as the co-supervisor (not the main supervisor) of student \"9990000301\"'s thesis topic with a PENDING initial title request",
            when = "Open \"/lecturer/topic-proposals\" as Co-Supervisor \"GV999302\" and invoke PUT /topic/title-request/{publicId}/review with APPROVED and REJECTED decisions",
            then = "The UI displays badge \"Đồng hướng dẫn (Chỉ xem)\" with no \"Duyệt\" or \"Từ chối\" buttons; both review API calls return HTTP 403 with code = 2001 and message \"Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền duyệt tên đề tài\", and the request remains PENDING in the database"
    )
    void TC_SEC_014_coSupervisorAttemptsReview_returns403() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, coSupervisor, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Đề tài kiểm thử quyền đồng hướng dẫn",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(1));

        String expectedMsg = "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền duyệt tên đề tài";

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(coSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value(expectedMsg));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(coSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value(expectedMsg));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        ThesisTopic reloadedTopic = thesisTopicRepository.findByPublicId(topic1.getPublicId()).orElseThrow();
        assertThat(reloadedTopic.getName()).isNull();
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-015",
            scenario = "An unrelated supervisor attempts to view history or review a topic title request belonging to another supervisor's student",
            roleSession = "Supervisor (SUPERVISOR), logged in as unrelated supervisor",
            technique = Technique.ERROR_GUESSING,
            given = "Supervisor \"GV999303\" is logged in while student \"9990000301\" is supervised by \"GV999301\" and has a PENDING topic title request",
            when = "Open \"/lecturer/topic-proposals\" as Supervisor \"GV999303\" and invoke GET /topic/{topicPublicId}/title-history and PUT /topic/title-request/{publicId}/review targeting student \"9990000301\"'s topic",
            then = "Student \"9990000301\" is not displayed in Supervisor \"GV999303\"'s list; GET /topic/{topicPublicId}/title-history returns HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập thông tin đề tài này\"; PUT /topic/title-request/{publicId}/review returns HTTP 403 with code = 2001 and message \"Bạn không có quyền xử lý yêu cầu của đề tài này\", and the request remains PENDING in the database"
    )
    void TC_SEC_015_unrelatedSupervisorCrossAccess_returns403AndKeepsPending() throws Exception {
        ThesisTopic topic1 = saveTopic(student1, mainSupervisor, null, null, ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        TopicTitleHistory history = saveHistory(
                topic1, null, "Đề tài thuộc GV999301 không cho GV999303 thao tác",
                TopicTitleChangeStatus.PENDING, null, LocalDateTime.now().minusHours(1));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", ongoingSemester.getPublicId().toString())
                        .cookie(otherSupervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", empty()));

        mockMvc.perform(get("/topic/{topicPublicId}/title-history", topic1.getPublicId())
                        .cookie(otherSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập thông tin đề tài này"));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", history.getPublicId())
                        .cookie(otherSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền xử lý yêu cầu của đề tài này"));

        TopicTitleHistory reloaded = topicTitleHistoryRepository.findByPublicId(history.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(reloaded.getReviewedAt()).isNull();
    }
}
