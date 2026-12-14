package com.example.tlu_gpms_system.features.registration.controller;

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
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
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
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Supervisor Approve or Reject Advisor Registration Requests",
        sheet = "DuyetDonDangKyGVHD",
        requirement = "Verify viewing, filtering, inspecting details, approving, rejecting advisor registration requests and access control for the Supervisor role",
        description = "Integration tests covering supervisor registration list, status tabs, search filter, deadline enforcement, detail modal, approval/auto-rejection, rejection, notifications, and RBAC/IDOR security checks",
        precondition = "An ongoing semester exists with configured advisor registration deadline; supervisors have assigned quotas; students have submitted advisor registration requests"
)
class DuyetDonDangKyGVHDIntegrationTest {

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
    private AdvisorRegistrationRepository advisorRegistrationRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    private Semester ongoingSemester;
    private SemesterDeadline openDeadline;
    private Major major;

    private Teacher supervisor1;
    private Teacher supervisor2;
    private Teacher plainLecturer;
    private SemesterAdvisor advisor1;
    private SemesterAdvisor advisor2;

    private Student student1;
    private Student student2;
    private Student student3;

    private Cookie supervisor1Cookie;
    private Cookie supervisor2Cookie;
    private Cookie plainLecturerCookie;
    private Cookie student1Cookie;
    private Cookie hodCookie;

