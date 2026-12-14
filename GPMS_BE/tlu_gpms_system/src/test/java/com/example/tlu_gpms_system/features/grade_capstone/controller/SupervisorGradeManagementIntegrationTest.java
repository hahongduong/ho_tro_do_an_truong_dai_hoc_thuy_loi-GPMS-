package com.example.tlu_gpms_system.features.grade_capstone.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.InvalidateTokenRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Faculty;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.FacultyRepository;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationDetailRequest;
import com.example.tlu_gpms_system.features.grade_capstone.dto.request.EvaluationSheetRequest;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.entity.ThesisScore;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationDetailRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.EvaluationSheetRepository;
import com.example.tlu_gpms_system.features.grade_capstone.repository.ThesisScoreRepository;
import com.example.tlu_gpms_system.features.notification.entity.Notification;
import com.example.tlu_gpms_system.features.notification.repository.NotificationRepository;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaGroupRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationTemplateRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for Advisor Grading Management (Role: SUPERVISOR).
 *
 * Note: Intentionally NOT annotated with class-level @Transactional because
 * EvaluationSheetCommandServiceImpl uses Propagation.REQUIRES_NEW (createSheet, createThesisScore,
 * sendNotification) and SupervisorGradeServiceImpl registers TransactionSynchronization.afterCommit().
 * All test data is isolated per test method and cleaned up in strict reverse-FK order in @AfterEach.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Advisor Grading Management for Supervisor",
        sheet = "SupervisorGradeManagement",
        requirement = "Verify viewing advisor grading topic lists, opening grading sheets, viewing sheet details, saving drafts, submitting and resubmitting advisor grades, enforcing deadline locks and topic eligibility, and RBAC/IDOR enforcement for Supervisor",
        description = "Integration tests covering GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, POST /advisor-grade/sheet/{id}/submit, weighted score calculation, thesis_score synchronization, student notifications, deadline lock rules, and 401/403 security controls",
        precondition = "Active accounts exist for Supervisor (with and without teacher profile), Admin, and Student along with configured semesters, advisor rubric templates, thesis topics, and council defense deadlines"
)
class SupervisorGradeManagementIntegrationTest {

    private static final AtomicInteger PHONE_SEQ = new AtomicInteger((int) (System.nanoTime() % 6_000_000L) + 1_000_000);
    private static final UUID NON_EXISTENT_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private FacultyRepository facultyRepository;

    @Autowired
    private MajorRepository majorRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private DeadlineTemplateRepository deadlineTemplateRepository;

    @Autowired
    private SemesterDeadlineRepository semesterDeadlineRepository;

    @Autowired
    private EvaluationTemplateRepository evaluationTemplateRepository;

    @Autowired
    private EvaluationCriteriaGroupRepository evaluationCriteriaGroupRepository;

    @Autowired
    private EvaluationCriteriaRepository evaluationCriteriaRepository;

    @Autowired
    private ThesisTopicRepository thesisTopicRepository;

    @Autowired
    private EvaluationSheetRepository evaluationSheetRepository;

    @Autowired
    private EvaluationDetailRepository evaluationDetailRepository;

    @Autowired
    private ThesisScoreRepository thesisScoreRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private InvalidateTokenRepository invalidateTokenRepository;

    // Per-test tracking for deterministic cleanup in @AfterEach
    private String runTag;
    private int studentSeq;
    private int semesterYearOffset;
    private List<Long> createdAccountIds;
    private List<Long> createdTeacherIds;
    private List<Long> createdStudentIds;
    private List<Long> createdTopicIds;
    private List<Long> createdSemesterIds;
    private List<Long> createdTemplateIds;
    private List<Long> createdMajorIds;
    private List<Long> createdFacultyIds;
    private List<Long> createdDeadlineTemplateIds;
    private List<String> createdInvalidatedTokenIds;

    private Role supervisorRole;
    private Role studentRole;
    private Role adminRole;

    private Faculty testFaculty;
    private Major testMajor;

    private Account supervisorAccount;
    private Teacher supervisorTeacher;
    private String supervisorToken;
    private Cookie supervisorCookie;

    private Account otherSupervisorAccount;
    private Teacher otherSupervisorTeacher;
    private Cookie otherSupervisorCookie;

    private Account supervisorWithoutTeacherAccount;
    private Cookie supervisorWithoutTeacherCookie;

    private Account adminAccount;
    private Cookie adminCookie;

    private Account studentAccount;
    private Cookie studentCookie;

    private DeadlineTemplate councilDeadlineTemplate;

    // Primary test semester with active advisor rubric & future council defense deadline
    private Semester activeTestSemester;
    private EvaluationTemplate advisorTemplate;
    private EvaluationCriteria criteria1;
    private EvaluationCriteria criteria2;
    private SemesterDeadline activeCouncilDeadline;

    @BeforeEach
    void setUp() {
        runTag = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        studentSeq = 0;
        semesterYearOffset = 0;
        createdAccountIds = new ArrayList<>();
        createdTeacherIds = new ArrayList<>();
        createdStudentIds = new ArrayList<>();
        createdTopicIds = new ArrayList<>();
        createdSemesterIds = new ArrayList<>();
        createdTemplateIds = new ArrayList<>();
        createdMajorIds = new ArrayList<>();
        createdFacultyIds = new ArrayList<>();
        createdDeadlineTemplateIds = new ArrayList<>();
        createdInvalidatedTokenIds = new ArrayList<>();

        supervisorRole = getOrCreateRole("SUPERVISOR", "Giảng viên hướng dẫn");
        studentRole = getOrCreateRole("STUDENT", "Sinh viên");
        adminRole = getOrCreateRole("ADMIN", "Quản trị viên");

        testFaculty = facultyRepository.saveAndFlush(Faculty.builder()
                .code("FAC_" + runTag)
                .name("Khoa ITC " + runTag)
                .status(ActiveStatus.ACTIVE)
                .build());
        createdFacultyIds.add(testFaculty.getId());

        testMajor = majorRepository.saveAndFlush(Major.builder()
                .code("MAJ_" + runTag)
                .name("Công nghệ thông tin ITC " + runTag)
                .faculty(testFaculty)
                .status(ActiveStatus.ACTIVE)
                .build());
        createdMajorIds.add(testMajor.getId());

        supervisorAccount = createAccount("itc.grade.sup1." + runTag + "@tlu.edu.vn", "Nguyễn Văn", "Hướng", Set.of(supervisorRole));
        supervisorTeacher = createTeacher(supervisorAccount, "GV1_" + runTag);
        supervisorToken = issueToken(supervisorAccount);
        supervisorCookie = new Cookie("access_token", supervisorToken);

        otherSupervisorAccount = createAccount("itc.grade.sup2." + runTag + "@tlu.edu.vn", "Trần Thị", "Khác", Set.of(supervisorRole));
        otherSupervisorTeacher = createTeacher(otherSupervisorAccount, "GV2_" + runTag);
        otherSupervisorCookie = new Cookie("access_token", issueToken(otherSupervisorAccount));

        supervisorWithoutTeacherAccount = createAccount("itc.grade.notchr." + runTag + "@tlu.edu.vn", "Lê Văn", "KhôngHồSơ", Set.of(supervisorRole));
        supervisorWithoutTeacherCookie = new Cookie("access_token", issueToken(supervisorWithoutTeacherAccount));

        adminAccount = createAccount("itc.grade.admin." + runTag + "@tlu.edu.vn", "Phạm Thị", "Quản", Set.of(adminRole));
        adminCookie = new Cookie("access_token", issueToken(adminAccount));

        studentAccount = createAccount("itc.grade.svbase." + runTag + "@gmail.com", "Hoàng Văn", "Sinh", Set.of(studentRole));
        studentCookie = new Cookie("access_token", issueToken(studentAccount));

        councilDeadlineTemplate = deadlineTemplateRepository.findByCode(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE)
                .orElseGet(() -> {
                    DeadlineTemplate created = deadlineTemplateRepository.saveAndFlush(DeadlineTemplate.builder()
                            .code(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE)
                            .name("Tổ chức hội đồng bảo vệ")
                            .stage(DeadlineStage.DANH_GIA)
                            .orderIndex(8)
                            .build());
                    createdDeadlineTemplateIds.add(created.getId());
                    return created;
                });

        activeTestSemester = createTestSemester("Học kỳ chấm hướng dẫn " + runTag);
        TemplateBundle bundle = createAdvisorTemplateWithTwoCriteria(
                "Rubric Hướng dẫn ITC " + runTag,
                new BigDecimal("50.00"),
                new BigDecimal("50.00")
        );
        advisorTemplate = bundle.template();
        criteria1 = bundle.criteria1();
        criteria2 = bundle.criteria2();

        activeTestSemester.setAdvisorTemplate(advisorTemplate);
        activeTestSemester = semesterRepository.saveAndFlush(activeTestSemester);

        activeCouncilDeadline = createCouncilDeadline(
                activeTestSemester,
                LocalDateTime.now().plusDays(2).withNano(0),
                LocalDateTime.now().plusDays(10).withNano(0),
                DeadlineStatus.NOT_STARTED
        );
    }

