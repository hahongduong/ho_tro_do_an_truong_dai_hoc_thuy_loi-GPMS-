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
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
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
import com.fasterxml.jackson.databind.ObjectMapper;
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
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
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
        name = "Student Supervisor Registration",
        sheet = "DangKyGVHD",
        requirement = "Verify that a student can register for a supervisor and update the registration (Student role)",
        description = "Verify viewing the overview, history and list of lecturers with remaining quota, creating and updating a supervisor registration, and access control",
        precondition = "An ongoing semester exists; the student has a thesis in the supervisor registration stage; supervisors have been assigned quotas in the semester")
class DangKyGVHDIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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

    private Semester ongoingSemester;
    private SemesterDeadline openDeadline;
    private Student student;
    private ThesisTopic studentTopic;
    private Teacher teacher1;
    private Teacher teacher2;
    private Teacher teacher3Full;
    private SemesterAdvisor advisor1;
    private SemesterAdvisor advisor2;
    private SemesterAdvisor advisor3Full;

    private Cookie studentCookie;
    private Cookie supervisorCookie;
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
            // Đảm bảo chỉ có đúng 1 học kỳ đang diễn ra trong transaction test
            for (Semester s : ongoingList) {
                s.setStartDate(LocalDate.now().minusYears(2));
                s.setEndDate(LocalDate.now().minusYears(1));
                s.setStatus(SemesterStatus.COMPLETED);
                semesterRepository.save(s);
            }
            ongoingSemester = Semester.builder()
                    .name("Học kỳ Kiểm thử ITC 2026-2027")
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

        Major major = majorRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Chưa có ngành học trong hệ thống"));

        AcademicTitle tsTitle = academicTitleRepository.findByAbbreviation("TS.").orElse(null);
        AcademicTitle thsTitle = academicTitleRepository.findByAbbreviation("ThS.").orElse(null);

        Role studentRole = roleRepository.findById("STUDENT").orElseThrow();
        Role supervisorRole = roleRepository.findById("SUPERVISOR").orElseThrow();
        Role hodRole = roleRepository.findById("HEAD_OF_MAJOR").orElseThrow();

        // Xóa dữ liệu test cũ (nếu còn sót từ lần chạy E2E trước) để luôn khởi tạo sạch trong transaction
        for (String code : List.of("9990000101")) {
            studentRepository.findAllByStudentCodeIn(Set.of(code)).forEach(existingStudent -> {
                advisorRegistrationRepository.findHistoryForStudentAndSemester(existingStudent.getId(), ongoingSemester.getId())
                        .forEach(advisorRegistrationRepository::delete);
                thesisTopicRepository.findByStudentIdAndSemesterId(existingStudent.getId(), ongoingSemester.getId())
                        .ifPresent(thesisTopicRepository::delete);
            });
        }
        advisorRegistrationRepository.flush();
        thesisTopicRepository.flush();

        Account studentAccount = accountRepository.findByEmail("itc.mock.sv.9990000101@gmail.com")
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .email("itc.mock.sv.9990000101@gmail.com")
                        .firstName("Nguyễn Minh")
                        .lastName("Khoa")
                        .phone("0989910101")
                        .status(true)
                        .roles(new HashSet<>(Set.of(studentRole)))
                        .build()));
        studentAccount.setStatus(true);
        studentAccount.setRoles(new HashSet<>(Set.of(studentRole)));
        studentAccount = accountRepository.save(studentAccount);

        Account finalStudentAccount = studentAccount;
        student = studentRepository.findAllByStudentCodeIn(Set.of("9990000101")).stream()
                .findFirst()
                .orElseGet(() -> studentRepository.save(Student.builder()
                        .studentCode("9990000101")
                        .batch("K64")
                        .className("64KTPM99")
                        .major(major)
                        .account(finalStudentAccount)
                        .build()));

        studentTopic = thesisTopicRepository.findByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId())
                .orElseGet(() -> thesisTopicRepository.save(ThesisTopic.builder()
                        .student(student)
                        .semester(ongoingSemester)
                        .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                        .status(TopicStatus.IN_PROGRESS)
                        .build()));
        studentTopic.setCurrentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        studentTopic.setStatus(TopicStatus.IN_PROGRESS);
        studentTopic.setLecturer(null);
        studentTopic.setAdvisorRegistration(null);
        studentTopic = thesisTopicRepository.save(studentTopic);

        teacher1 = upsertTestTeacher("GV999101", "itc.mock.gv.999101@tlu.edu.vn", "Nguyễn Văn", "An", "0989910201", tsTitle, major, supervisorRole);
        advisor1 = upsertSemesterAdvisor(ongoingSemester, teacher1, 5);

        teacher2 = upsertTestTeacher("GV999102", "itc.mock.gv.999102@tlu.edu.vn", "Trần Thị", "Bình", "0989910202", thsTitle, major, supervisorRole);
        advisor2 = upsertSemesterAdvisor(ongoingSemester, teacher2, 5);

        teacher3Full = upsertTestTeacher("GV999103", "itc.mock.gv.999103@tlu.edu.vn", "Lê Hoàng", "Cường", "0989910203", thsTitle, major, supervisorRole);
        advisor3Full = upsertSemesterAdvisor(ongoingSemester, teacher3Full, 0);

        Account hodAccount = accountRepository.findByEmail("itc.mock.hod.999104@tlu.edu.vn")
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .email("itc.mock.hod.999104@tlu.edu.vn")
                        .firstName("Phạm Quốc")
                        .lastName("Hùng")
                        .phone("0989910204")
                        .status(true)
                        .roles(new HashSet<>(Set.of(hodRole)))
                        .build()));

        studentCookie = new Cookie("access_token", authenticationService.createToken(student.getAccount()));
        supervisorCookie = new Cookie("access_token", authenticationService.createToken(teacher1.getAccount()));
        hodCookie = new Cookie("access_token", authenticationService.createToken(hodAccount));
    }

    private Teacher upsertTestTeacher(
            String teacherCode,
            String email,
            String firstName,
            String lastName,
            String phone,
            AcademicTitle title,
            Major major,
            Role supervisorRole
    ) {
        return teacherRepository.findByTeacherCode(teacherCode)
                .map(existing -> {
                    Account acc = existing.getAccount();
                    acc.setFirstName(firstName);
                    acc.setLastName(lastName);
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(Set.of(supervisorRole)));
                    accountRepository.save(acc);
                    existing.setAcademicTitle(title);
                    existing.setMajor(major);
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
                                    .roles(new HashSet<>(Set.of(supervisorRole)))
                                    .build()));
                    return teacherRepository.save(Teacher.builder()
                            .teacherCode(teacherCode)
                            .academicTitle(title)
                            .organization("Trường Đại học Thủy lợi")
                            .major(major)
                            .account(acc)
                            .build());
                });
    }

    private SemesterAdvisor upsertSemesterAdvisor(Semester semester, Teacher teacher, int maxStudents) {
        // Giải phóng các đơn cũ đang chiếm chỉ tiêu của giảng viên test trong transaction để chỉ tiêu đúng như thiết lập
        advisorRegistrationRepository.findAllWithDetailsBySemesterId(semester.getId()).stream()
                .filter(r -> r.getLecturer() != null && teacher.getId().equals(r.getLecturer().getId()))
                .forEach(advisorRegistrationRepository::delete);
        advisorRegistrationRepository.flush();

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

    // =========================================================================
    // FUNCTION 1: Xem tổng quan và lịch sử đăng ký GVHD
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "View Supervisor Registration Overview And History",
            description = "Verify that the overview and history are displayed when the student has no registration in the current semester and the deadline is open",
            procedure = "1. Log in as a Student.\n"
                    + "2. Open the \"Đăng ký GVHD\" screen.",
            expected = "GET /api/student/advisor-registrations/overview returns HTTP 200, code = 1000 (deadline status OPEN).\n"
                    + "GET /api/student/advisor-registrations/current returns HTTP 200, code = 1000.\n"
                    + "GET /api/student/advisor-registrations returns HTTP 200, code = 1000.\n"
                    + "The overview card shows supervisor \"Chưa có\" and registered thesis \"Chưa có\", and the \"Tạo đơn đăng ký GVHD\" button is enabled.\n"
                    + "The history table shows \"Chưa có đơn đăng ký nào trong học kỳ này.\".\n"
                    + "Student 9990000101 has a thesis in the supervisor registration stage and no registration in the current semester.",
            precondition = "The current semester is ongoing, supervisor assignment is not locked and the supervisor registration deadline is open; student 9990000101 has a thesis in the supervisor registration stage and no registration")
    void ITC001_viewOverviewAndHistory_whenOpenAndNoRegistration() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("OPEN"))
                .andExpect(jsonPath("$.data.mentorName").value(nullValue()))
                .andExpect(jsonPath("$.data.coMentorName").value(nullValue()))
                .andExpect(jsonPath("$.data.topicName").value(nullValue()))
                .andExpect(jsonPath("$.data.isAssignmentLocked").value(false));

        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", empty()));

        assertThat(studentTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "View Supervisor Registration Overview And History",
            description = "Verify that the registration button is disabled when the supervisor registration period of the current semester has ended",
            procedure = "1. Log in as a Student.\n"
                    + "2. Open the \"Đăng ký GVHD\" screen after the supervisor registration deadline has ended.",
            expected = "GET /api/student/advisor-registrations/overview returns HTTP 200, code = 1000 (deadline status CLOSED).\n"
                    + "The overview card shows deadline status \"Đã hết hạn\", and the \"Tạo đơn đăng ký GVHD\" button is disabled with the reason \"Đã hết thời hạn đăng ký GVHD\".",
            precondition = "The current semester is ongoing and the supervisor registration deadline has ended; student 9990000101 has no registration")
    void ITC002_viewOverview_whenDeadlineClosed() throws Exception {
        openDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        openDeadline.setEndDate(LocalDateTime.now().minusDays(1));
        openDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.save(openDeadline);

        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("CLOSED"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC448",
            function = "Xem tổng quan và lịch sử đăng ký GVHD",
            description = "Kiểm tra tổng quan trả về đủ thông tin cả GVHD chính và GV đồng hướng dẫn sau khi TBM chốt danh sách phân công",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. TBM đã chốt danh sách phân công GVHD và sinh viên 9990000101 được phân công GVHD chính Nguyễn Văn An và đồng hướng dẫn Trần Thị Bình.\n"
                    + "3. Gọi GET /api/student/advisor-registrations/overview.",
            expected = "HTTP 200, code = 1000, data.mentorName = \"Nguyễn Văn An\", data.coMentorName = \"Trần Thị Bình\", data.isAssignmentLocked = true.",
            precondition = "Học kỳ hiện tại đã khóa phân công GVHD; đề tài của sinh viên có cả lecturer và coLecturer"
    )
    void ITC448_viewOverview_whenLockedWithCoLecturer_returnsMentorAndCoMentor() throws Exception {
        ongoingSemester.setIsAdvisorAssignmentLocked(true);
        semesterRepository.saveAndFlush(ongoingSemester);

        studentTopic.setLecturer(teacher1);
        studentTopic.setCoLecturer(teacher2);
        studentTopic.setName("Đề tài có 2 giảng viên hướng dẫn");
        studentTopic.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        thesisTopicRepository.saveAndFlush(studentTopic);

        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.mentorName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data.coMentorName").value("Trần Thị Bình"))
                .andExpect(jsonPath("$.data.topicName").value("Đề tài có 2 giảng viên hướng dẫn"))
                .andExpect(jsonPath("$.data.isAssignmentLocked").value(true));
    }

    // =========================================================================
    // FUNCTION 2: Xem danh sách giảng viên có thể đăng ký
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "View Available Supervisor List",
            description = "Verify that the registration dialog lists lecturers with remaining quota and supports searching by code / name",
            procedure = "1. Log in as a Student and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click the \"Tạo đơn đăng ký GVHD\" button.\n"
                    + "3. Click the \"Chọn giảng viên hướng dẫn\" field to open the list and type lecturer code \"GV999101\" into the search box.",
            expected = "GET /api/student/advisor-registrations/advisors returns HTTP 200, code = 1000.\n"
                    + "The list shows the lecturer with remaining quota \"Nguyễn Văn An (GV999101)\" with the remaining quota and pending registration count, and does not show lecturers whose quota is full.",
            precondition = "The supervisor registration deadline of the current semester is open; lecturer \"Nguyễn Văn An\" (GV999101) has remaining quota; lecturer \"Lê Hoàng Cường\" (GV999103) has no remaining quota")
    void ITC003_getAvailableAdvisors_returnsOnlyAdvisorsWithRemainingQuota() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/advisors")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[*].teacherCode", hasItem("GV999101")))
                .andExpect(jsonPath("$.data[*].teacherCode", not(hasItem("GV999103"))));
    }

    // =========================================================================
    // FUNCTION 3: Tạo đơn đăng ký GVHD
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "Create Supervisor Registration",
            description = "Verify that a registration is created successfully when a lecturer with remaining quota is chosen and an expected thesis title is entered",
            procedure = "1. Log in as a Student and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click the \"Tạo đơn đăng ký GVHD\" button.\n"
                    + "3. Select lecturer \"Nguyễn Văn An (GV999101)\".\n"
                    + "4. Enter the thesis title \"Hệ thống quản lý đồ án tốt nghiệp thông minh\" and click \"Gửi đăng ký\".",
            expected = "POST /api/student/advisor-registrations returns HTTP 200, code = 1000.\n"
                    + "The notification \"Đăng ký giảng viên hướng dẫn thành công\" is shown.\n"
                    + "The history table has a row for lecturer \"Nguyễn Văn An\" with thesis \"Hệ thống quản lý đồ án tốt nghiệp thông minh\", status \"Chờ duyệt\" and a \"Sửa đơn\" button.\n"
                    + "The primary button on the overview card changes to \"Chỉnh sửa đơn đăng ký\".\n"
                    + "The registration of student 9990000101 in the current semester is stored with status PENDING, lecturer GV999101 and the entered thesis title.",
            precondition = "The supervisor registration deadline of the current semester is open; student 9990000101 is eligible and has no registration; lecturer \"Nguyễn Văn An\" (GV999101) has remaining quota")
    void ITC004_submitRegistration_withValidLecturerAndTopic_savesPendingRegistration() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án tốt nghiệp thông minh")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherCode").value("GV999101"))
                .andExpect(jsonPath("$.data.teacherName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data.topicName").value("Hệ thống quản lý đồ án tốt nghiệp thông minh"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.statusDescription").value("Chờ duyệt"));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(history.get(0).getLecturer().getTeacherCode()).isEqualTo("GV999101");
        assertThat(history.get(0).getTopicName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp thông minh");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "Create Supervisor Registration",
            description = "Verify that a registration is created successfully when the student leaves the expected thesis title empty",
            procedure = "1. Log in as a Student and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click the \"Tạo đơn đăng ký GVHD\" button.\n"
                    + "3. Select lecturer \"Nguyễn Văn An (GV999101)\", leave the \"Tên đề tài\" field empty and click \"Gửi đăng ký\".",
            expected = "POST /api/student/advisor-registrations with topicName = null returns HTTP 200, code = 1000.\n"
                    + "The notification \"Đăng ký giảng viên hướng dẫn thành công\" is shown.\n"
                    + "The history table shows the row of lecturer \"Nguyễn Văn An\" with \"Chưa có tên đề tài\" in the expected thesis title column and status \"Chờ duyệt\".\n"
                    + "The registration of student 9990000101 in the current semester is stored with status PENDING and an empty (null) thesis title.",
            precondition = "The supervisor registration deadline of the current semester is open; student 9990000101 is eligible and has no registration; lecturer \"Nguyễn Văn An\" (GV999101) has remaining quota")
    void ITC005_submitRegistration_withNullTopicName_savesPendingWithNullTopic() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName(null)
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data.topicName").value(nullValue()))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(history.get(0).getTopicName()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "Create Supervisor Registration",
            description = "Verify that the UI blocks the form submission when the student has not selected a supervisor",
            procedure = "1. Log in as a Student and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click the \"Tạo đơn đăng ký GVHD\" button.\n"
                    + "3. Do not select a supervisor, enter the thesis title \"Đề tài thử nghiệm\" and click \"Gửi đăng ký\".",
            expected = "POST /api/student/advisor-registrations is not called.\n"
                    + "The dialog shows the error \"Vui lòng chọn một giảng viên hướng dẫn từ danh sách.\".\n"
                    + "Student 9990000101 still has no registration in the current semester.",
            precondition = "The supervisor registration deadline of the current semester is open; student 9990000101 has no registration")
    void ITC006_submitRegistration_withoutTeacher_rejectedWithValidationMessage() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(null)
                .topicName("Đề tài thử nghiệm")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3046))
                .andExpect(jsonPath("$.message").value("Vui lòng chọn giảng viên hướng dẫn"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "Create Supervisor Registration",
            description = "Verify that a new registration is blocked when the lecturer's quota becomes full right before submitting",
            procedure = "1. Log in as a Student, open the \"Đăng ký GVHD\" screen and click \"Tạo đơn đăng ký GVHD\".\n"
                    + "2. Select lecturer \"Lê Hoàng Cường (GV999103)\" while the lecturer has 1 remaining slot (right after that the remaining quota drops to 0).\n"
                    + "3. Enter the thesis title \"Đề tài kiểm thử hết chỉ tiêu\" and click \"Gửi đăng ký\".",
            expected = "POST /api/student/advisor-registrations returns HTTP 400, code = 4000.\n"
                    + "The dialog shows the error \"Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này\".\n"
                    + "No new registration is created for student 9990000101 in the current semester.",
            precondition = "The supervisor registration deadline of the current semester is open; the quota of lecturer \"Lê Hoàng Cường\" (GV999103) becomes full right before the student submits")
    void ITC007_submitRegistration_whenAdvisorQuotaFull_returnsQuotaExceeded() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher3Full.getPublicId())
                .topicName("Đề tài kiểm thử hết chỉ tiêu")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Create Supervisor Registration",
            description = "Verify that a new registration is blocked when the supervisor registration period ends right before submitting",
            procedure = "1. Log in as a Student, open the \"Đăng ký GVHD\" screen and click \"Tạo đơn đăng ký GVHD\".\n"
                    + "2. Select lecturer \"Nguyễn Văn An (GV999101)\" and enter the thesis title \"Đề tài kiểm thử hết hạn\" (right after that the registration period ends).\n"
                    + "3. Click \"Gửi đăng ký\".",
            expected = "POST /api/student/advisor-registrations returns HTTP 403, code = 2001.\n"
                    + "The dialog shows the error \"Đợt đăng ký GVHD chưa mở hoặc đã hết hạn\".\n"
                    + "No new registration is created for student 9990000101 in the current semester.",
            precondition = "The student opens the dialog while the deadline is open, but the supervisor registration deadline ends before submitting")
    void ITC008_submitRegistration_whenDeadlineExpired_returnsForbidden() throws Exception {
        openDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        openDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        semesterDeadlineRepository.save(openDeadline);

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đề tài kiểm thử hết hạn")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Đợt đăng ký GVHD chưa mở hoặc đã hết hạn"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Create Supervisor Registration",
            description = "Verify that a new registration is blocked when the student already has a non-rejected registration in the semester",
            procedure = "1. Log in as a Student, open the \"Đăng ký GVHD\" screen while there is no registration and open the \"Tạo đơn đăng ký GVHD\" dialog.\n"
                    + "2. Select lecturer \"Nguyễn Văn An (GV999101)\" (meanwhile, in another session, the student has submitted a pending registration).\n"
                    + "3. Click \"Gửi đăng ký\".",
            expected = "POST /api/student/advisor-registrations returns HTTP 409, code = 1004.\n"
                    + "The dialog shows the error \"Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới\".\n"
                    + "Student 9990000101 still has exactly 1 registration in the current semester.",
            precondition = "Student 9990000101 already has 1 PENDING registration in the current semester before submitting")
    void ITC009_submitRegistration_whenActiveRegistrationAlreadyExists_returnsConflict() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đơn đã tạo trước đó")
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusMinutes(10))
                .build());

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đơn gửi trùng")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1004))
                .andExpect(jsonPath("$.message").value("Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).hasSize(1);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Create Supervisor Registration",
            description = "Verify that a student can create a new registration after the previous one was rejected by the lecturer",
            procedure = "1. Log in as a Student (the latest registration was rejected by lecturer \"Nguyễn Văn An\") and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click the \"Tạo đơn đăng ký mới\" button.\n"
                    + "3. Select lecturer \"Trần Thị Bình (GV999102)\", enter the thesis title \"Ứng dụng AI phân tích dữ liệu học tập\" and click \"Gửi đăng ký\".",
            expected = "POST /api/student/advisor-registrations returns HTTP 200, code = 1000.\n"
                    + "The notification \"Đăng ký giảng viên hướng dẫn thành công\" is shown.\n"
                    + "The history table shows 2 rows: the newest one for lecturer \"Trần Thị Bình\" with status \"Chờ duyệt\" and the older one for lecturer \"Nguyễn Văn An\" with status \"Đã từ chối\".\n"
                    + "Student 9990000101 has 2 registration history records in the current semester (1 REJECTED and 1 new PENDING).",
            precondition = "The supervisor registration deadline of the current semester is open; the previous registration of student 9990000101 is REJECTED; lecturer \"Trần Thị Bình\" (GV999102) has remaining quota")
    void ITC010_submitRegistration_afterPreviousRejected_createsNewPendingRegistration() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài lần 1 bị từ chối")
                .status(RegistrationStatus.REJECTED)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .processedAt(LocalDateTime.now().minusHours(1))
                .build());

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher2.getPublicId())
                .topicName("Ứng dụng AI phân tích dữ liệu học tập")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherName").value("Trần Thị Bình"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].teacherName").value("Trần Thị Bình"))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data[1].teacherName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data[1].status").value("REJECTED"));
    }

    // =========================================================================
    // FUNCTION 4: Cập nhật đơn đăng ký GVHD
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC011",
            function = "Update Supervisor Registration",
            description = "Verify that a pending registration is updated successfully when the supervisor and thesis title are changed",
            procedure = "1. Log in as a Student with a \"Chờ duyệt\" registration to lecturer \"Nguyễn Văn An\" and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click the \"Sửa đơn\" button on the pending registration row.\n"
                    + "3. Change the lecturer to \"Trần Thị Bình (GV999102)\", change the thesis title to \"Hệ thống gợi ý lộ trình học tập cá nhân hóa\" and click \"Cập nhật đăng ký\".",
            expected = "PUT /api/student/advisor-registrations returns HTTP 200, code = 1000.\n"
                    + "The notification \"Cập nhật đơn đăng ký giảng viên hướng dẫn thành công\" is shown.\n"
                    + "The history table row is updated to lecturer \"Trần Thị Bình\", thesis title \"Hệ thống gợi ý lộ trình học tập cá nhân hóa\", status \"Chờ duyệt\".\n"
                    + "The PENDING registration of student 9990000101 in the current semester is updated to lecturer GV999102 and the new thesis title (no new record is created).",
            precondition = "The supervisor registration deadline of the current semester is open; student 9990000101 has 1 PENDING registration; lecturer \"Trần Thị Bình\" (GV999102) has remaining quota")
    void ITC011_updateRegistration_whenPending_updatesLecturerAndTopicInPlace() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài ban đầu trước khi sửa")
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusMinutes(30))
                .build());

        UpdateAdvisorRegistrationRequest req = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher2.getPublicId())
                .topicName("Hệ thống gợi ý lộ trình học tập cá nhân hóa")
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherCode").value("GV999102"))
                .andExpect(jsonPath("$.data.teacherName").value("Trần Thị Bình"))
                .andExpect(jsonPath("$.data.topicName").value("Hệ thống gợi ý lộ trình học tập cá nhân hóa"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getLecturer().getTeacherCode()).isEqualTo("GV999102");
        assertThat(history.get(0).getTopicName()).isEqualTo("Hệ thống gợi ý lộ trình học tập cá nhân hóa");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC012",
            function = "Update Supervisor Registration",
            description = "Verify that a pending registration is updated successfully when the expected thesis title is cleared",
            procedure = "1. Log in as a Student with a \"Chờ duyệt\" registration that has a thesis title and open the \"Đăng ký GVHD\" screen.\n"
                    + "2. Click the \"Chỉnh sửa đơn đăng ký\" button on the overview card.\n"
                    + "3. Keep the lecturer, clear the \"Tên đề tài\" field and click \"Cập nhật đăng ký\".",
            expected = "PUT /api/student/advisor-registrations with topicName = null returns HTTP 200, code = 1000.\n"
                    + "The notification \"Cập nhật đơn đăng ký giảng viên hướng dẫn thành công\" is shown.\n"
                    + "The history table row shows \"Chưa có tên đề tài\" in the expected thesis title column.\n"
                    + "The thesis title of the PENDING registration of student 9990000101 in the current semester is updated to null.",
            precondition = "The supervisor registration deadline of the current semester is open; student 9990000101 has a PENDING registration with a thesis title")
    void ITC012_updateRegistration_clearTopicName_setsTopicNameToNull() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài sẽ bị xóa trắng")
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusMinutes(30))
                .build());

        UpdateAdvisorRegistrationRequest req = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName(null)
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.topicName").value(nullValue()));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getTopicName()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC013",
            function = "Update Supervisor Registration",
            description = "Verify that updating is blocked when the lecturer approves the registration right before the student saves",
            procedure = "1. Log in as a Student with a \"Chờ duyệt\" registration, open the \"Đăng ký GVHD\" screen and click \"Sửa đơn\".\n"
                    + "2. While the update dialog is open, the lecturer approves the student's registration.\n"
                    + "3. The student changes the thesis title to \"Tên đề tài sửa muộn\" and clicks \"Cập nhật đăng ký\".",
            expected = "PUT /api/student/advisor-registrations returns HTTP 400, code = 4000.\n"
                    + "The dialog shows the error \"Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt\".\n"
                    + "The registration of student 9990000101 in the current semester keeps status TEACHER_APPROVED and the original thesis title.",
            precondition = "The student opens the edit dialog while the registration is PENDING, but the lecturer changes it to TEACHER_APPROVED before the student saves")
    void ITC013_updateRegistration_whenAlreadyApprovedByTeacher_returnsInvalidStatus() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài trước khi giảng viên duyệt")
                .status(RegistrationStatus.TEACHER_APPROVED)
                .submittedAt(LocalDateTime.now().minusMinutes(30))
                .processedAt(LocalDateTime.now().minusMinutes(5))
                .build());

        UpdateAdvisorRegistrationRequest req = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Tên đề tài sửa muộn")
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt"));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
        assertThat(history.get(0).getTopicName()).isEqualTo("Đề tài trước khi giảng viên duyệt");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC014",
            function = "Update Supervisor Registration",
            description = "Verify the displayed state when the lecturer has approved the registration and it is waiting for the Head of Major to finalize the list",
            procedure = "1. Log in as a Student whose registration was approved by the lecturer (TEACHER_APPROVED) while the Head of Major has not finalized the list.\n"
                    + "2. Open the \"Đăng ký GVHD\" screen.",
            expected = "GET /api/student/advisor-registrations/current and GET /api/student/advisor-registrations return HTTP 200, code = 1000.\n"
                    + "The overview card shows the disabled button \"Đang chờ TBM chốt danh sách\" with the reason \"GVHD đã duyệt, chờ Trưởng bộ môn thẩm định\".\n"
                    + "The history table row has status \"GVHD đã duyệt\" and no \"Sửa đơn\" button.",
            precondition = "Supervisor assignment of the current semester is not locked; student 9990000101 has a TEACHER_APPROVED registration")
    void ITC014_viewCurrentAndHistory_whenTeacherApprovedAndUnlocked() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài đã được GV duyệt sơ bộ")
                .status(RegistrationStatus.TEACHER_APPROVED)
                .submittedAt(LocalDateTime.now().minusMinutes(30))
                .processedAt(LocalDateTime.now().minusMinutes(5))
                .build());

        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("TEACHER_APPROVED"))
                .andExpect(jsonPath("$.data.statusDescription").value("GV đã chấp thuận"));

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[0].status").value("TEACHER_APPROVED"));
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-001 .. TC-SEC-004)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-001",
            scenario = "An unauthenticated user opens the student supervisor registration screen directly",
            roleSession = "Not logged in (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no login session (no access_token cookie)",
            when = "Open the path \"/student/registration\" of the Student portal directly",
            then = "GET /my-info returns HTTP 401, code = 2000; the UI redirects to \"/login\" automatically and does not show the supervisor registration screen")
    void TC_SEC_001_unauthenticatedAccess_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/api/student/advisor-registrations/current"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-002",
            scenario = "A supervisor opens the Student portal supervisor registration screen directly and calls the registration API",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Supervisor account (without the STUDENT role)",
            when = "Open the path \"/student/registration\" on the Student portal directly and send GET /api/student/advisor-registrations/current",
            then = "The UI blocks access with the message \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; the API returns HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"")
    void TC_SEC_002_supervisorRoleCallsStudentRegistrationApi_returns403() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(supervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-003",
            scenario = "A Head of Major calls the student-only APIs that create and update supervisor registrations",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Head of Major account (without the STUDENT role)",
            when = "Open the path \"/student/registration\" on the Student portal directly and call POST /api/student/advisor-registrations",
            then = "The UI blocks access to the student portal; POST /api/student/advisor-registrations returns HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"")
    void TC_SEC_003_hodRoleCallsStudentSubmitApi_returns403() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("TBM thử gửi đơn đăng ký như sinh viên")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(hodCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-004",
            scenario = "A student session with a logged-out token opens the supervisor registration screen",
            roleSession = "Student (STUDENT), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The student has logged out so the token is in the invalidated list, but the browser still sends the old access_token cookie",
            when = "Open the path \"/student/registration\" and call GET /api/student/advisor-registrations/current with the logged-out token",
            then = "The API returns HTTP 401, code = 2000; the UI redirects to \"/login\" and shows no supervisor registration data")
    void TC_SEC_004_loggedOutStudentToken_returns401() throws Exception {
        String rawToken = authenticationService.createToken(student.getAccount());
        Cookie loggedOutCookie = new Cookie("access_token", rawToken);

        mockMvc.perform(post("/log-out").cookie(loggedOutCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }
}