    @BeforeEach
    void setUp() {
        List<Semester> ongoingList = semesterRepository.findAll().stream()
                .filter(s -> s.calculateStatus() == SemesterStatus.ONGOING)
                .toList();

        if (ongoingList.size() == 1) {
            ongoingSemester = ongoingList.get(0);
            ongoingSemester.setIsAdvisorAssignmentLocked(false);
            ongoingSemester = semesterRepository.save(ongoingSemester);
        } else {
            for (Semester s : ongoingList) {
                s.setStartDate(LocalDate.now().minusYears(2));
                s.setEndDate(LocalDate.now().minusYears(1));
                s.setStatus(SemesterStatus.COMPLETED);
                semesterRepository.save(s);
            }
            ongoingSemester = Semester.builder()
                    .name("Học kỳ Kiểm thử ITC Duyệt Đơn 2026-2027")
                    .academicYear("2026-2027")
                    .term("Học kỳ 1")
                    .startDate(LocalDate.now().minusMonths(1))
                    .endDate(LocalDate.now().plusMonths(3))
                    .status(SemesterStatus.ONGOING)
                    .isAdvisorAssignmentLocked(false)
                    .build();
            ongoingSemester = semesterRepository.save(ongoingSemester);
        }

        DeadlineTemplate dkGvhdTemplate = deadlineTemplateRepository
                .findByCode(DeadlineCodeConstants.DANG_KY_GVHD)
                .orElseGet(() -> deadlineTemplateRepository.save(
                        DeadlineTemplate.builder()
                                .code(DeadlineCodeConstants.DANG_KY_GVHD)
                                .name("Đăng kí giáo viên hướng dẫn")
                                .stage(DeadlineStage.GIAO_NHAN)
                                .orderIndex(1)
                                .build()
                ));

        List<SemesterDeadline> existingDeadlines = semesterDeadlineRepository
                .findBySemesterIdAndTemplateCode(ongoingSemester.getId(), DeadlineCodeConstants.DANG_KY_GVHD);
        if (!existingDeadlines.isEmpty()) {
            openDeadline = existingDeadlines.get(0);
        } else {
            openDeadline = SemesterDeadline.builder()
                    .semester(ongoingSemester)
                    .template(dkGvhdTemplate)
                    .build();
        }
        openDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        openDeadline.setEndDate(LocalDateTime.now().plusDays(3));
        openDeadline.setStatus(DeadlineStatus.IN_PROGRESS);
        openDeadline = semesterDeadlineRepository.save(openDeadline);

        major = majorRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No major exists in the system"));

        AcademicTitle tsTitle = academicTitleRepository.findByAbbreviation("TS.").orElse(null);
        AcademicTitle thsTitle = academicTitleRepository.findByAbbreviation("ThS.").orElse(null);

        Role studentRole = roleRepository.findById("STUDENT").orElseThrow();
        Role supervisorRole = roleRepository.findById("SUPERVISOR").orElseThrow();
        Role lecturerRole = roleRepository.findById("LECTURER").orElseThrow();
        Role hodRole = roleRepository.findById("HEAD_OF_MAJOR").orElseThrow();

        // Khởi tạo giảng viên test sạch trong transaction
        supervisor1 = upsertTestTeacher(
                "GV999201", "itc.mock.gv.999201@tlu.edu.vn", "Nguyễn Văn", "Hùng",
                "0989921201", tsTitle, major, supervisorRole);
        advisor1 = upsertSemesterAdvisor(ongoingSemester, supervisor1, 5);

        supervisor2 = upsertTestTeacher(
                "GV999202", "itc.mock.gv.999202@tlu.edu.vn", "Đỗ Thị", "Lan",
                "0989921202", thsTitle, major, supervisorRole);
        advisor2 = upsertSemesterAdvisor(ongoingSemester, supervisor2, 5);

        plainLecturer = upsertTestTeacher(
                "GV999203", "itc.mock.gv.999203@tlu.edu.vn", "Vũ Minh", "Tuấn",
                "0989921203", thsTitle, major, lecturerRole);

        // Khởi tạo 3 sinh viên test sạch trong transaction
        student1 = upsertTestStudent(
                "9990000201", "itc.mock.sv.9990000201@gmail.com", "Trần Minh", "Tuấn",
                "0989921101", major, studentRole);
        student2 = upsertTestStudent(
                "9990000202", "itc.mock.sv.9990000202@gmail.com", "Lê Thu", "Hà",
                "0989921102", major, studentRole);
        student3 = upsertTestStudent(
                "9990000203", "itc.mock.sv.9990000203@gmail.com", "Phạm Đức", "Anh",
                "0989921103", major, studentRole);

        Account hodAccount = accountRepository.findByEmail("itc.mock.hod.999204@tlu.edu.vn")
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .email("itc.mock.hod.999204@tlu.edu.vn")
                        .firstName("Hoàng Văn")
                        .lastName("Nam")
                        .phone("0989921204")
                        .status(true)
                        .roles(new HashSet<>(Set.of(hodRole)))
                        .build()));
        hodAccount.setStatus(true);
        hodAccount.setRoles(new HashSet<>(Set.of(hodRole)));
        hodAccount = accountRepository.save(hodAccount);
        major.setHead(hodAccount);
        major = majorRepository.save(major);

        supervisor1Cookie = new Cookie("access_token", authenticationService.createToken(supervisor1.getAccount()));
        supervisor2Cookie = new Cookie("access_token", authenticationService.createToken(supervisor2.getAccount()));
        plainLecturerCookie = new Cookie("access_token", authenticationService.createToken(plainLecturer.getAccount()));
        student1Cookie = new Cookie("access_token", authenticationService.createToken(student1.getAccount()));
        hodCookie = new Cookie("access_token", authenticationService.createToken(hodAccount));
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
                    // Xóa các đơn cũ gắn với giảng viên test trong học kỳ hiện tại (rollback cuối test)
                    advisorRegistrationRepository.findAllWithDetailsBySemesterId(ongoingSemester.getId()).stream()
                            .filter(r -> r.getLecturer() != null && existing.getId().equals(r.getLecturer().getId()))
                            .forEach(advisorRegistrationRepository::delete);
                    advisorRegistrationRepository.flush();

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
            advisorRegistrationRepository.findHistoryForStudentAndSemester(existingStudent.getId(), ongoingSemester.getId())
                    .forEach(advisorRegistrationRepository::delete);
            thesisTopicRepository.findByStudentIdAndSemesterId(existingStudent.getId(), ongoingSemester.getId())
                    .ifPresent(thesisTopicRepository::delete);
            notificationRepository.deleteAllByAccountId(existingStudent.getAccount().getId());
            advisorRegistrationRepository.flush();
            thesisTopicRepository.flush();

            Account acc = existingStudent.getAccount();
            acc.setFirstName(firstName);
            acc.setLastName(lastName);
            acc.setStatus(true);
            acc.setRoles(new HashSet<>(Set.of(studentRole)));
            accountRepository.save(acc);
            existingStudent.setMajor(studentMajor);
            existingStudent = studentRepository.save(existingStudent);
        } else {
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
            existingStudent = studentRepository.save(Student.builder()
                    .studentCode(studentCode)
                    .batch("K64")
                    .className("64KTPM99")
                    .major(studentMajor)
                    .account(acc)
                    .build());
        }

        thesisTopicRepository.save(ThesisTopic.builder()
                .student(existingStudent)
                .semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                .status(TopicStatus.IN_PROGRESS)
                .build());

        return existingStudent;
    }

    private SemesterAdvisor upsertSemesterAdvisor(Semester semester, Teacher teacher, int maxStudents) {
        SemesterAdvisor sa = semesterAdvisorRepository
                .findBySemesterIdAndTeacherId(semester.getId(), teacher.getId())
                .orElseGet(() -> SemesterAdvisor.builder()
                        .semester(semester)
                        .teacher(teacher)
                        .build());
        sa.setMaxStudents(maxStudents);
        sa.setStatus(ActiveStatus.ACTIVE);
        return semesterAdvisorRepository.save(sa);
    }

    private AdvisorRegistration saveRegistration(
            Student student,
            Teacher lecturer,
            String topicName,
            RegistrationStatus status
    ) {
        LocalDateTime now = LocalDateTime.now();
        return advisorRegistrationRepository.saveAndFlush(AdvisorRegistration.builder()
                .student(student)
                .lecturer(lecturer)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .topicName(topicName)
                .status(status)
                .submittedAt(now.minusHours(2))
                .processedAt(status == RegistrationStatus.PENDING ? null : now.minusMinutes(30))
                .build());
    }

    // =========================================================================
    // FUNCTION 1: View and Filter Advisor Registration Requests (ITC015..ITC018)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC015",
            function = "View and Filter Advisor Registration Requests",
            description = "Verify that a supervisor can view the pending advisor registration list and status tab counters when the registration deadline is open",
            procedure = "1. Log in as a Supervisor (\"Nguyễn Văn Hùng\").\n"
                    + "2. Open the \"Đăng ký GVHD\" screen (\"/lecturer/supervisor-requests\").",
            expected = "1. The API GET /api/teacher/advisor-registrations/deadline returns HTTP 200 with code = 1000 and deadline status OPEN.\n"
                    + "2. The API GET /api/teacher/advisor-registrations with status = PENDING returns HTTP 200 with code = 1000, pendingCount = 1, approvedCount = 1, rejectedCount = 1, and totalCount = 3.\n"
                    + "3. The database contains 3 registration records for supervisor \"GV999201\" in the current semester (1 PENDING, 1 TEACHER_APPROVED, 1 REJECTED).\n"
                    + "4. The \"Chưa duyệt\" tab is active and displays student \"Trần Minh Tuấn\" (\"9990000201\") with enabled \"Duyệt\" and \"Từ chối\" buttons; tab counters show \"Chưa duyệt\" = 1, \"Đã duyệt\" = 1, \"Đã từ chối\" = 1, and \"Tất cả\" = 3.",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"Nguyễn Văn Hùng\" (\"GV999201\") has 1 PENDING registration (\"9990000201\"), 1 TEACHER_APPROVED registration (\"9990000202\"), and 1 REJECTED registration (\"9990000203\") in the current semester."
    )
    void ITC015_viewPendingListAndCounters_whenDeadlineOpen() throws Exception {
        saveRegistration(student1, supervisor1, "Hệ thống quản lý đồ án tốt nghiệp thông minh", RegistrationStatus.PENDING);
        saveRegistration(student2, supervisor1, "Ứng dụng AI dự báo tiến độ học tập", RegistrationStatus.TEACHER_APPROVED);
        saveRegistration(student3, supervisor1, "Hệ thống thương mại điện tử đa nền tảng", RegistrationStatus.REJECTED);

        mockMvc.perform(get("/api/teacher/advisor-registrations/deadline")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("OPEN"));

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .param("status", "PENDING")
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.pendingCount").value(1))
                .andExpect(jsonPath("$.data.approvedCount").value(1))
                .andExpect(jsonPath("$.data.rejectedCount").value(1))
                .andExpect(jsonPath("$.data.totalCount").value(3))
                .andExpect(jsonPath("$.data.registrations", hasSize(1)))
                .andExpect(jsonPath("$.data.registrations[0].studentCode").value("9990000201"))
                .andExpect(jsonPath("$.data.registrations[0].studentName").value("Trần Minh Tuấn"))
                .andExpect(jsonPath("$.data.registrations[0].status").value("PENDING"));

        assertThat(advisorRegistrationRepository.countByLecturer_IdAndSemester_PublicId(
                supervisor1.getId(), ongoingSemester.getPublicId())).isEqualTo(3L);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC016",
            function = "View and Filter Advisor Registration Requests",
            description = "Verify that a supervisor can switch status tabs and filter advisor registration requests by student code",
            procedure = "1. Log in as a Supervisor and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click the \"Đã duyệt\" tab, then click the \"Đã từ chối\" tab, and then click the \"Tất cả\" tab.\n"
                    + "3. Enter \"9990000202\" into the \"Tìm theo mã sinh viên, tên sinh viên...\" search box.",
            expected = "1. Switching tabs calls GET /api/teacher/advisor-registrations with the corresponding status filters (status = REJECTED for \"Đã từ chối\", no status param for \"Đã duyệt\" and \"Tất cả\"), returning HTTP 200 with code = 1000.\n"
                    + "2. Searching calls GET /api/teacher/advisor-registrations with keyword = \"9990000202\", returning HTTP 200 with code = 1000 and 1 matching registration.\n"
                    + "3. The \"Đã duyệt\" tab displays \"Lê Thu Hà\" with badge \"GV đã duyệt\"; the \"Đã từ chối\" tab displays \"Phạm Đức Anh\" with badge \"Đã từ chối\"; searching \"9990000202\" under \"Tất cả\" displays only student \"Lê Thu Hà\" (\"9990000202\").",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"GV999201\" has 1 PENDING (\"9990000201\"), 1 TEACHER_APPROVED (\"9990000202\"), and 1 REJECTED (\"9990000203\") registration in the current semester."
    )
    void ITC016_switchStatusTabsAndFilterByStudentCode() throws Exception {
        saveRegistration(student1, supervisor1, "Hệ thống quản lý đồ án tốt nghiệp thông minh", RegistrationStatus.PENDING);
        saveRegistration(student2, supervisor1, "Ứng dụng AI dự báo tiến độ học tập", RegistrationStatus.TEACHER_APPROVED);
        saveRegistration(student3, supervisor1, "Hệ thống thương mại điện tử đa nền tảng", RegistrationStatus.REJECTED);

        // Tab Đã duyệt / Tất cả (không truyền status)
        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrations", hasSize(3)));

        // Tab Đã từ chối (status = REJECTED)
        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .param("status", "REJECTED")
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrations", hasSize(1)))
                .andExpect(jsonPath("$.data.registrations[0].studentCode").value("9990000203"))
                .andExpect(jsonPath("$.data.registrations[0].studentName").value("Phạm Đức Anh"))
                .andExpect(jsonPath("$.data.registrations[0].status").value("REJECTED"));

        // Tìm kiếm theo mã sinh viên 9990000202
        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .param("keyword", "9990000202")
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrations", hasSize(1)))
                .andExpect(jsonPath("$.data.registrations[0].studentCode").value("9990000202"))
                .andExpect(jsonPath("$.data.registrations[0].studentName").value("Lê Thu Hà"))
                .andExpect(jsonPath("$.data.registrations[0].status").value("TEACHER_APPROVED"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC017",
            function = "View and Filter Advisor Registration Requests",
            description = "Verify that approve and reject buttons are disabled and a warning banner is displayed when the advisor registration deadline has closed",
            procedure = "1. Log in as a Supervisor.\n"
                    + "2. Open the \"Đăng ký GVHD\" screen after the registration deadline has closed.",
            expected = "1. The API GET /api/teacher/advisor-registrations/deadline returns HTTP 200 with code = 1000 and deadline status CLOSED.\n"
                    + "2. The API GET /api/teacher/advisor-registrations with status = PENDING returns HTTP 200 with code = 1000.\n"
                    + "3. The deadline indicator displays \"Đã hết hạn xử lý đơn\" and the warning banner \"Đã hết hạn xử lý đơn — Hiện chỉ xem danh sách, không thể duyệt hoặc từ chối đơn đăng ký.\" is visible.\n"
                    + "4. The \"Duyệt\" and \"Từ chối\" buttons on student \"Trần Minh Tuấn\"'s row are disabled.",
            precondition = "1. An ongoing semester exists where the \"Đăng ký GVHD\" deadline status is CLOSED.\n"
                    + "2. Supervisor \"GV999201\" has a PENDING registration from student \"Trần Minh Tuấn\" (\"9990000201\")."
    )
    void ITC017_viewDeadlineAndList_whenDeadlineClosed() throws Exception {
        saveRegistration(student1, supervisor1, "Hệ thống quản lý đồ án tốt nghiệp thông minh", RegistrationStatus.PENDING);

        openDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        openDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        openDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(openDeadline);

        mockMvc.perform(get("/api/teacher/advisor-registrations/deadline")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .param("status", "PENDING")
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrations", hasSize(1)));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC018",
            function = "View and Filter Advisor Registration Requests",
            description = "Verify that an empty state message is displayed when no advisor registration matches the search keyword",
            procedure = "1. Log in as a Supervisor and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Enter \"KHONGTONTAI9999\" into the \"Tìm theo mã sinh viên, tên sinh viên...\" search box.",
            expected = "1. The API GET /api/teacher/advisor-registrations with keyword = \"KHONGTONTAI9999\" returns HTTP 200 with code = 1000 and an empty registration list.\n"
                    + "2. The table displays \"Không tìm thấy đơn đăng ký nào.\" and \"Thử thay đổi học kỳ, trạng thái hoặc từ khóa tìm kiếm.\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. No student registered with supervisor \"GV999201\" matches keyword \"KHONGTONTAI9999\"."
    )
    void ITC018_searchRegistrations_withNonMatchingKeyword_returnsEmptyList() throws Exception {
        saveRegistration(student1, supervisor1, "Hệ thống quản lý đồ án tốt nghiệp thông minh", RegistrationStatus.PENDING);

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .param("status", "PENDING")
                        .param("keyword", "KHONGTONTAI9999")
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrations", empty()));
    }

    // =========================================================================
    // FUNCTION 2: View Advisor Registration Detail (ITC019..ITC020)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC019",
            function = "View Advisor Registration Detail",
            description = "Verify that a supervisor can view the full details of a pending registration request including proposed topic and action buttons",
            procedure = "1. Log in as a Supervisor and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click the \"Xem chi tiết\" button on the row of student \"Trần Minh Tuấn\" (\"9990000201\").",
            expected = "1. The API GET /api/teacher/advisor-registrations/{publicId} returns HTTP 200 with code = 1000.\n"
                    + "2. The response contains studentCode = \"9990000201\", studentName = \"Trần Minh Tuấn\", topicName = \"Hệ thống quản lý đồ án tốt nghiệp thông minh\", status = \"PENDING\", and statusDescription = \"Chờ duyệt\".\n"
                    + "3. The modal \"Chi tiết đơn đăng ký giảng viên hướng dẫn\" displays \"Trần Minh Tuấn\", \"9990000201\", \"Hệ thống quản lý đồ án tốt nghiệp thông minh\", \"Chưa xử lý\", status \"Chờ duyệt\", and enabled \"Duyệt\" and \"Từ chối\" buttons.",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"GV999201\" has a PENDING registration from student \"Trần Minh Tuấn\" (\"9990000201\") with topic \"Hệ thống quản lý đồ án tốt nghiệp thông minh\"."
    )
    void ITC019_getRegistrationDetail_returnsFullPendingDetails() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Hệ thống quản lý đồ án tốt nghiệp thông minh", RegistrationStatus.PENDING);

        mockMvc.perform(get("/api/teacher/advisor-registrations/{publicId}", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrationPublicId").value(reg.getPublicId().toString()))
                .andExpect(jsonPath("$.data.studentCode").value("9990000201"))
                .andExpect(jsonPath("$.data.studentName").value("Trần Minh Tuấn"))
                .andExpect(jsonPath("$.data.topicName").value("Hệ thống quản lý đồ án tốt nghiệp thông minh"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.statusDescription").value("Chờ duyệt"))
                .andExpect(jsonPath("$.data.processedAt").value(nullValue()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC020",
            function = "View Advisor Registration Detail",
            description = "Verify that the list and detail modal display fallback text when a student submitted a registration without a proposed topic name",
            procedure = "1. Log in as a Supervisor and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Locate the pending row of student \"Trần Minh Tuấn\" (\"9990000201\") and click \"Xem chi tiết\".",
            expected = "1. The API GET /api/teacher/advisor-registrations/{publicId} returns HTTP 200 with code = 1000 and topicName = null.\n"
                    + "2. The database stores topic_name as NULL for the PENDING registration of student \"9990000201\".\n"
                    + "3. The table row displays badge \"Chưa có đề tài\", and the detail modal displays \"Sinh viên chưa đăng ký tên đề tài\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"GV999201\" has a PENDING registration from student \"Trần Minh Tuấn\" (\"9990000201\") with no proposed topic name."
    )
    void ITC020_getRegistrationDetail_whenTopicNameIsNull() throws Exception {
        AdvisorRegistration reg = saveRegistration(student1, supervisor1, null, RegistrationStatus.PENDING);

        mockMvc.perform(get("/api/teacher/advisor-registrations/{publicId}", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.topicName").value(nullValue()))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(reloaded.getTopicName()).isNull();
    }

    // =========================================================================
    // FUNCTION 3: Approve Advisor Registration Request (ITC021..ITC026)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC021",
            function = "Approve Advisor Registration Request",
            description = "Verify that a supervisor can approve a pending registration request from the list when within quota and deadline",
            procedure = "1. Log in as a Supervisor and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click \"Duyệt\" on the row of student \"Trần Minh Tuấn\" (\"9990000201\").\n"
                    + "3. In the \"Xác nhận phê duyệt đơn đăng ký\" modal, click \"Xác nhận\".",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/approve returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Duyệt đơn đăng ký giảng viên hướng dẫn thành công\", with status = \"TEACHER_APPROVED\", statusDescription = \"GV đã chấp thuận\", and a non-null processedAt.\n"
                    + "3. The database updates the registration of student \"9990000201\" to TEACHER_APPROVED with processed_at set and stores an approval notification for student \"9990000201\".\n"
                    + "4. The UI shows toast \"Đã tiếp nhận hướng dẫn đồ án cho sinh viên Trần Minh Tuấn thành công!\", removes the row from \"Chưa duyệt\", and displays \"Trần Minh Tuấn\" with badge \"GV đã duyệt\" under the \"Đã duyệt\" tab.",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"GV999201\" has quota maxStudents = 5 (0 occupied) and 1 PENDING registration from student \"Trần Minh Tuấn\" (\"9990000201\")."
    )
    void ITC021_approveRegistration_validPending_updatesStatusAndSendsNotification() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Hệ thống gợi ý đề tài đồ án bằng học máy", RegistrationStatus.PENDING);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Duyệt đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.status").value("TEACHER_APPROVED"))
                .andExpect(jsonPath("$.data.statusDescription").value("GV đã chấp thuận"))
                .andExpect(jsonPath("$.data.processedAt").value(notNullValue()));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
        assertThat(reloaded.getProcessedAt()).isNotNull();

        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications)
                .isNotEmpty()
                .anyMatch(n -> n.getContent().contains("chấp thuận sơ bộ và đang chờ Trưởng bộ môn phê duyệt chính thức"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC022",
            function = "Approve Advisor Registration Request",
            description = "Verify that a supervisor can approve a pending registration request directly from the registration detail modal",
            procedure = "1. Log in as a Supervisor and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click \"Xem chi tiết\" on the row of student \"Trần Minh Tuấn\" (\"9990000201\").\n"
                    + "3. Inside the \"Chi tiết đơn đăng ký giảng viên hướng dẫn\" modal, click \"Duyệt\", then click \"Xác nhận\" in the \"Xác nhận phê duyệt đơn đăng ký\" modal.",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/approve returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Duyệt đơn đăng ký giảng viên hướng dẫn thành công\" and status is TEACHER_APPROVED.\n"
                    + "3. The database updates the registration of student \"9990000201\" to TEACHER_APPROVED with processed_at set.\n"
                    + "4. The UI displays toast \"Đã tiếp nhận hướng dẫn đồ án cho sinh viên Trần Minh Tuấn thành công!\" and shows \"Trần Minh Tuấn\" under the \"Đã duyệt\" tab with badge \"GV đã duyệt\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"GV999201\" has quota maxStudents = 5 (0 occupied) and 1 PENDING registration from student \"Trần Minh Tuấn\" (\"9990000201\")."
    )
    void ITC022_approveRegistration_fromDetailFlow_updatesStatusToTeacherApproved() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Xây dựng hệ thống phát hiện bất thường mạng", RegistrationStatus.PENDING);

        // Xem chi tiết trước khi duyệt
        mockMvc.perform(get("/api/teacher/advisor-registrations/{publicId}", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        // Duyệt đơn
        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Duyệt đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.status").value("TEACHER_APPROVED"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
        assertThat(reloaded.getProcessedAt()).isNotNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC023",
            function = "Approve Advisor Registration Request",
            description = "Verify that approving the final available quota slot automatically rejects all remaining pending registrations for that supervisor",
            procedure = "1. Log in as a Supervisor and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click \"Duyệt\" on the row of student \"Trần Minh Tuấn\" (\"9990000201\") and click \"Xác nhận\" in the confirmation modal.",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/approve returns HTTP 200 with code = 1000 and message \"Duyệt đơn đăng ký giảng viên hướng dẫn thành công\".\n"
                    + "2. The database updates student \"9990000201\"'s registration to TEACHER_APPROVED and automatically updates student \"9990000202\"'s registration to REJECTED with processed_at set, while storing an auto-rejection notification for student \"9990000202\".\n"
                    + "3. The \"Chưa duyệt\" tab has 0 pending requests; the \"Đã duyệt\" tab shows \"Trần Minh Tuấn\" (\"GV đã duyệt\") and the \"Đã từ chối\" tab shows \"Lê Thu Hà\" (\"Đã từ chối\").",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"GV999201\" has quota maxStudents = 1 (0 occupied) and 2 PENDING registrations from students \"Trần Minh Tuấn\" (\"9990000201\") and \"Lê Thu Hà\" (\"9990000202\")."
    )
    void ITC023_approveFinalQuotaSlot_autoRejectsRemainingPendingRegistrations() throws Exception {
        advisor1.setMaxStudents(1);
        semesterAdvisorRepository.saveAndFlush(advisor1);

        AdvisorRegistration reg1 = saveRegistration(
                student1, supervisor1, "Đề tài sinh viên 1 chạm hạn mức", RegistrationStatus.PENDING);
        AdvisorRegistration reg2 = saveRegistration(
                student2, supervisor1, "Đề tài sinh viên 2 tự động từ chối", RegistrationStatus.PENDING);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", reg1.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Duyệt đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.status").value("TEACHER_APPROVED"));

        AdvisorRegistration reloaded1 = advisorRegistrationRepository.findByPublicId(reg1.getPublicId()).orElseThrow();
        AdvisorRegistration reloaded2 = advisorRegistrationRepository.findByPublicId(reg2.getPublicId()).orElseThrow();
        assertThat(reloaded1.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
        assertThat(reloaded1.getProcessedAt()).isNotNull();
        assertThat(reloaded2.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(reloaded2.getProcessedAt()).isNotNull();

        List<Notification> student2Notifications =
                notificationRepository.findNotifications(student2.getAccount().getId(), null);
        assertThat(student2Notifications)
                .isNotEmpty()
                .anyMatch(n -> n.getContent().contains("đã bị từ chối tự động do giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ"));

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .param("status", "PENDING")
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingCount").value(0))
                .andExpect(jsonPath("$.data.approvedCount").value(1))
                .andExpect(jsonPath("$.data.rejectedCount").value(1));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC024",
            function = "Approve Advisor Registration Request",
            description = "Verify that approving a pending registration is blocked after the Head of Major lowers the supervisor quota to full, auto-rejecting the pending request",
            procedure = "1. Log in as a Supervisor, open the \"Đăng ký GVHD\" screen, and click \"Duyệt\" on student \"Trần Minh Tuấn\"'s row.\n"
                    + "2. Before confirmation, the Head of Major reduces the supervisor's quota to match the occupied slots (1 occupied out of maxStudents = 1), triggering automatic rejection of remaining pending requests.\n"
                    + "3. Click \"Xác nhận\" in the \"Xác nhận phê duyệt đơn đăng ký\" modal.",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/approve returns HTTP 400 with code = 4000.\n"
                    + "2. The response message is \"Đơn đăng ký này đã được xử lý trước đó\".\n"
                    + "3. The database stores student \"9990000201\"'s registration in REJECTED status (auto-rejected when quota became full) with an auto-rejection notification sent.\n"
                    + "4. The UI displays error toast \"Đơn đăng ký này đã được xử lý trước đó\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"GV999201\" has 1 TEACHER_APPROVED registration (\"9990000202\") and 1 PENDING registration (\"9990000201\"), and maxStudents is reduced to 1 by the Head of Major before confirmation."
    )
    void ITC024_approveRegistration_afterHodLowersQuotaToFull_returnsAlreadyProcessed() throws Exception {
        saveRegistration(student2, supervisor1, "Đề tài đã duyệt chiếm 1 chỉ tiêu", RegistrationStatus.TEACHER_APPROVED);
        AdvisorRegistration reg1 = saveRegistration(
                student1, supervisor1, "Đề tài duyệt vượt chỉ tiêu", RegistrationStatus.PENDING);

        // TBM giảm quota về 1 (= số sinh viên đã duyệt) -> tự động từ chối đơn PENDING của SV1
        mockMvc.perform(put("/semesters/{semesterId}/advisors/{teacherId}/quota",
                        ongoingSemester.getPublicId(), supervisor1.getId())
                        .cookie(hodCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxStudents\": 1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        // Giảng viên bấm Xác nhận duyệt từ modal đã mở sẵn trước đó -> bị chặn
        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", reg1.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Đơn đăng ký này đã được xử lý trước đó"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg1.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(reloaded.getProcessedAt()).isNotNull();

        List<Notification> student1Notifications =
                notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(student1Notifications)
                .isNotEmpty()
                .anyMatch(n -> n.getContent().contains("đủ chỉ tiêu"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC025",
            function = "Approve Advisor Registration Request",
            description = "Verify that approving a registration is blocked when the request has already been processed prior to confirmation",
            procedure = "1. Log in as a Supervisor, open the \"Đăng ký GVHD\" screen, and click \"Duyệt\" on student \"Trần Minh Tuấn\"'s row.\n"
                    + "2. Concurrently in another session, the registration is rejected so its status changes from PENDING to REJECTED.\n"
                    + "3. Click \"Xác nhận\" in the \"Xác nhận phê duyệt đơn đăng ký\" modal.",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/approve returns HTTP 400 with code = 4000.\n"
                    + "2. The response message is \"Đơn đăng ký này đã được xử lý trước đó\".\n"
                    + "3. The database retains student \"9990000201\"'s registration in REJECTED status.\n"
                    + "4. The UI displays error toast \"Đơn đăng ký này đã được xử lý trước đó\".",
            precondition = "1. Supervisor \"GV999201\" opens the approve modal while student \"9990000201\"'s registration is PENDING, and the registration is concurrently processed to REJECTED before confirmation."
    )
    void ITC025_approveRegistration_whenAlreadyRejected_returnsInvalidStatus() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Đề tài bị xử lý đồng thời trước khi duyệt", RegistrationStatus.REJECTED);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Đơn đăng ký này đã được xử lý trước đó"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC026",
            function = "Approve Advisor Registration Request",
            description = "Verify that approving a pending registration is blocked when the processing deadline closes before confirmation",
            procedure = "1. Log in as a Supervisor, open the \"Đăng ký GVHD\" screen, and click \"Duyệt\" on student \"Trần Minh Tuấn\"'s row.\n"
                    + "2. The \"Đăng ký GVHD\" deadline closes before clicking confirm.\n"
                    + "3. Click \"Xác nhận\" in the \"Xác nhận phê duyệt đơn đăng ký\" modal.",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/approve returns HTTP 403 with code = 2001.\n"
                    + "2. The response message is \"Đã hết thời hạn xử lý đơn đăng ký GVHD\".\n"
                    + "3. The database keeps student \"9990000201\"'s registration in PENDING status with processed_at = null.\n"
                    + "4. The UI displays error toast \"Đã hết thời hạn xử lý đơn đăng ký GVHD\".",
            precondition = "1. Supervisor \"GV999201\" opens the approve modal while the deadline is OPEN, and the deadline transitions to CLOSED before confirmation."
    )
    void ITC026_approveRegistration_whenDeadlineClosed_returnsForbidden() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Đề tài duyệt sau khi hết hạn", RegistrationStatus.PENDING);

        openDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        openDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        openDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(openDeadline);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Đã hết thời hạn xử lý đơn đăng ký GVHD"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(reloaded.getProcessedAt()).isNull();
    }

    // =========================================================================
    // FUNCTION 4: Reject Advisor Registration Request (ITC027..ITC030)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC027",
            function = "Reject Advisor Registration Request",
            description = "Verify that a supervisor can reject a pending registration request and notify the student",
            procedure = "1. Log in as a Supervisor and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click \"Từ chối\" on the row of student \"Trần Minh Tuấn\" (\"9990000201\").\n"
                    + "3. In the \"Xác nhận từ chối đơn đăng ký\" modal, click \"Xác nhận\".",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/reject returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Từ chối đơn đăng ký giảng viên hướng dẫn thành công\", with status = \"REJECTED\", statusDescription = \"Đã từ chối\", and a non-null processedAt.\n"
                    + "3. The database updates student \"9990000201\"'s registration to REJECTED with processed_at set and stores a rejection notification for student \"9990000201\".\n"
                    + "4. The UI displays toast \"Đã từ chối hướng dẫn đồ án của sinh viên Trần Minh Tuấn!\", removes the row from \"Chưa duyệt\", and shows \"Trần Minh Tuấn\" with badge \"Đã từ chối\" under the \"Đã từ chối\" tab.",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"GV999201\" has 1 PENDING registration from student \"Trần Minh Tuấn\" (\"9990000201\")."
    )
    void ITC027_rejectRegistration_validPending_updatesStatusAndSendsNotification() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Hệ thống nhận diện biển số xe thời gian thực", RegistrationStatus.PENDING);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Từ chối đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.statusDescription").value("Đã từ chối"))
                .andExpect(jsonPath("$.data.processedAt").value(notNullValue()));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(reloaded.getProcessedAt()).isNotNull();

        List<Notification> notifications = notificationRepository.findNotifications(student1.getAccount().getId(), null);
        assertThat(notifications)
                .isNotEmpty()
                .anyMatch(n -> n.getContent().equals(
                        "Đơn đăng ký giảng viên hướng dẫn của bạn đã bị từ chối. Vui lòng kiểm tra thông tin đơn đăng ký."));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC028",
            function = "Reject Advisor Registration Request",
            description = "Verify that a supervisor can reject a pending registration request directly from the registration detail modal",
            procedure = "1. Log in as a Supervisor and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click \"Xem chi tiết\" on the row of student \"Trần Minh Tuấn\" (\"9990000201\").\n"
                    + "3. Inside the \"Chi tiết đơn đăng ký giảng viên hướng dẫn\" modal, click \"Từ chối\", then click \"Xác nhận\" in the \"Xác nhận từ chối đơn đăng ký\" modal.",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/reject returns HTTP 200 with code = 1000.\n"
                    + "2. The response message is \"Từ chối đơn đăng ký giảng viên hướng dẫn thành công\" and status is REJECTED.\n"
                    + "3. The database updates student \"9990000201\"'s registration to REJECTED with processed_at set.\n"
                    + "4. The UI displays toast \"Đã từ chối hướng dẫn đồ án của sinh viên Trần Minh Tuấn!\" and shows \"Trần Minh Tuấn\" under the \"Đã từ chối\" tab with badge \"Đã từ chối\".",
            precondition = "1. An ongoing semester exists with an OPEN \"Đăng ký GVHD\" deadline.\n"
                    + "2. Supervisor \"GV999201\" has 1 PENDING registration from student \"Trần Minh Tuấn\" (\"9990000201\")."
    )
    void ITC028_rejectRegistration_fromDetailFlow_updatesStatusToRejected() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Hệ thống tư vấn chọn môn học thông minh", RegistrationStatus.PENDING);

        mockMvc.perform(get("/api/teacher/advisor-registrations/{publicId}", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Từ chối đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.status").value("REJECTED"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(reloaded.getProcessedAt()).isNotNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC029",
            function = "Reject Advisor Registration Request",
            description = "Verify that rejecting a registration is blocked when the request has already been processed prior to confirmation",
            procedure = "1. Log in as a Supervisor, open the \"Đăng ký GVHD\" screen, and click \"Từ chối\" on student \"Trần Minh Tuấn\"'s row.\n"
                    + "2. Concurrently in another session, the registration is approved so its status changes from PENDING to TEACHER_APPROVED.\n"
                    + "3. Click \"Xác nhận\" in the \"Xác nhận từ chối đơn đăng ký\" modal.",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/reject returns HTTP 400 with code = 4000.\n"
                    + "2. The response message is \"Đơn đăng ký này đã được xử lý trước đó\".\n"
                    + "3. The database retains student \"9990000201\"'s registration in TEACHER_APPROVED status.\n"
                    + "4. The UI displays error toast \"Đơn đăng ký này đã được xử lý trước đó\".",
            precondition = "1. Supervisor \"GV999201\" opens the reject modal while student \"9990000201\"'s registration is PENDING, and the registration is concurrently processed to TEACHER_APPROVED before confirmation."
    )
    void ITC029_rejectRegistration_whenAlreadyApproved_returnsInvalidStatus() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Đề tài đã được duyệt trước khi từ chối", RegistrationStatus.TEACHER_APPROVED);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Đơn đăng ký này đã được xử lý trước đó"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC030",
            function = "Reject Advisor Registration Request",
            description = "Verify that rejecting a pending registration is blocked when the processing deadline closes before confirmation",
            procedure = "1. Log in as a Supervisor, open the \"Đăng ký GVHD\" screen, and click \"Từ chối\" on student \"Trần Minh Tuấn\"'s row.\n"
                    + "2. The \"Đăng ký GVHD\" deadline closes before clicking confirm.\n"
                    + "3. Click \"Xác nhận\" in the \"Xác nhận từ chối đơn đăng ký\" modal.",
            expected = "1. The API PATCH /api/teacher/advisor-registrations/{publicId}/reject returns HTTP 403 with code = 2001.\n"
                    + "2. The response message is \"Đã hết thời hạn xử lý đơn đăng ký GVHD\".\n"
                    + "3. The database keeps student \"9990000201\"'s registration in PENDING status with processed_at = null.\n"
                    + "4. The UI displays error toast \"Đã hết thời hạn xử lý đơn đăng ký GVHD\".",
            precondition = "1. Supervisor \"GV999201\" opens the reject modal while the deadline is OPEN, and the deadline transitions to CLOSED before confirmation."
    )
    void ITC030_rejectRegistration_whenDeadlineClosed_returnsForbidden() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Đề tài từ chối sau khi hết hạn", RegistrationStatus.PENDING);

        openDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        openDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        openDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.saveAndFlush(openDeadline);

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", reg.getPublicId())
                        .cookie(supervisor1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Đã hết thời hạn xử lý đơn đăng ký GVHD"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(reloaded.getProcessedAt()).isNull();
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-005 .. TC-SEC-009)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-005",
            scenario = "An unauthenticated user opens the supervisor registration management screen directly",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/lecturer/supervisor-requests\" directly on the Lecturer portal and call GET /api/teacher/advisor-registrations",
            then = "GET /my-info and GET /api/teacher/advisor-registrations return HTTP 401 with code = 2000; the UI automatically redirects to \"/login\" and displays no registration data"
    )
    void TC_SEC_005_unauthenticatedAccess_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-006",
            scenario = "A student accesses the supervisor registration management screen and invokes supervisor approve API",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in with a Student account (without SUPERVISOR role or REVIEW_ADVISOR_REQUEST authority)",
            when = "Open \"/lecturer/supervisor-requests\" directly on the Lecturer portal and send GET /api/teacher/advisor-registrations and PATCH /api/teacher/advisor-registrations/{publicId}/approve",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; both APIs return HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and the registration remains PENDING in the database"
    )
    void TC_SEC_006_studentCallsSupervisorApis_returns403() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Đơn kiểm thử phân quyền sinh viên", RegistrationStatus.PENDING);

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", reg.getPublicId())
                        .cookie(student1Cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-007",
            scenario = "A lecturer not assigned as a supervisor accesses the supervisor registration screen and calls reject API",
            roleSession = "Lecturer (LECTURER), logged in",
            technique = Technique.EP,
            given = "Logged in with a Lecturer account not assigned as a supervisor in the semester (without SUPERVISOR role)",
            when = "Open \"/lecturer/supervisor-requests\" directly on the Lecturer portal and send GET /api/teacher/advisor-registrations and PATCH /api/teacher/advisor-registrations/{publicId}/reject",
            then = "The UI blocks access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; both APIs return HTTP 403 with code = 2001 and message \"Bạn không có quyền truy cập (access denied)\", and the registration remains PENDING in the database"
    )
    void TC_SEC_007_plainLecturerCallsSupervisorApis_returns403() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Đơn kiểm thử phân quyền giảng viên thường", RegistrationStatus.PENDING);

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", reg.getPublicId())
                        .cookie(plainLecturerCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.PENDING);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-008",
            scenario = "A supervisor session with a logged-out token accesses the registration screen and approval API",
            roleSession = "Supervisor (SUPERVISOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The supervisor has logged out via POST /log-out so the token is invalidated, while the browser still sends the old access_token cookie",
            when = "Open \"/lecturer/supervisor-requests\" and call GET /api/teacher/advisor-registrations and PATCH /api/teacher/advisor-registrations/{publicId}/approve with the logged-out token",
            then = "Both APIs return HTTP 401 with code = 2000; the UI redirects to \"/login\" and displays no registration data"
    )
    void TC_SEC_008_loggedOutSupervisorToken_returns401() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Đơn kiểm thử token đã đăng xuất", RegistrationStatus.PENDING);

        String rawToken = authenticationService.createToken(supervisor1.getAccount());
        Cookie loggedOutCookie = new Cookie("access_token", rawToken);

        mockMvc.perform(post("/log-out").cookie(loggedOutCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", reg.getPublicId())
                        .cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-009",
            scenario = "Another supervisor attempts to view, approve, or reject a registration addressed to a different supervisor",
            roleSession = "Supervisor (SUPERVISOR), logged in as another supervisor",
            technique = Technique.ERROR_GUESSING,
            given = "Supervisor \"GV999202\" is logged in while student \"9990000201\" has a PENDING registration addressed to Supervisor \"GV999201\"",
            when = "Open \"/lecturer/supervisor-requests\" as Supervisor \"GV999202\" and call GET /api/teacher/advisor-registrations/{publicId}, PATCH /api/teacher/advisor-registrations/{publicId}/approve, and PATCH /api/teacher/advisor-registrations/{publicId}/reject targeting Supervisor \"GV999201\"'s registration",
            then = "Student \"9990000201\" is not displayed in Supervisor \"GV999202\"'s list; all three APIs return HTTP 404 with code = 3022 and message \"Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập\", and the registration remains PENDING in the database"
    )
    void TC_SEC_009_anotherSupervisorCrossAccess_returns404AndKeepsPending() throws Exception {
        AdvisorRegistration reg = saveRegistration(
                student1, supervisor1, "Đơn thuộc Supervisor 1 không cho Supervisor 2 thao tác", RegistrationStatus.PENDING);

        mockMvc.perform(get("/api/teacher/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(supervisor2Cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.registrations", empty()));

        mockMvc.perform(get("/api/teacher/advisor-registrations/{publicId}", reg.getPublicId())
                        .cookie(supervisor2Cookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3022))
                .andExpect(jsonPath("$.message").value("Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập"));

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/approve", reg.getPublicId())
                        .cookie(supervisor2Cookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3022))
                .andExpect(jsonPath("$.message").value("Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập"));

        mockMvc.perform(patch("/api/teacher/advisor-registrations/{publicId}/reject", reg.getPublicId())
                        .cookie(supervisor2Cookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3022))
                .andExpect(jsonPath("$.message").value("Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập"));

        AdvisorRegistration reloaded = advisorRegistrationRepository.findByPublicId(reg.getPublicId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(reloaded.getProcessedAt()).isNull();
    }
}