    @AfterEach
    void tearDown() {
        // Delete ONLY records created by this test in strict reverse FK order
        if (!createdAccountIds.isEmpty()) {
            deleteByLongIds("DELETE FROM notification WHERE account_id IN (%s)", createdAccountIds);
        }
        if (!createdTopicIds.isEmpty()) {
            deleteByLongIds(
                    "DELETE FROM evaluation_detail WHERE sheet_id IN (SELECT id FROM evaluation_sheet WHERE thesis_topic_id IN (%s))",
                    createdTopicIds
            );
            deleteByLongIds("DELETE FROM evaluation_sheet WHERE thesis_topic_id IN (%s)", createdTopicIds);
            deleteByLongIds("DELETE FROM thesis_score WHERE thesis_topic_id IN (%s)", createdTopicIds);
        }
        if (!createdSemesterIds.isEmpty()) {
            deleteByLongIds("DELETE FROM semester_deadlines WHERE semester_id IN (%s)", createdSemesterIds);
            deleteByLongIds(
                    "UPDATE semester SET advisor_template_id = NULL, examiner_template_id = NULL, council_template_id = NULL WHERE id IN (%s)",
                    createdSemesterIds
            );
        }
        if (!createdTemplateIds.isEmpty()) {
            deleteByLongIds(
                    "UPDATE evaluation_template SET from_semester_id = NULL, to_semester_id = NULL WHERE id IN (%s)",
                    createdTemplateIds
            );
            deleteByLongIds(
                    "DELETE FROM evaluation_criteria WHERE criteria_group_id IN (SELECT id FROM evaluation_criteria_group WHERE template_id IN (%s))",
                    createdTemplateIds
            );
            deleteByLongIds("DELETE FROM evaluation_criteria_group WHERE template_id IN (%s)", createdTemplateIds);
            deleteByLongIds("DELETE FROM evaluation_template WHERE id IN (%s)", createdTemplateIds);
        }
        if (!createdTopicIds.isEmpty()) {
            deleteByLongIds("DELETE FROM thesis_topic WHERE id IN (%s)", createdTopicIds);
        }
        if (!createdStudentIds.isEmpty()) {
            deleteByLongIds("DELETE FROM student WHERE id IN (%s)", createdStudentIds);
        }
        if (!createdTeacherIds.isEmpty()) {
            deleteByLongIds("DELETE FROM teacher WHERE id IN (%s)", createdTeacherIds);
        }
        if (!createdMajorIds.isEmpty()) {
            deleteByLongIds("DELETE FROM major WHERE id IN (%s)", createdMajorIds);
        }
        if (!createdFacultyIds.isEmpty()) {
            deleteByLongIds("DELETE FROM faculty WHERE id IN (%s)", createdFacultyIds);
        }
        if (!createdSemesterIds.isEmpty()) {
            deleteByLongIds("DELETE FROM semester WHERE id IN (%s)", createdSemesterIds);
        }
        if (!createdDeadlineTemplateIds.isEmpty()) {
            deleteByLongIds("DELETE FROM deadline_templates WHERE id IN (%s)", createdDeadlineTemplateIds);
        }
        if (!createdInvalidatedTokenIds.isEmpty()) {
            String placeholders = createdInvalidatedTokenIds.stream().map(id -> "?").collect(Collectors.joining(","));
            jdbcTemplate.update(
                    "DELETE FROM invalidate_token WHERE id IN (" + placeholders + ")",
                    createdInvalidatedTokenIds.toArray()
            );
        }
        if (!createdAccountIds.isEmpty()) {
            deleteByLongIds("DELETE FROM user_role WHERE user_id IN (%s)", createdAccountIds);
            deleteByLongIds("DELETE FROM account WHERE id IN (%s)", createdAccountIds);
        }
    }

    private void deleteByLongIds(String sqlTemplate, List<Long> ids) {
        String placeholders = ids.stream().map(id -> "?").collect(Collectors.joining(","));
        jdbcTemplate.update(String.format(sqlTemplate, placeholders), ids.toArray());
    }

    // =========================================================================
    // DATA SEEDING HELPERS
    // =========================================================================

    private record TemplateBundle(EvaluationTemplate template, EvaluationCriteria criteria1, EvaluationCriteria criteria2) {
    }

    private String issueToken(Account account) {
        return transactionTemplate.execute(status -> {
            Account managed = accountRepository.findById(account.getId()).orElseThrow();
            return authenticationService.createToken(managed);
        });
    }

    private Role getOrCreateRole(String name, String description) {
        return roleRepository.findById(name).orElseGet(() -> {
            Role role = new Role();
            role.setName(name);
            role.setDescription(description);
            return roleRepository.saveAndFlush(role);
        });
    }

    private Account createAccount(String email, String firstName, String lastName, Set<Role> roles) {
        String phone = "098" + String.format("%07d", PHONE_SEQ.incrementAndGet());
        Account saved = accountRepository.saveAndFlush(Account.builder()
                .email(email)
                .firstName(firstName)
                .lastName(lastName)
                .phone(phone)
                .status(true)
                .roles(new HashSet<>(roles))
                .build());
        createdAccountIds.add(saved.getId());
        return saved;
    }

    private Teacher createTeacher(Account account, String teacherCode) {
        Teacher saved = teacherRepository.saveAndFlush(Teacher.builder()
                .teacherCode(teacherCode)
                .organization("Trường Đại học Thủy lợi")
                .major(testMajor)
                .account(account)
                .build());
        createdTeacherIds.add(saved.getId());
        return saved;
    }

    private Student createStudent(String studentCode, String firstName, String lastName) {
        studentSeq++;
        Account acc = createAccount(
                "itc.grade.stu" + studentSeq + "." + runTag + "@gmail.com",
                firstName,
                lastName,
                Set.of(studentRole)
        );
        Student saved = studentRepository.saveAndFlush(Student.builder()
                .studentCode(studentCode)
                .batch("K65")
                .className("65CNTT1")
                .major(testMajor)
                .account(acc)
                .build());
        createdStudentIds.add(saved.getId());
        return saved;
    }

    private Semester createTestSemester(String name) {
        semesterYearOffset++;
        int year = 2090 + semesterYearOffset;
        LocalDate start = LocalDate.of(year, 9, 1);
        LocalDate end = LocalDate.of(year, 12, 31);
        Semester saved = semesterRepository.saveAndFlush(Semester.builder()
                .name(name)
                .academicYear(year + "-" + (year + 1))
                .term("Học kỳ 1")
                .startDate(start)
                .endDate(end)
                .status(SemesterStatus.UPCOMING)
                .build());
        createdSemesterIds.add(saved.getId());
        return saved;
    }

    private SemesterDeadline createCouncilDeadline(Semester semester, LocalDateTime start, LocalDateTime end, DeadlineStatus status) {
        return semesterDeadlineRepository.saveAndFlush(SemesterDeadline.builder()
                .semester(semester)
                .template(councilDeadlineTemplate)
                .startDate(start)
                .endDate(end)
                .status(status)
                .build());
    }

    private TemplateBundle createAdvisorTemplateWithTwoCriteria(String name, BigDecimal weight1, BigDecimal weight2) {
        return createTemplateWithTwoCriteria(EvaluationType.ADVISOR, name, weight1, weight2);
    }

    private TemplateBundle createTemplateWithTwoCriteria(EvaluationType type, String name, BigDecimal weight1, BigDecimal weight2) {
        EvaluationTemplate template = evaluationTemplateRepository.saveAndFlush(EvaluationTemplate.builder()
                .type(type)
                .name(name)
                .createdBy(supervisorAccount)
                .updatedBy(supervisorAccount)
                .build());
        createdTemplateIds.add(template.getId());

        EvaluationCriteriaGroup g1 = evaluationCriteriaGroupRepository.saveAndFlush(EvaluationCriteriaGroup.builder()
                .template(template)
                .displayOrder(1)
                .name("Nội dung chuyên môn")
                .build());
        EvaluationCriteria c1 = evaluationCriteriaRepository.saveAndFlush(EvaluationCriteria.builder()
                .criteriaGroup(g1)
                .displayOrder(1)
                .name("Phân tích và thiết kế hệ thống")
                .weight(weight1)
                .build());

        EvaluationCriteriaGroup g2 = evaluationCriteriaGroupRepository.saveAndFlush(EvaluationCriteriaGroup.builder()
                .template(template)
                .displayOrder(2)
                .name("Trình bày báo cáo")
                .build());
        EvaluationCriteria c2 = evaluationCriteriaRepository.saveAndFlush(EvaluationCriteria.builder()
                .criteriaGroup(g2)
                .displayOrder(1)
                .name("Hình thức và bố cục quyển báo cáo")
                .weight(weight2)
                .build());

        return new TemplateBundle(template, c1, c2);
    }

    private ThesisTopic createTopic(Semester semester, Teacher mainSupervisor, String studentCode,
                                    String topicName, ThesisStage stage, TopicStatus status) {
        Student student = createStudent(studentCode, "Nguyễn Thị", "SV" + studentSeq);
        ThesisTopic saved = thesisTopicRepository.saveAndFlush(ThesisTopic.builder()
                .name(topicName)
                .student(student)
                .lecturer(mainSupervisor)
                .semester(semester)
                .currentStage(stage)
                .status(status)
                .build());
        createdTopicIds.add(saved.getId());
        return saved;
    }

    private UUID openSheetViaApi(UUID topicPublicId, Cookie cookie) throws Exception {
        MvcResult result = mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", topicPublicId).cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return UUID.fromString(root.path("data").path("sheetPublicId").asText());
    }

    private String toSheetJson(String generalComment, EvaluationDetailRequest... details) throws Exception {
        return objectMapper.writeValueAsString(EvaluationSheetRequest.builder()
                .generalComment(generalComment)
                .details(List.of(details))
                .build());
    }

    private EvaluationDetailRequest detail(UUID criteriaId, String score) {
        return EvaluationDetailRequest.builder()
                .criteriaId(criteriaId)
                .score(score != null ? new BigDecimal(score) : null)
                .build();
    }

    // =========================================================================
    // FUNCTIONAL TEST CASES (ITC001 .. ITC012)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "View Advisor Grading Topic List",
            description = "Verify that a Supervisor opens the Guiding Evaluation page, loads advisor grading topics for the selected semester matching the database, switches semesters, and handles non-existent semester IDs with HTTP 404 code 4041",
            procedure = "1. Log in as a Supervisor.\n"
                    + "2. Navigate to \"/lecturer/guiding-evaluation\".\n"
                    + "3. Switch to another semester via the \"Chọn học kỳ\" dropdown.\n"
                    + "4. Call GET /advisor-grade/topic with a non-existent semesterId.",
            expected = "1. The APIs GET /advisor-grade/topic and GET /report/supervisor-list return HTTP 200 with code = 1000.\n"
                    + "2. The returned item count and summary counts match the supervisor's thesis topics in the database for the current semester, and the UI displays \"Chọn năm học\", \"Chọn học kỳ\", search box, status tabs, and table.\n"
                    + "3. Switching \"Chọn học kỳ\" calls GET /advisor-grade/topic with the selected semesterId and returns HTTP 200 with code = 1000.\n"
                    + "4. Calling GET /advisor-grade/topic with a non-existent semesterId returns HTTP 404 with code = 4041 and message \"Không tìm thấy học kỳ yêu cầu\".",
            precondition = "1. An active Supervisor account with a linked teacher profile exists.\n"
                    + "2. At least one ongoing semester and one additional semester exist in the system."
    )
    void ITC001_viewAdvisorGradingTopicList_defaultSelectedAndMissingSemester() throws Exception {
        // Default call without semesterId loads current ongoing semester
        MvcResult defaultRes = mockMvc.perform(get("/advisor-grade/topic").cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.semesterId").isNotEmpty())
                .andExpect(jsonPath("$.data.items").isArray())
                .andReturn();
        assertThat(objectMapper.readTree(defaultRes.getResponse().getContentAsString())
                .path("data").path("summary").path("notStarted").asInt()).isGreaterThanOrEqualTo(0);

        // Seed 5 topics for supervisor across all sorting buckets + 1 topic belonging to another supervisor
        ThesisTopic submittedTopic = createTopic(activeTestSemester, supervisorTeacher, "215101_" + runTag,
                "Đề tài đã nộp", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic notReadyTopic = createTopic(activeTestSemester, supervisorTeacher, "215102_" + runTag,
                "Đề tài chưa duyệt báo cáo", ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic gradableB = createTopic(activeTestSemester, supervisorTeacher, "215104_" + runTag,
                "Đề tài chưa chấm B", ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        ThesisTopic gradableA = createTopic(activeTestSemester, supervisorTeacher, "215103_" + runTag,
                "Đề tài chưa chấm A", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic draftTopic = createTopic(activeTestSemester, supervisorTeacher, "215105_" + runTag,
                "Đề tài đang nháp", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        // Other supervisor's topic must NOT appear in supervisor's list
        createTopic(activeTestSemester, otherSupervisorTeacher, "215106_" + runTag,
                "Đề tài GV khác", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);

        // Make draftTopic -> DRAFT (1/2 criteria graded)
        UUID draftSheetId = openSheetViaApi(draftTopic.getPublicId(), supervisorCookie);
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", draftSheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Đang chấm dở", detail(criteria1.getPublicId(), "8.0"))))
                .andExpect(status().isOk());

        // Make submittedTopic -> SUBMITTED (8.0 & 9.0 -> 8.5)
        UUID submittedSheetId = openSheetViaApi(submittedTopic.getPublicId(), supervisorCookie);
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", submittedSheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Hoàn thành tốt",
                                detail(criteria1.getPublicId(), "8.0"),
                                detail(criteria2.getPublicId(), "9.0"))))
                .andExpect(status().isOk());

        // Call C1 for activeTestSemester and verify summary + exact sort order:
        // DRAFT -> NOT_STARTED (canGrade=true, sorted by studentCode) -> NOT_STARTED (canGrade=false) -> SUBMITTED
        MvcResult semRes = mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", activeTestSemester.getPublicId().toString())
                        .cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.semesterId").value(activeTestSemester.getPublicId().toString()))
                .andExpect(jsonPath("$.data.summary.notStarted").value(3))
                .andExpect(jsonPath("$.data.summary.draft").value(1))
                .andExpect(jsonPath("$.data.summary.submitted").value(1))
                .andExpect(jsonPath("$.data.items", hasSize(5)))
                .andExpect(jsonPath("$.data.items[0].topicPublicId").value(draftTopic.getPublicId().toString()))
                .andExpect(jsonPath("$.data.items[0].sheetStatus").value("DRAFT"))
                .andExpect(jsonPath("$.data.items[0].gradedCount").value(1))
                .andExpect(jsonPath("$.data.items[0].totalCriteria").value(2))
                .andExpect(jsonPath("$.data.items[0].advisorScore").value(nullValue()))
                .andExpect(jsonPath("$.data.items[0].canGrade").value(true))
                .andExpect(jsonPath("$.data.items[1].topicPublicId").value(gradableA.getPublicId().toString()))
                .andExpect(jsonPath("$.data.items[1].sheetStatus").value("NOT_STARTED"))
                .andExpect(jsonPath("$.data.items[1].canGrade").value(true))
                .andExpect(jsonPath("$.data.items[2].topicPublicId").value(gradableB.getPublicId().toString()))
                .andExpect(jsonPath("$.data.items[2].sheetStatus").value("NOT_STARTED"))
                .andExpect(jsonPath("$.data.items[2].canGrade").value(true))
                .andExpect(jsonPath("$.data.items[3].topicPublicId").value(notReadyTopic.getPublicId().toString()))
                .andExpect(jsonPath("$.data.items[3].sheetStatus").value("NOT_STARTED"))
                .andExpect(jsonPath("$.data.items[3].canGrade").value(false))
                .andExpect(jsonPath("$.data.items[3].readonlyReason").value("TOPIC_NOT_READY"))
                .andExpect(jsonPath("$.data.items[4].topicPublicId").value(submittedTopic.getPublicId().toString()))
                .andExpect(jsonPath("$.data.items[4].sheetStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.items[4].gradedCount").value(2))
                .andExpect(jsonPath("$.data.items[4].totalCriteria").value(2))
                .andReturn();

        JsonNode submittedItem = objectMapper.readTree(semRes.getResponse().getContentAsString())
                .path("data").path("items").get(4);
        assertThat(new BigDecimal(submittedItem.path("advisorScore").asText())).isEqualByComparingTo("8.5");
        assertThat(submittedItem.path("lockAt").asText()).isNotBlank();

        // Missing semester -> 404 / 4041
        mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", NON_EXISTENT_UUID.toString())
                        .cookie(supervisorCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(4041))
                .andExpect(jsonPath("$.message").value("Không tìm thấy học kỳ yêu cầu"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "Validate Missing Resources And Score Input Format",
            description = "Verify that non-existent topic or sheet IDs return HTTP 404 (codes 3049 and 3115) and invalid score payloads return HTTP 400 code 4000 without modifying the database",
            procedure = "1. Log in as a Supervisor.\n"
                    + "2. Call POST /advisor-grade/topic/{nonExistentId}/sheet, and GET, PUT, and POST /submit on /advisor-grade/sheet/{nonExistentId}.\n"
                    + "3. Call PUT /advisor-grade/sheet/{sheetId} and POST /advisor-grade/sheet/{sheetId}/submit with null details, null criteriaId, negative score (-0.5), score over 10 (10.5), and score with 2 decimals (8.55).",
            expected = "1. Opening a sheet for a non-existent topic returns HTTP 404 with code = 3049 and message \"Không tìm thấy đề tài đồ án\".\n"
                    + "2. Accessing a non-existent sheet via GET, PUT, or POST /submit returns HTTP 404 with code = 3115 and message \"Không tìm thấy phiếu chấm\".\n"
                    + "3. Invalid request payloads return HTTP 400 with code = 4000 and exact messages \"Danh sách điểm tiêu chí không được để trống\", \"Mã tiêu chí không được để trống\", and \"Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân\".\n"
                    + "4. No records are created or modified in evaluation_sheet in the database.",
            precondition = "1. An active Supervisor account with a linked teacher profile exists in the system."
    )
    void ITC002_missingResourcesAndBeanValidation_return404And400() throws Exception {
        long sheetCountBefore = evaluationSheetRepository.count();

        // 404 missing topic (C2)
        mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", NON_EXISTENT_UUID).cookie(supervisorCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3049))
                .andExpect(jsonPath("$.message").value("Không tìm thấy đề tài đồ án"));

        // 404 missing sheet (C3, C4, C5)
        String validBody = toSheetJson("Nhận xét", detail(criteria1.getPublicId(), "8.5"));
        mockMvc.perform(get("/advisor-grade/sheet/{sheetId}", NON_EXISTENT_UUID).cookie(supervisorCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3115))
                .andExpect(jsonPath("$.message").value("Không tìm thấy phiếu chấm"));
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", NON_EXISTENT_UUID)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3115))
                .andExpect(jsonPath("$.message").value("Không tìm thấy phiếu chấm"));
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", NON_EXISTENT_UUID)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3115))
                .andExpect(jsonPath("$.message").value("Không tìm thấy phiếu chấm"));

        // 400 details = null
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", NON_EXISTENT_UUID)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"generalComment\":\"ok\",\"details\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Danh sách điểm tiêu chí không được để trống"));

        // 400 criteriaId = null
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", NON_EXISTENT_UUID)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"generalComment\":\"ok\",\"details\":[{\"criteriaId\":null,\"score\":8.0}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Mã tiêu chí không được để trống"));

        // 400 invalid score values: -0.5, 10.5, 8.55 on both PUT and POST /submit
        for (String badScore : List.of("-0.5", "10.5", "8.55")) {
            String badBody = toSheetJson("ok", detail(criteria1.getPublicId(), badScore));
            mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", NON_EXISTENT_UUID)
                            .cookie(supervisorCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(4000))
                    .andExpect(jsonPath("$.message").value("Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân"));

            mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", NON_EXISTENT_UUID)
                            .cookie(supervisorCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(4000))
                    .andExpect(jsonPath("$.message").value("Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân"));
        }

        assertThat(evaluationSheetRepository.count()).isEqualTo(sheetCountBefore);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "Open Advisor Grading Sheet",
            description = "Verify that a Supervisor opens an advisor grading sheet for an eligible Stage 4 topic, creates a DRAFT sheet bound to the semester advisor rubric, and receives the same sheet idempotently on repeated opens",
            procedure = "1. Log in as the assigned main Supervisor.\n"
                    + "2. Click \"Chấm điểm\" to call POST /advisor-grade/topic/{topicId}/sheet for an IN_PROGRESS topic at STAGE_4_REPORT_APPROVED.\n"
                    + "3. Call POST /advisor-grade/topic/{topicId}/sheet a second time for the same topic.",
            expected = "1. The first call returns HTTP 200 with code = 1000, status = DRAFT, gradedCount = 0, totalCriteria = 2, totalScore = null, advisorScore = null, canEdit = true, and rubric groups sorted by displayOrder with weights and maxScores.\n"
                    + "2. Exactly one evaluation_sheet record of type ADVISOR with status DRAFT is persisted in the database.\n"
                    + "3. The second call returns HTTP 200 with the exact same sheetPublicId and creates no duplicate record in evaluation_sheet.",
            precondition = "1. An IN_PROGRESS thesis topic at STAGE_4_REPORT_APPROVED is assigned to the Supervisor.\n"
                    + "2. The semester has an assigned advisor rubric template and an active council defense deadline in the future."
    )
    void ITC003_openSheet_stage4EligibleAndIdempotent() throws Exception {
        ThesisTopic topic = createTopic(activeTestSemester, supervisorTeacher, "215201_" + runTag,
                "Xây dựng hệ thống quản lý đồ án", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);

        MvcResult firstRes = mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", topic.getPublicId())
                        .cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.gradedCount").value(0))
                .andExpect(jsonPath("$.data.totalCriteria").value(2))
                .andExpect(jsonPath("$.data.totalScore").value(nullValue()))
                .andExpect(jsonPath("$.data.advisorScore").value(nullValue()))
                .andExpect(jsonPath("$.data.canEdit").value(true))
                .andExpect(jsonPath("$.data.readonlyReason").value(nullValue()))
                .andExpect(jsonPath("$.data.template.publicId").value(advisorTemplate.getPublicId().toString()))
                .andExpect(jsonPath("$.data.groups", hasSize(2)))
                .andExpect(jsonPath("$.data.groups[0].displayOrder").value(1))
                .andExpect(jsonPath("$.data.groups[1].displayOrder").value(2))
                .andExpect(jsonPath("$.data.deadline.locked").value(false))
                .andReturn();

        JsonNode firstData = objectMapper.readTree(firstRes.getResponse().getContentAsString()).path("data");
        String sheetPublicId = firstData.path("sheetPublicId").asText();
        assertThat(new BigDecimal(firstData.path("groups").get(0).path("criteria").get(0).path("weight").asText()))
                .isEqualByComparingTo("50");
        assertThat(new BigDecimal(firstData.path("groups").get(0).path("criteria").get(0).path("maxScore").asText()))
                .isEqualByComparingTo("5");

        List<EvaluationSheet> dbSheets = evaluationSheetRepository.findAllByThesisTopicId(topic.getId());
        assertThat(dbSheets).hasSize(1);
        assertThat(dbSheets.get(0).getType()).isEqualTo(EvaluationType.ADVISOR);
        assertThat(dbSheets.get(0).getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);

        // Idempotent second call returns identical sheetPublicId and does not duplicate DB row
        mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", topic.getPublicId()).cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.sheetPublicId").value(sheetPublicId));

        assertThat(evaluationSheetRepository.findAllByThesisTopicId(topic.getId())).hasSize(1);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "Open Advisor Grading Sheet",
            description = "Verify eligibility, rubric assignment, and council deadline rules when opening a new advisor grading sheet, including readonly reason priority",
            procedure = "1. Log in as the assigned main Supervisor.\n"
                    + "2. Open a sheet for an IN_PROGRESS topic at STAGE_5_REVIEW_PASSED.\n"
                    + "3. Attempt to open new sheets for topics at STAGE_3_OUTLINE_APPROVED, DISQUALIFIED, and CANCELLED.\n"
                    + "4. Attempt to open a new sheet in a semester without an advisor rubric template and in a semester with an expired council defense deadline.\n"
                    + "5. Query GET /advisor-grade/topic for each semester to verify canGrade and readonlyReason priority.",
            expected = "1. Opening a sheet for STAGE_5_REVIEW_PASSED returns HTTP 200 with status = DRAFT.\n"
                    + "2. STAGE_3_OUTLINE_APPROVED, DISQUALIFIED, and CANCELLED topics are rejected with HTTP 409 code = 3117 and message \"Đề tài chưa được duyệt báo cáo, đã bảo vệ xong hoặc không còn trong quá trình thực hiện, không thể chấm điểm\".\n"
                    + "3. A semester without an advisor rubric returns HTTP 409 code = 3116 and message \"Học kỳ chưa có rubric áp dụng cho phiếu hướng dẫn\".\n"
                    + "4. A semester past the council defense deadline returns HTTP 403 code = 3168 and message \"Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn\".\n"
                    + "5. No evaluation_sheet records are created for rejected topics, and GET /advisor-grade/topic reports accurate readonlyReason values with TOPIC_DISQUALIFIED taking priority over GRADING_LOCKED and TEMPLATE_NOT_ASSIGNED.",
            precondition = "1. The Supervisor owns topics across eligible, not-ready, disqualified, and cancelled states.\n"
                    + "2. Additional test semesters exist without an advisor rubric and with an expired council defense deadline."
    )
    void ITC004_openSheet_eligibilityRubricAndLockRules() throws Exception {
        // STAGE_5_REVIEW_PASSED is eligible -> 200
        ThesisTopic stage5Topic = createTopic(activeTestSemester, supervisorTeacher, "215301_" + runTag,
                "Đề tài giai đoạn 5", ThesisStage.STAGE_5_REVIEW_PASSED, TopicStatus.IN_PROGRESS);
        mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", stage5Topic.getPublicId()).cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));

        // Ineligible topics in activeTestSemester -> 409 / 3117
        ThesisTopic stage3Topic = createTopic(activeTestSemester, supervisorTeacher, "215302_" + runTag,
                "Đề tài giai đoạn 3", ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic disqualifiedTopic = createTopic(activeTestSemester, supervisorTeacher, "215303_" + runTag,
                "Đề tài đình chỉ", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.DISQUALIFIED);
        ThesisTopic cancelledTopic = createTopic(activeTestSemester, supervisorTeacher, "215304_" + runTag,
                "Đề tài đã hủy", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.CANCELLED);

        for (ThesisTopic ineligible : List.of(stage3Topic, disqualifiedTopic, cancelledTopic)) {
            mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", ineligible.getPublicId()).cookie(supervisorCookie))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value(3117))
                    .andExpect(jsonPath("$.message").value(
                            "Đề tài chưa được duyệt báo cáo, đã bảo vệ xong hoặc không còn trong quá trình thực hiện, không thể chấm điểm"));
            assertThat(evaluationSheetRepository.findAllByThesisTopicId(ineligible.getId())).isEmpty();
        }

        // Semester without advisor template -> 409 / 3116
        Semester noTemplateSem = createTestSemester("Học kỳ không rubric " + runTag);
        ThesisTopic noTemplateTopic = createTopic(noTemplateSem, supervisorTeacher, "215305_" + runTag,
                "Đề tài chưa có rubric", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", noTemplateTopic.getPublicId()).cookie(supervisorCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3116))
                .andExpect(jsonPath("$.message").value("Học kỳ chưa có rubric áp dụng cho phiếu hướng dẫn"));
        assertThat(evaluationSheetRepository.findAllByThesisTopicId(noTemplateTopic.getId())).isEmpty();

        mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", noTemplateSem.getPublicId().toString())
                        .cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].canGrade").value(false))
                .andExpect(jsonPath("$.data.items[0].readonlyReason").value("TEMPLATE_NOT_ASSIGNED"));

        // Semester with expired council defense deadline -> 403 / 3168 (plus priority check: TOPIC_DISQUALIFIED > GRADING_LOCKED > TEMPLATE_NOT_ASSIGNED)
        Semester lockedSem = createTestSemester("Học kỳ đã khóa " + runTag);
        lockedSem.setAdvisorTemplate(advisorTemplate);
        lockedSem = semesterRepository.saveAndFlush(lockedSem);
        createCouncilDeadline(
                lockedSem,
                LocalDateTime.now().minusDays(5).withNano(0),
                LocalDateTime.now().minusMinutes(10).withNano(0),
                DeadlineStatus.COMPLETED
        );
        ThesisTopic lockedTopic = createTopic(lockedSem, supervisorTeacher, "215306_" + runTag,
                "Đề tài quá hạn khóa", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic lockedDisqualifiedTopic = createTopic(lockedSem, supervisorTeacher, "215307_" + runTag,
                "Đề tài đình chỉ và quá hạn", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.DISQUALIFIED);

        mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", lockedTopic.getPublicId()).cookie(supervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3168))
                .andExpect(jsonPath("$.message").value(
                        "Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn"));
        assertThat(evaluationSheetRepository.findAllByThesisTopicId(lockedTopic.getId())).isEmpty();

        MvcResult lockedListRes = mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", lockedSem.getPublicId().toString())
                        .cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andReturn();
        JsonNode lockedItems = objectMapper.readTree(lockedListRes.getResponse().getContentAsString()).path("data").path("items");
        for (JsonNode item : lockedItems) {
            if (item.path("topicPublicId").asText().equals(lockedTopic.getPublicId().toString())) {
                assertThat(item.path("readonlyReason").asText()).isEqualTo("GRADING_LOCKED");
            } else if (item.path("topicPublicId").asText().equals(lockedDisqualifiedTopic.getPublicId().toString())) {
                assertThat(item.path("readonlyReason").asText()).isEqualTo("TOPIC_DISQUALIFIED");
            }
        }
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "View Advisor Grading Sheet Detail",
            description = "Verify that GET /advisor-grade/sheet/{sheetId} returns full student, topic, evaluator, rubric, and saved score details for an ADVISOR sheet, and returns HTTP 404 code 3115 for a non-ADVISOR sheet type",
            procedure = "1. Log in as the assigned main Supervisor.\n"
                    + "2. Open an advisor grading sheet and save a draft score for one criterion and a general comment.\n"
                    + "3. Call GET /advisor-grade/sheet/{sheetId} on the advisor sheet.\n"
                    + "4. Call GET /advisor-grade/sheet/{examinerSheetId} on an EXAMINER sheet assigned to the same teacher.",
            expected = "1. GET on the advisor sheet returns HTTP 200 with code = 1000, accurate topic/student/evaluator/template metadata, grouped criteria showing 8.5 on criterion 1 and null on criterion 2, gradedCount = 1, totalCriteria = 2, and canEdit = true.\n"
                    + "2. GET on the EXAMINER sheet returns HTTP 404 with code = 3115 and message \"Không tìm thấy phiếu chấm\".",
            precondition = "1. An eligible thesis topic has an open ADVISOR grading sheet with one draft criterion score.\n"
                    + "2. An EXAMINER grading sheet exists for the same teacher to verify sheet-type isolation."
    )
    void ITC005_getSheetDetail_returnsFullMetadataAndRejectsNonAdvisorType() throws Exception {
        ThesisTopic topic = createTopic(activeTestSemester, supervisorTeacher, "215401_" + runTag,
                "Nghiên cứu học máy trong phân tích dữ liệu", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        UUID sheetId = openSheetViaApi(topic.getPublicId(), supervisorCookie);

        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Đang đánh giá sơ bộ", detail(criteria1.getPublicId(), "8.5"))))
                .andExpect(status().isOk());

        MvcResult detailRes = mockMvc.perform(get("/advisor-grade/sheet/{sheetId}", sheetId).cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.sheetPublicId").value(sheetId.toString()))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.topic.publicId").value(topic.getPublicId().toString()))
                .andExpect(jsonPath("$.data.topic.name").value("Nghiên cứu học máy trong phân tích dữ liệu"))
                .andExpect(jsonPath("$.data.student.studentCode").value("215401_" + runTag))
                .andExpect(jsonPath("$.data.student.majorName").value(testMajor.getName()))
                .andExpect(jsonPath("$.data.evaluator.teacherCode").value(supervisorTeacher.getTeacherCode()))
                .andExpect(jsonPath("$.data.evaluator.organization").value("Trường Đại học Thủy lợi"))
                .andExpect(jsonPath("$.data.template.name").value(advisorTemplate.getName()))
                .andExpect(jsonPath("$.data.generalComment").value("Đang đánh giá sơ bộ"))
                .andExpect(jsonPath("$.data.gradedCount").value(1))
                .andExpect(jsonPath("$.data.totalCriteria").value(2))
                .andExpect(jsonPath("$.data.canEdit").value(true))
                .andExpect(jsonPath("$.data.deadline.locked").value(false))
                .andReturn();

        JsonNode groups = objectMapper.readTree(detailRes.getResponse().getContentAsString()).path("data").path("groups");
        assertThat(new BigDecimal(groups.get(0).path("criteria").get(0).path("score").asText())).isEqualByComparingTo("8.5");
        assertThat(groups.get(1).path("criteria").get(0).path("score").isNull()).isTrue();

        // Seed an EXAMINER sheet for the same teacher -> advisor endpoint must reject with 404 / 3115
        TemplateBundle examinerBundle = createTemplateWithTwoCriteria(
                EvaluationType.EXAMINER, "Rubric Phản biện ITC " + runTag, new BigDecimal("50.00"), new BigDecimal("50.00"));
        EvaluationSheet examinerSheet = evaluationSheetRepository.saveAndFlush(EvaluationSheet.builder()
                .thesisTopic(topic)
                .evaluator(supervisorTeacher)
                .template(examinerBundle.template())
                .type(EvaluationType.EXAMINER)
                .status(EvaluationSheetStatus.DRAFT)
                .build());

        mockMvc.perform(get("/advisor-grade/sheet/{sheetId}", examinerSheet.getPublicId()).cookie(supervisorCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3115))
                .andExpect(jsonPath("$.message").value("Không tìm thấy phiếu chấm"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "Save Draft Advisor Grading Sheet",
            description = "Verify that PUT /advisor-grade/sheet/{sheetId} saves partial scores with optional blank comment, persists only non-null criteria details without writing thesis_score, and replaces details cleanly on subsequent saves",
            procedure = "1. Log in as the assigned main Supervisor and open a grading sheet.\n"
                    + "2. Click \"Lưu nháp\" to call PUT /advisor-grade/sheet/{sheetId} with criterion 1 = 8.5, criterion 2 = null, and whitespace-only comment.\n"
                    + "3. Call PUT /advisor-grade/sheet/{sheetId} a second time clearing criterion 1 (null), setting criterion 2 = 9.0, and entering comment \"  Bản nháp lần 2  \".\n"
                    + "4. Verify evaluation_sheet, evaluation_detail, thesis_score, and GET /advisor-grade/topic.",
            expected = "1. Both draft saves return HTTP 200 with code = 1000 and message \"Lưu nháp thành công\".\n"
                    + "2. After the first save, evaluation_sheet stays DRAFT with total_score = null and general_comment = null, evaluation_detail stores only criterion 1 (8.5), and no thesis_score row exists.\n"
                    + "3. After the second save, criterion 1 is deleted from evaluation_detail, criterion 2 is stored as 9.0, general_comment is trimmed to \"Bản nháp lần 2\", and GET /advisor-grade/topic shows status DRAFT with gradedCount = 1 and advisorScore = null.",
            precondition = "1. An eligible thesis topic has an open DRAFT advisor grading sheet before the council defense deadline."
    )
    void ITC006_saveDraft_partialSaveAndReplaceDetails() throws Exception {
        ThesisTopic topic = createTopic(activeTestSemester, supervisorTeacher, "215501_" + runTag,
                "Ứng dụng quản lý thư viện", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        UUID sheetId = openSheetViaApi(topic.getPublicId(), supervisorCookie);

        // Save draft #1: partial score + blank comment
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("   ",
                                detail(criteria1.getPublicId(), "8.5"),
                                detail(criteria2.getPublicId(), null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lưu nháp thành công"));

        EvaluationSheet sheetAfter1 = evaluationSheetRepository.findDetailByPublicId(sheetId).orElseThrow();
        assertThat(sheetAfter1.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(sheetAfter1.getTotalScore()).isNull();
        assertThat(sheetAfter1.getSubmittedAt()).isNull();
        assertThat(sheetAfter1.getGeneralComment()).isNull();

        List<EvaluationDetail> detailsAfter1 = evaluationDetailRepository.findBySheetId(sheetAfter1.getId());
        assertThat(detailsAfter1).hasSize(1);
        assertThat(detailsAfter1.get(0).getCriteria().getPublicId()).isEqualTo(criteria1.getPublicId());
        assertThat(detailsAfter1.get(0).getScore()).isEqualByComparingTo("8.5");
        assertThat(thesisScoreRepository.findByThesisTopicId(topic.getId())).isEmpty();

        // Save draft #2: clear criteria1, set criteria2 = 9.0, trimmed comment
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("  Bản nháp lần 2  ",
                                detail(criteria1.getPublicId(), null),
                                detail(criteria2.getPublicId(), "9.0"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lưu nháp thành công"));

        EvaluationSheet sheetAfter2 = evaluationSheetRepository.findDetailByPublicId(sheetId).orElseThrow();
        assertThat(sheetAfter2.getGeneralComment()).isEqualTo("Bản nháp lần 2");
        List<EvaluationDetail> detailsAfter2 = evaluationDetailRepository.findBySheetId(sheetAfter2.getId());
        assertThat(detailsAfter2).hasSize(1);
        assertThat(detailsAfter2.get(0).getCriteria().getPublicId()).isEqualTo(criteria2.getPublicId());
        assertThat(detailsAfter2.get(0).getScore()).isEqualByComparingTo("9.0");

        mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", activeTestSemester.getPublicId().toString())
                        .cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].sheetStatus").value("DRAFT"))
                .andExpect(jsonPath("$.data.items[0].gradedCount").value(1))
                .andExpect(jsonPath("$.data.items[0].advisorScore").value(nullValue()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "Save Draft Advisor Grading Sheet",
            description = "Verify that PUT /advisor-grade/sheet/{sheetId} rejects foreign criteria, duplicate criteria, and draft saves on an already SUBMITTED sheet without altering stored data",
            procedure = "1. Log in as the assigned main Supervisor, open a sheet, and save an initial draft score.\n"
                    + "2. Call PUT /advisor-grade/sheet/{sheetId} with a criterion belonging to another rubric template.\n"
                    + "3. Call PUT /advisor-grade/sheet/{sheetId} with duplicate criteriaId entries.\n"
                    + "4. Submit the sheet via POST /advisor-grade/sheet/{sheetId}/submit, then call PUT /advisor-grade/sheet/{sheetId} again.",
            expected = "1. Foreign criterion returns HTTP 400 with code = 3121 and message \"Tiêu chí không thuộc rubric của phiếu chấm\".\n"
                    + "2. Duplicate criteriaId returns HTTP 400 with code = 3122 and message \"Một tiêu chí bị gửi lên nhiều lần\".\n"
                    + "3. Calling PUT on a SUBMITTED sheet returns HTTP 409 with code = 3118 and message \"Phiếu đã nộp, không thể lưu nháp. Vui lòng nộp lại phiếu\".\n"
                    + "4. Database records in evaluation_sheet and evaluation_detail remain unchanged after each rejected call.",
            precondition = "1. An eligible thesis topic has an open advisor grading sheet and a second unrelated rubric template exists."
    )
    void ITC007_saveDraft_rejectsForeignDuplicateAndAlreadySubmitted() throws Exception {
        ThesisTopic topic = createTopic(activeTestSemester, supervisorTeacher, "215601_" + runTag,
                "Hệ thống quản lý học vụ", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        UUID sheetId = openSheetViaApi(topic.getPublicId(), supervisorCookie);

        // Save valid draft first
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Nháp ban đầu", detail(criteria1.getPublicId(), "8.0"))))
                .andExpect(status().isOk());

        TemplateBundle otherTemplate = createAdvisorTemplateWithTwoCriteria(
                "Rubric Khác ITC " + runTag, new BigDecimal("50.00"), new BigDecimal("50.00"));

        // Foreign criterion -> 400 / 3121
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Sai rubric", detail(otherTemplate.criteria1().getPublicId(), "7.0"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3121))
                .andExpect(jsonPath("$.message").value("Tiêu chí không thuộc rubric của phiếu chấm"));

        // Duplicate criterion -> 400 / 3122
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Trùng tiêu chí",
                                detail(criteria1.getPublicId(), "7.0"),
                                detail(criteria1.getPublicId(), "8.0"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3122))
                .andExpect(jsonPath("$.message").value("Một tiêu chí bị gửi lên nhiều lần"));

        EvaluationSheet sheetMid = evaluationSheetRepository.findDetailByPublicId(sheetId).orElseThrow();
        List<EvaluationDetail> detailsMid = evaluationDetailRepository.findBySheetId(sheetMid.getId());
        assertThat(detailsMid).hasSize(1);
        assertThat(detailsMid.get(0).getScore()).isEqualByComparingTo("8.0");

        // Submit sheet, then attempt saveDraft -> 409 / 3118
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Đạt yêu cầu",
                                detail(criteria1.getPublicId(), "8.0"),
                                detail(criteria2.getPublicId(), "9.0"))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Sửa bằng lưu nháp",
                                detail(criteria1.getPublicId(), "5.0"),
                                detail(criteria2.getPublicId(), "5.0"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3118))
                .andExpect(jsonPath("$.message").value("Phiếu đã nộp, không thể lưu nháp. Vui lòng nộp lại phiếu"));

        EvaluationSheet sheetFinal = evaluationSheetRepository.findDetailByPublicId(sheetId).orElseThrow();
        assertThat(sheetFinal.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(sheetFinal.getTotalScore()).isEqualByComparingTo("8.50000");
        assertThat(sheetFinal.getGeneralComment()).isEqualTo("Đạt yêu cầu");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Submit Advisor Grading Sheet",
            description = "Verify that submitting a complete advisor grading sheet calculates weighted totalScore, applies HALF_UP rounding to thesis_score.advisor_score, preserves thesis_topic.current_stage, and sends a score-free notification to the student",
            procedure = "1. Log in as the assigned main Supervisor and open a grading sheet with two 50% criteria.\n"
                    + "2. Click \"Nộp phiếu\" to call POST /advisor-grade/sheet/{sheetId}/submit with scores 7.5 and 7.0 and general comment \"  Sinh viên thực hiện tốt, cần bổ sung kiểm thử  \".\n"
                    + "3. Verify the API response, evaluation_sheet, thesis_score, thesis_topic, student notification, and GET /advisor-grade/topic.",
            expected = "1. POST /submit returns HTTP 200 with code = 1000, message \"Nộp phiếu thành công\", status = SUBMITTED, totalScore = 7.25, advisorScore = 7.3 (HALF_UP), trimmed generalComment, and non-null submittedAt.\n"
                    + "2. Database persists evaluation_sheet with status SUBMITTED and total_score = 7.25000, thesis_score with advisor_score = 7.3, and preserves thesis_topic.current_stage = STAGE_4_REPORT_APPROVED.\n"
                    + "3. One unread notification is created for the student containing \"Giảng viên hướng dẫn đã chấm điểm hướng dẫn cho đồ án\" without exposing numeric scores.\n"
                    + "4. GET /advisor-grade/topic reflects sheetStatus = SUBMITTED, advisorScore = 7.3, and summary.submitted = 1.",
            precondition = "1. An IN_PROGRESS thesis topic at STAGE_4_REPORT_APPROVED is assigned to the Supervisor in a semester with an advisor rubric (50% + 50%) and active council deadline."
    )
    void ITC008_submitSheet_calculatesHalfUpSyncsThesisScoreAndNotifiesStudent() throws Exception {
        ThesisTopic topic = createTopic(activeTestSemester, supervisorTeacher, "215701_" + runTag,
                "Hệ thống chấm điểm đồ án", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        UUID sheetId = openSheetViaApi(topic.getPublicId(), supervisorCookie);

        MvcResult submitRes = mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("  Sinh viên thực hiện tốt, cần bổ sung kiểm thử  ",
                                detail(criteria1.getPublicId(), "7.5"),
                                detail(criteria2.getPublicId(), "7.0"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp phiếu thành công"))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.gradedCount").value(2))
                .andExpect(jsonPath("$.data.totalCriteria").value(2))
                .andExpect(jsonPath("$.data.generalComment").value("Sinh viên thực hiện tốt, cần bổ sung kiểm thử"))
                .andExpect(jsonPath("$.data.submittedAt").isNotEmpty())
                .andReturn();

        JsonNode data = objectMapper.readTree(submitRes.getResponse().getContentAsString()).path("data");
        assertThat(new BigDecimal(data.path("totalScore").asText())).isEqualByComparingTo("7.25");
        assertThat(new BigDecimal(data.path("advisorScore").asText())).isEqualByComparingTo("7.3");

        // Verify evaluation_sheet in DB
        EvaluationSheet dbSheet = evaluationSheetRepository.findDetailByPublicId(sheetId).orElseThrow();
        assertThat(dbSheet.getStatus()).isEqualTo(EvaluationSheetStatus.SUBMITTED);
        assertThat(dbSheet.getTotalScore()).isEqualByComparingTo("7.25000");
        assertThat(dbSheet.getSubmittedAt()).isNotNull();
        assertThat(dbSheet.getGeneralComment()).isEqualTo("Sinh viên thực hiện tốt, cần bổ sung kiểm thử");

        // Verify thesis_score in DB
        ThesisScore dbScore = thesisScoreRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(dbScore.getAdvisorScore()).isEqualByComparingTo("7.3");

        // Verify thesis_topic stage and status preserved
        ThesisTopic dbTopic = thesisTopicRepository.findById(topic.getId()).orElseThrow();
        assertThat(dbTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);
        assertThat(dbTopic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);

        // Verify student notification persisted afterCommit (without raw score)
        List<Notification> notifications = notificationRepository.findNotifications(topic.getStudent().getAccount().getId(), null);
        assertThat(notifications).hasSize(1);
        assertThat(notifications.get(0).isRead()).isFalse();
        assertThat(notifications.get(0).getContent())
                .isEqualTo("Giảng viên hướng dẫn đã chấm điểm hướng dẫn cho đồ án \"Hệ thống chấm điểm đồ án\" của bạn.")
                .doesNotContain("7.3")
                .doesNotContain("7.25");

        // Verify C1 list shows SUBMITTED + advisorScore = 7.3
        MvcResult listRes = mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", activeTestSemester.getPublicId().toString())
                        .cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.submitted").value(1))
                .andExpect(jsonPath("$.data.items[0].sheetStatus").value("SUBMITTED"))
                .andReturn();
        JsonNode item = objectMapper.readTree(listRes.getResponse().getContentAsString()).path("data").path("items").get(0);
        assertThat(new BigDecimal(item.path("advisorScore").asText())).isEqualByComparingTo("7.3");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Submit Advisor Grading Sheet",
            description = "Verify that POST /advisor-grade/sheet/{sheetId}/submit rejects incomplete criteria, blank general comment, foreign criteria, and duplicate criteria without transitioning the sheet or creating thesis_score or notifications",
            procedure = "1. Log in as the assigned main Supervisor and open a grading sheet.\n"
                    + "2. Submit with only 1 of 2 criteria scored.\n"
                    + "3. Submit with all criteria scored but whitespace-only and null generalComment.\n"
                    + "4. Submit with a criterion from another template and with duplicate criteriaId entries.",
            expected = "1. Incomplete criteria returns HTTP 400 with code = 3119 and message \"Phải chấm đủ mọi tiêu chí trước khi nộp phiếu\".\n"
                    + "2. Blank or null general comment returns HTTP 400 with code = 3120 and message \"Vui lòng nhập nhận xét trước khi nộp phiếu\".\n"
                    + "3. Foreign criterion returns HTTP 400 with code = 3121 and duplicate criteriaId returns HTTP 400 with code = 3122.\n"
                    + "4. The sheet remains DRAFT in the database with total_score = null, no thesis_score record, and zero notifications for the student.",
            precondition = "1. An eligible thesis topic has an open DRAFT advisor grading sheet."
    )
    void ITC009_submitSheet_rejectsIncompleteBlankCommentForeignAndDuplicate() throws Exception {
        ThesisTopic topic = createTopic(activeTestSemester, supervisorTeacher, "215801_" + runTag,
                "Phân tích dữ liệu lớn", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        UUID sheetId = openSheetViaApi(topic.getPublicId(), supervisorCookie);
        TemplateBundle otherTemplate = createAdvisorTemplateWithTwoCriteria(
                "Rubric Khác Submit ITC " + runTag, new BigDecimal("50.00"), new BigDecimal("50.00"));

        // Incomplete criteria -> 400 / 3119
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Nhận xét đầy đủ",
                                detail(criteria1.getPublicId(), "8.0"),
                                detail(criteria2.getPublicId(), null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3119))
                .andExpect(jsonPath("$.message").value("Phải chấm đủ mọi tiêu chí trước khi nộp phiếu"));

        // Blank / null comment -> 400 / 3120
        for (String blankComment : new String[]{"   ", null}) {
            mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", sheetId)
                            .cookie(supervisorCookie)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(toSheetJson(blankComment,
                                    detail(criteria1.getPublicId(), "8.0"),
                                    detail(criteria2.getPublicId(), "8.5"))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(3120))
                    .andExpect(jsonPath("$.message").value("Vui lòng nhập nhận xét trước khi nộp phiếu"));
        }

        // Foreign criterion -> 400 / 3121
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Nhận xét",
                                detail(criteria1.getPublicId(), "8.0"),
                                detail(otherTemplate.criteria2().getPublicId(), "8.5"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3121))
                .andExpect(jsonPath("$.message").value("Tiêu chí không thuộc rubric của phiếu chấm"));

        // Duplicate criterion -> 400 / 3122
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Nhận xét",
                                detail(criteria1.getPublicId(), "8.0"),
                                detail(criteria1.getPublicId(), "8.5"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3122))
                .andExpect(jsonPath("$.message").value("Một tiêu chí bị gửi lên nhiều lần"));

        // Sheet remains DRAFT, no thesis_score, no notification
        EvaluationSheet dbSheet = evaluationSheetRepository.findDetailByPublicId(sheetId).orElseThrow();
        assertThat(dbSheet.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(dbSheet.getTotalScore()).isNull();
        assertThat(dbSheet.getSubmittedAt()).isNull();
        assertThat(thesisScoreRepository.findByThesisTopicId(topic.getId())).isEmpty();
        assertThat(notificationRepository.findNotifications(topic.getStudent().getAccount().getId(), null)).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Resubmit Submitted Advisor Grading Sheet",
            description = "Verify that a Supervisor can resubmit an already SUBMITTED advisor grading sheet before the council defense deadline to recalculate totalScore and thesis_score.advisor_score and notify the student of the update",
            procedure = "1. Log in as the assigned main Supervisor, open a sheet, and submit initial scores 7.5 and 7.0 with comment \"Nhận xét lần 1\".\n"
                    + "2. Inspect GET /advisor-grade/sheet/{sheetId} to confirm canEdit = true before deadline lock.\n"
                    + "3. Click \"Cập nhật điểm\" to call POST /advisor-grade/sheet/{sheetId}/submit with updated scores 9.0 and 8.5 and comment \"Nhận xét cập nhật lần 2\".",
            expected = "1. Before the lock deadline, the submitted sheet has canEdit = true.\n"
                    + "2. Resubmitting returns HTTP 200 with code = 1000, message \"Nộp phiếu thành công\", totalScore = 8.75, advisorScore = 8.8, and generalComment = \"Nhận xét cập nhật lần 2\".\n"
                    + "3. Database updates the existing evaluation_sheet and evaluation_detail rows in place (no duplicate sheet), updates thesis_score.advisor_score to 8.8, and sends a new student notification containing \"Giảng viên hướng dẫn đã cập nhật điểm hướng dẫn cho đồ án\".",
            precondition = "1. A SUBMITTED advisor grading sheet exists for an eligible topic before the council defense deadline."
    )
    void ITC010_resubmitSubmittedSheet_recalculatesAndSendsUpdateNotification() throws Exception {
        ThesisTopic topic = createTopic(activeTestSemester, supervisorTeacher, "215901_" + runTag,
                "Website thương mại điện tử", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        UUID sheetId = openSheetViaApi(topic.getPublicId(), supervisorCookie);

        // Initial submit: 7.5 & 7.0 -> 7.25 -> 7.3
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Nhận xét lần 1",
                                detail(criteria1.getPublicId(), "7.5"),
                                detail(criteria2.getPublicId(), "7.0"))))
                .andExpect(status().isOk());

        EvaluationSheet sheetAfterFirst = evaluationSheetRepository.findDetailByPublicId(sheetId).orElseThrow();
        LocalDateTime firstSubmittedAt = sheetAfterFirst.getSubmittedAt();

        // Still editable before lock
        mockMvc.perform(get("/advisor-grade/sheet/{sheetId}", sheetId).cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.canEdit").value(true));

        // Resubmit: 9.0 & 8.5 -> 8.75 -> 8.8
        MvcResult resubmitRes = mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", sheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Nhận xét cập nhật lần 2",
                                detail(criteria1.getPublicId(), "9.0"),
                                detail(criteria2.getPublicId(), "8.5"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nộp phiếu thành công"))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.generalComment").value("Nhận xét cập nhật lần 2"))
                .andReturn();

        JsonNode data = objectMapper.readTree(resubmitRes.getResponse().getContentAsString()).path("data");
        assertThat(new BigDecimal(data.path("totalScore").asText())).isEqualByComparingTo("8.75");
        assertThat(new BigDecimal(data.path("advisorScore").asText())).isEqualByComparingTo("8.8");

        // Verify updated in place in DB
        assertThat(evaluationSheetRepository.findAllByThesisTopicId(topic.getId())).hasSize(1);
        EvaluationSheet sheetAfterSecond = evaluationSheetRepository.findDetailByPublicId(sheetId).orElseThrow();
        assertThat(sheetAfterSecond.getId()).isEqualTo(sheetAfterFirst.getId());
        assertThat(sheetAfterSecond.getTotalScore()).isEqualByComparingTo("8.75000");
        assertThat(sheetAfterSecond.getSubmittedAt()).isAfterOrEqualTo(firstSubmittedAt);

        ThesisScore dbScore = thesisScoreRepository.findByThesisTopicId(topic.getId()).orElseThrow();
        assertThat(dbScore.getAdvisorScore()).isEqualByComparingTo("8.8");

        List<Notification> notifications = notificationRepository.findNotifications(topic.getStudent().getAccount().getId(), null);
        assertThat(notifications).hasSize(2);
        assertThat(notifications.stream().map(Notification::getContent))
                .contains(
                        "Giảng viên hướng dẫn đã chấm điểm hướng dẫn cho đồ án \"Website thương mại điện tử\" của bạn.",
                        "Giảng viên hướng dẫn đã cập nhật điểm hướng dẫn cho đồ án \"Website thương mại điện tử\" của bạn."
                );
    }

    @Test
    @IntegrationTestCase(
            id = "ITC011",
            function = "Enforce Grading Lock And Readonly Mode",
            description = "Verify that existing DRAFT and SUBMITTED sheets remain readable in readonly mode after the council defense deadline passes or when a topic becomes DISQUALIFIED, while draft saves and submissions are blocked",
            procedure = "1. Log in as the assigned main Supervisor, create a DRAFT sheet for Topic A and a SUBMITTED sheet for Topic B.\n"
                    + "2. Expire the semester council defense deadline.\n"
                    + "3. Call POST /advisor-grade/topic/{id}/sheet and GET /advisor-grade/sheet/{id} for both sheets, then attempt PUT and POST /submit.\n"
                    + "4. Restore the deadline to the future, mark Topic B as DISQUALIFIED, then call GET /advisor-grade/sheet/{id} and POST /submit.",
            expected = "1. After the deadline expires, POST /topic/{id}/sheet and GET /sheet/{id} still return HTTP 200 with canEdit = false, readonlyReason = GRADING_LOCKED, and deadline.locked = true.\n"
                    + "2. PUT and POST /submit while locked return HTTP 403 with code = 3168 and message \"Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn\", leaving database scores unchanged.\n"
                    + "3. When Topic B becomes DISQUALIFIED, GET /sheet/{id} returns HTTP 200 with canEdit = false and readonlyReason = TOPIC_DISQUALIFIED, while POST /submit returns HTTP 409 with code = 3117 and preserves thesis_score.advisor_score.",
            precondition = "1. Existing DRAFT and SUBMITTED advisor grading sheets belong to the Supervisor in a semester with a configurable council defense deadline."
    )
    void ITC011_gradingLockAndDisqualifiedReadonlyMode() throws Exception {
        ThesisTopic topicA = createTopic(activeTestSemester, supervisorTeacher, "216001_" + runTag,
                "Đề tài nháp trước khóa", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic topicB = createTopic(activeTestSemester, supervisorTeacher, "216002_" + runTag,
                "Đề tài đã nộp trước khóa", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);

        UUID draftSheetId = openSheetViaApi(topicA.getPublicId(), supervisorCookie);
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", draftSheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Nháp trước khóa", detail(criteria1.getPublicId(), "8.0"))))
                .andExpect(status().isOk());

        UUID submittedSheetId = openSheetViaApi(topicB.getPublicId(), supervisorCookie);
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", submittedSheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Đã nộp trước khóa",
                                detail(criteria1.getPublicId(), "8.5"),
                                detail(criteria2.getPublicId(), "8.5"))))
                .andExpect(status().isOk());

        // Expire council defense deadline
        activeCouncilDeadline.setStartDate(LocalDateTime.now().minusDays(3).withNano(0));
        activeCouncilDeadline.setEndDate(LocalDateTime.now().minusMinutes(5).withNano(0));
        activeCouncilDeadline.setStatus(DeadlineStatus.COMPLETED);
        activeCouncilDeadline = semesterDeadlineRepository.saveAndFlush(activeCouncilDeadline);

        // Both existing sheets remain viewable via C2 and C3 with canEdit=false & GRADING_LOCKED
        for (ThesisTopic topic : List.of(topicA, topicB)) {
            mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", topic.getPublicId()).cookie(supervisorCookie))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.canEdit").value(false))
                    .andExpect(jsonPath("$.data.readonlyReason").value("GRADING_LOCKED"))
                    .andExpect(jsonPath("$.data.deadline.locked").value(true));
        }
        mockMvc.perform(get("/advisor-grade/sheet/{sheetId}", draftSheetId).cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canEdit").value(false))
                .andExpect(jsonPath("$.data.readonlyReason").value("GRADING_LOCKED"));

        // Writes blocked with 403 / 3168
        String updateBody = toSheetJson("Thử sửa sau khóa",
                detail(criteria1.getPublicId(), "6.0"),
                detail(criteria2.getPublicId(), "6.0"));
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", draftSheetId)
                        .cookie(supervisorCookie).contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3168))
                .andExpect(jsonPath("$.message").value(
                        "Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn"));
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", draftSheetId)
                        .cookie(supervisorCookie).contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3168));
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", submittedSheetId)
                        .cookie(supervisorCookie).contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(3168));

        assertThat(thesisScoreRepository.findByThesisTopicId(topicB.getId()).orElseThrow().getAdvisorScore())
                .isEqualByComparingTo("8.5");

        // Restore future deadline, then mark Topic B as DISQUALIFIED
        activeCouncilDeadline.setEndDate(LocalDateTime.now().plusDays(5).withNano(0));
        activeCouncilDeadline.setStatus(DeadlineStatus.IN_PROGRESS);
        activeCouncilDeadline = semesterDeadlineRepository.saveAndFlush(activeCouncilDeadline);

        topicB.setStatus(TopicStatus.DISQUALIFIED);
        topicB = thesisTopicRepository.saveAndFlush(topicB);

        mockMvc.perform(get("/advisor-grade/sheet/{sheetId}", submittedSheetId).cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canEdit").value(false))
                .andExpect(jsonPath("$.data.readonlyReason").value("TOPIC_DISQUALIFIED"));

        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", submittedSheetId)
                        .cookie(supervisorCookie).contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3117));

        assertThat(thesisScoreRepository.findByThesisTopicId(topicB.getId()).orElseThrow().getAdvisorScore())
                .isEqualByComparingTo("8.5");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC012",
            function = "Boundary Score Values",
            description = "Verify that boundary criterion scores 0.0 and 10.0 are accepted when submitting advisor grading sheets and accurately stored in evaluation_sheet, thesis_score, and topic listings",
            procedure = "1. Log in as the assigned main Supervisor.\n"
                    + "2. Open and submit a sheet for Topic 1 with all criterion scores set to 0.0.\n"
                    + "3. Open and submit a sheet for Topic 2 with all criterion scores set to 10.0.\n"
                    + "4. Verify evaluation_sheet, thesis_score, and GET /advisor-grade/topic.",
            expected = "1. Both submissions return HTTP 200 with code = 1000 and status = SUBMITTED.\n"
                    + "2. Topic 1 records totalScore = 0.00000 and thesis_score.advisor_score = 0.0.\n"
                    + "3. Topic 2 records totalScore = 10.00000 and thesis_score.advisor_score = 10.0.\n"
                    + "4. GET /advisor-grade/topic displays advisorScore = 0.0 and 10.0 respectively.",
            precondition = "1. Two eligible thesis topics are assigned to the Supervisor in a semester with an active advisor rubric."
    )
    void ITC012_boundaryScores_zeroAndTenAccepted() throws Exception {
        ThesisTopic zeroTopic = createTopic(activeTestSemester, supervisorTeacher, "216101_" + runTag,
                "Đề tài điểm biên 0", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic tenTopic = createTopic(activeTestSemester, supervisorTeacher, "216102_" + runTag,
                "Đề tài điểm biên 10", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);

        UUID zeroSheetId = openSheetViaApi(zeroTopic.getPublicId(), supervisorCookie);
        MvcResult zeroRes = mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", zeroSheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Không hoàn thành nội dung",
                                detail(criteria1.getPublicId(), "0.0"),
                                detail(criteria2.getPublicId(), "0.0"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andReturn();
        JsonNode zeroData = objectMapper.readTree(zeroRes.getResponse().getContentAsString()).path("data");
        assertThat(new BigDecimal(zeroData.path("totalScore").asText())).isEqualByComparingTo("0");
        assertThat(new BigDecimal(zeroData.path("advisorScore").asText())).isEqualByComparingTo("0.0");

        UUID tenSheetId = openSheetViaApi(tenTopic.getPublicId(), supervisorCookie);
        MvcResult tenRes = mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", tenSheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Hoàn thành xuất sắc mọi tiêu chí",
                                detail(criteria1.getPublicId(), "10.0"),
                                detail(criteria2.getPublicId(), "10.0"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andReturn();
        JsonNode tenData = objectMapper.readTree(tenRes.getResponse().getContentAsString()).path("data");
        assertThat(new BigDecimal(tenData.path("totalScore").asText())).isEqualByComparingTo("10");
        assertThat(new BigDecimal(tenData.path("advisorScore").asText())).isEqualByComparingTo("10.0");

        assertThat(evaluationSheetRepository.findDetailByPublicId(zeroSheetId).orElseThrow().getTotalScore())
                .isEqualByComparingTo("0.00000");
        assertThat(thesisScoreRepository.findByThesisTopicId(zeroTopic.getId()).orElseThrow().getAdvisorScore())
                .isEqualByComparingTo("0.0");
        assertThat(evaluationSheetRepository.findDetailByPublicId(tenSheetId).orElseThrow().getTotalScore())
                .isEqualByComparingTo("10.00000");
        assertThat(thesisScoreRepository.findByThesisTopicId(tenTopic.getId()).orElseThrow().getAdvisorScore())
                .isEqualByComparingTo("10.0");

        MvcResult listRes = mockMvc.perform(get("/advisor-grade/topic")
                        .param("semesterId", activeTestSemester.getPublicId().toString())
                        .cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.submitted").value(2))
                .andReturn();
        JsonNode items = objectMapper.readTree(listRes.getResponse().getContentAsString()).path("data").path("items");
        assertThat(new BigDecimal(items.get(0).path("advisorScore").asText())).isEqualByComparingTo("0.0");
        assertThat(new BigDecimal(items.get(1).path("advisorScore").asText())).isEqualByComparingTo("10.0");
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-092 .. TC-SEC-097)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-092",
            scenario = "An unauthenticated user opens \"/lecturer/guiding-evaluation\" and calls advisor grading APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/lecturer/guiding-evaluation\" and call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit",
            then = "All 5 API endpoints return HTTP 401 with code = 2000 and leak no grading data; the browser redirects to \"/login\" and displays no grading table"
    )
    void TC_SEC_092_unauthenticatedRequests_return401() throws Exception {
        String body = toSheetJson("Anon", detail(criteria1.getPublicId(), "8.0"));
        mockMvc.perform(get("/advisor-grade/topic"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());
        mockMvc.perform(post("/advisor-grade/topic/{id}/sheet", NON_EXISTENT_UUID))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());
        mockMvc.perform(get("/advisor-grade/sheet/{id}", NON_EXISTENT_UUID))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());
        mockMvc.perform(put("/advisor-grade/sheet/{id}", NON_EXISTENT_UUID).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/advisor-grade/sheet/{id}/submit", NON_EXISTENT_UUID).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-093",
            scenario = "A logged-out Supervisor token is reused to access advisor grading endpoints",
            roleSession = "Supervisor (SUPERVISOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The Supervisor has logged out via POST /log-out so the access_token jti is stored in invalidate_token",
            when = "Call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit with the logged-out access_token cookie",
            then = "All 5 endpoints return HTTP 401 with code = 2000 and neither return nor modify grading data in the database"
    )
    void TC_SEC_093_loggedOutToken_returns401() throws Exception {
        long sheetCountBefore = evaluationSheetRepository.count();
        String jti = SignedJWT.parse(supervisorToken).getJWTClaimsSet().getJWTID();

        mockMvc.perform(post("/log-out").cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));
        createdInvalidatedTokenIds.add(jti);
        assertThat(invalidateTokenRepository.existsById(jti)).isTrue();

        String body = toSheetJson("After logout", detail(criteria1.getPublicId(), "8.0"));
        mockMvc.perform(get("/advisor-grade/topic").cookie(supervisorCookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/advisor-grade/topic/{id}/sheet", NON_EXISTENT_UUID).cookie(supervisorCookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(get("/advisor-grade/sheet/{id}", NON_EXISTENT_UUID).cookie(supervisorCookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(put("/advisor-grade/sheet/{id}", NON_EXISTENT_UUID).cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/advisor-grade/sheet/{id}/submit", NON_EXISTENT_UUID).cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));

        assertThat(evaluationSheetRepository.count()).isEqualTo(sheetCountBefore);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-094",
            scenario = "A forged or tampered access_token cookie is sent to advisor grading endpoints",
            roleSession = "Tampered token (Invalid JWT signature)",
            technique = Technique.ERROR_GUESSING,
            given = "The client holds a malformed access_token cookie with an invalid JWT signature",
            when = "Call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit with the tampered token",
            then = "All 5 endpoints return HTTP 401 with code = 2000 and return no grading data"
    )
    void TC_SEC_094_tamperedToken_returns401() throws Exception {
        Cookie tampered = new Cookie("access_token", "invalid.tampered.jwt.token");
        String body = toSheetJson("Tampered", detail(criteria1.getPublicId(), "8.0"));

        mockMvc.perform(get("/advisor-grade/topic").cookie(tampered))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/advisor-grade/topic/{id}/sheet", NON_EXISTENT_UUID).cookie(tampered))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(get("/advisor-grade/sheet/{id}", NON_EXISTENT_UUID).cookie(tampered))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(put("/advisor-grade/sheet/{id}", NON_EXISTENT_UUID).cookie(tampered)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/advisor-grade/sheet/{id}/submit", NON_EXISTENT_UUID).cookie(tampered)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-095",
            scenario = "A Student attempts to open \"/lecturer/guiding-evaluation\" or call advisor grading APIs",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in as an active Student without role SUPERVISOR",
            when = "Call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit as Student, and open \"/lecturer/guiding-evaluation\"",
            then = "All 5 API endpoints return HTTP 403 with code = 2001 (\"Bạn không có quyền truy cập (access denied)\"), database remains unchanged, and UI displays no grading screen"
    )
    void TC_SEC_095_studentForbidden_returns403() throws Exception {
        ThesisTopic topic = createTopic(activeTestSemester, supervisorTeacher, "216201_" + runTag,
                "Đề tài kiểm thử quyền SV", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        UUID sheetId = openSheetViaApi(topic.getPublicId(), supervisorCookie);
        assertAllEndpointsForbiddenFor(studentCookie, topic.getPublicId(), sheetId);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-096",
            scenario = "An Admin without SUPERVISOR role attempts to open \"/lecturer/guiding-evaluation\" or call advisor grading APIs",
            roleSession = "Admin (ADMIN), logged in",
            technique = Technique.EP,
            given = "Logged in as an active Admin without role SUPERVISOR",
            when = "Call GET /advisor-grade/topic, POST /advisor-grade/topic/{id}/sheet, GET /advisor-grade/sheet/{id}, PUT /advisor-grade/sheet/{id}, and POST /advisor-grade/sheet/{id}/submit as Admin, and open \"/lecturer/guiding-evaluation\"",
            then = "All 5 API endpoints return HTTP 403 with code = 2001 (\"Bạn không có quyền truy cập (access denied)\"), database remains unchanged, and UI displays no grading screen"
    )
    void TC_SEC_096_adminForbidden_returns403() throws Exception {
        ThesisTopic topic = createTopic(activeTestSemester, supervisorTeacher, "216301_" + runTag,
                "Đề tài kiểm thử quyền Admin", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        UUID sheetId = openSheetViaApi(topic.getPublicId(), supervisorCookie);
        assertAllEndpointsForbiddenFor(adminCookie, topic.getPublicId(), sheetId);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-097",
            scenario = "A Supervisor attempts to open or access an advisor grading sheet for a topic not assigned to them",
            roleSession = "Supervisor (SUPERVISOR), logged in (non-owner)",
            technique = Technique.EP,
            given = "Logged in as an active Supervisor who is not assigned as the main supervisor of the target thesis topic",
            when = "Call POST /advisor-grade/topic/{otherTopicPublicId}/sheet (and GET/PUT/POST /submit on another supervisor's sheet) as the unauthorized Supervisor",
            then = "The API returns HTTP 403 with code = 2001 (\"Bạn không có quyền truy cập (access denied)\"), leaks no sheet data, and creates or modifies no records in evaluation_sheet or evaluation_detail"
    )
    void TC_SEC_097_idorOtherSupervisorAndMissingTeacherProfile_returns403() throws Exception {
        ThesisTopic ownerTopic = createTopic(activeTestSemester, supervisorTeacher, "216401_" + runTag,
                "Đề tài của GVHD chính", ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);

        // Before sheet exists: other supervisor cannot open owner's topic
        long sheetCountBefore = evaluationSheetRepository.count();
        mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", ownerTopic.getPublicId()).cookie(otherSupervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"))
                .andExpect(jsonPath("$.data").doesNotExist());
        assertThat(evaluationSheetRepository.count()).isEqualTo(sheetCountBefore);

        // Owner opens and saves draft score 8.5
        UUID ownerSheetId = openSheetViaApi(ownerTopic.getPublicId(), supervisorCookie);
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", ownerSheetId)
                        .cookie(supervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toSheetJson("Nhận xét riêng", detail(criteria1.getPublicId(), "8.5"))))
                .andExpect(status().isOk());

        // Other supervisor cannot open, read, draft-save, or submit owner's sheet
        String hijackBody = toSheetJson("Can thiệp trái phép",
                detail(criteria1.getPublicId(), "1.0"),
                detail(criteria2.getPublicId(), "1.0"));
        mockMvc.perform(post("/advisor-grade/topic/{topicId}/sheet", ownerTopic.getPublicId()).cookie(otherSupervisorCookie))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.data").doesNotExist());
        mockMvc.perform(get("/advisor-grade/sheet/{sheetId}", ownerSheetId).cookie(otherSupervisorCookie))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.data").doesNotExist());
        mockMvc.perform(put("/advisor-grade/sheet/{sheetId}", ownerSheetId).cookie(otherSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON).content(hijackBody))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(post("/advisor-grade/sheet/{sheetId}/submit", ownerSheetId).cookie(otherSupervisorCookie)
                        .contentType(MediaType.APPLICATION_JSON).content(hijackBody))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(2001));

        // Account with ROLE_SUPERVISOR but no linked Teacher profile is also rejected with 403 / 2001
        assertAllEndpointsForbiddenFor(supervisorWithoutTeacherCookie, ownerTopic.getPublicId(), ownerSheetId);

        // Verify owner's sheet and detail remain untouched
        EvaluationSheet dbSheet = evaluationSheetRepository.findDetailByPublicId(ownerSheetId).orElseThrow();
        assertThat(dbSheet.getStatus()).isEqualTo(EvaluationSheetStatus.DRAFT);
        assertThat(dbSheet.getGeneralComment()).isEqualTo("Nhận xét riêng");
        List<EvaluationDetail> dbDetails = evaluationDetailRepository.findBySheetId(dbSheet.getId());
        assertThat(dbDetails).hasSize(1);
        assertThat(dbDetails.get(0).getScore()).isEqualByComparingTo("8.5");
    }

    private void assertAllEndpointsForbiddenFor(Cookie roleCookie, UUID topicId, UUID sheetId) throws Exception {
        long sheetCountBefore = evaluationSheetRepository.count();
        String body = toSheetJson("Unauthorized",
                detail(criteria1.getPublicId(), "7.0"),
                detail(criteria2.getPublicId(), "7.0"));

        mockMvc.perform(get("/advisor-grade/topic").cookie(roleCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"))
                .andExpect(jsonPath("$.data").doesNotExist());
        mockMvc.perform(post("/advisor-grade/topic/{id}/sheet", topicId).cookie(roleCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.data").doesNotExist());
        mockMvc.perform(get("/advisor-grade/sheet/{id}", sheetId).cookie(roleCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.data").doesNotExist());
        mockMvc.perform(put("/advisor-grade/sheet/{id}", sheetId).cookie(roleCookie)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(post("/advisor-grade/sheet/{id}/submit", sheetId).cookie(roleCookie)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        assertThat(evaluationSheetRepository.count()).isEqualTo(sheetCountBefore);
    }
}
