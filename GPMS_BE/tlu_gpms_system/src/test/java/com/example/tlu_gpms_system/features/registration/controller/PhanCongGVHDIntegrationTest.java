package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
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
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Phân công GVHD của Trưởng bộ môn (/department/supervisors).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/registration/PhanCongGVHD.lecturer.spec.ts.
 * Các case mà bộ Playwright kiểm tra ở giao diện (lọc, tìm kiếm, chặn trước khi gọi API, hủy thao tác)
 * ở đây kiểm tra API / dữ liệu tương ứng.
 * Chạy trên DB local thật với dữ liệu phân công đang có của học kỳ hiện tại; mỗi test nằm trong 1 transaction
 * và tự rollback. Các case ghi dựa trên trạng thái: mốc "Hạn TBM chốt & gửi danh sách GVHD dự kiến"
 * chưa được thiết lập và danh sách phân công chưa khóa.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Supervisor Assignment (Head of Major)",
        sheet = "PhanCongGVHD",
        requirement = "Verify that a Head of Major views the semester supervisor list, updates quotas, removes supervisors, changes the main supervisor, assigns a co-supervisor and finalizes the assignment list",
        description = "\"Phân công GVHD\" screen (/department/supervisors)",
        precondition = "Active Head of Major of \"Kỹ thuật phần mềm\" and Student accounts exist; the current semester has a supervisor list and students already assigned to supervisors")
class PhanCongGVHDIntegrationTest {

    private static final String FN_OVERVIEW = "View Semester Supervisor List";
    private static final String FN_QUOTA = "Update Supervisor Quota";
    private static final String FN_REMOVE = "Remove Supervisor From Semester";
    private static final String FN_WORKSPACE = "View Supervisor Assignment Workspace";
    private static final String FN_CHANGE = "Change Main Supervisor";
    private static final String FN_CO = "Assign Co-Supervisor";
    private static final String FN_LOCK = "Finalize Supervisor Assignment List";

    private static final String KTPM = "Kỹ thuật phần mềm";
    private static final String DEADLINE_MSG = "Thời hạn 'Hạn TBM chốt & gửi danh sách GVHD dự kiến' chưa được thiết lập cho học kỳ này";
    private static final String PRE_TBM = "The Head of Major of \"Kỹ thuật phần mềm\" is logged in; the current semester has a supervisor list and students already assigned to supervisors";
    private static final String PRE_DEADLINE = PRE_TBM + "; the student supervisor registration period has ended; the \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" deadline is not configured; the assignment list is not locked";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie hom;
    private String semesterPublicId;
    private Long semesterId;

    @BeforeEach
    void setUp() throws Exception {
        hom = cookieOf(firstLong("SELECT m.head_account_id FROM major m JOIN account a ON a.id = m.head_account_id "
                + "WHERE m.name = 'Kỹ thuật phần mềm' AND a.status = 1"));
        JsonNode cur = expect(mockMvc.perform(get("/semester/current").cookie(hom)).andReturn(), 200, 1000).path("data");
        semesterPublicId = cur.has("publicId") ? cur.path("publicId").asText() : cur.path("id").asText();
        semesterId = firstLong("SELECT id FROM semester WHERE name = '" + cur.path("name").asText().replace("'", "''") + "'");
    }

    // ================================================================ Danh sách GVHD của kỳ

    @Test
    @IntegrationTestCase(id = "ITC139", function = FN_OVERVIEW,
            description = "Verify that a Head of Major can load the supervisor list of the current semester",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{current semester id}/advisors.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lấy danh sách giáo viên hướng dẫn trong kỳ thành công\".\n"
                    + "2. The list contains all supervisors of the major \"Kỹ thuật phần mềm\" in the semester; the quota (maximum number of students) of each lecturer matches the stored data.",
            precondition = PRE_TBM)
    void ITC139_listSemesterAdvisors() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisors").cookie(hom)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy danh sách giáo viên hướng dẫn trong kỳ thành công");
        long ktpmInDb = count("SELECT COUNT(*) FROM semester_advisor sa JOIN teacher t ON t.id = sa.teacher_id "
                + "JOIN major m ON m.id = t.major_id WHERE sa.semester_id = ? AND m.name = ?", semesterId, KTPM);
        long ktpmInApi = 0;
        for (JsonNode a : res.path("data")) {
            if (KTPM.equals(a.path("majorName").asText())) ktpmInApi++;
            Integer max = jdbcTemplate.queryForObject("SELECT max_students FROM semester_advisor WHERE semester_id = ? AND teacher_id = ?",
                    Integer.class, semesterId, a.path("teacherId").asLong());
            assertThat(a.path("maxStudents").asInt()).isEqualTo(max);
        }
        assertThat(ktpmInApi).isEqualTo(ktpmInDb).isPositive();
    }

    @Test
    @IntegrationTestCase(id = "ITC140", function = FN_OVERVIEW,
            description = "Verify that searching supervisors with a keyword that matches no lecturer returns nothing",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisors with keyword = \"KHONGTONTAI9999\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The returned supervisor list is empty.",
            precondition = PRE_TBM)
    void ITC140_searchNoMatch() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisors")
                .param("keyword", "KHONGTONTAI9999").cookie(hom)).andReturn(), 200, 1000).path("data");
        assertThat(data).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC141", function = FN_OVERVIEW,
            description = "Verify that supervisors shown as \"Chưa phân công\" have 0 current students",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisors and take the supervisors of the major \"Kỹ thuật phần mềm\" whose current student count is 0.",
            expected = "1. The API returns HTTP 200 with code = 1000; at least 1 supervisor of the major \"Kỹ thuật phần mềm\" has 0 students.\n"
                    + "2. Data: these lecturers are neither main supervisor nor co-supervisor of any thesis in the semester.",
            precondition = PRE_TBM + "; at least 1 supervisor of the major \"Kỹ thuật phần mềm\" has no students")
    void ITC141_unassignedAdvisorsHaveNoTopic() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisors").cookie(hom)).andReturn(), 200, 1000).path("data");
        int idle = 0;
        for (JsonNode a : data) {
            if (!KTPM.equals(a.path("majorName").asText()) || a.path("currentStudents").asInt() != 0) continue;
            idle++;
            assertThat(count("SELECT COUNT(*) FROM thesis_topic WHERE semester_id = ? AND (lecturer_id = ? OR co_lecturer_id = ?)",
                    semesterId, a.path("teacherId").asLong(), a.path("teacherId").asLong())).isZero();
        }
        assertThat(idle).isPositive();
    }

    // ================================================================ Hạn mức

    @Test
    @IntegrationTestCase(id = "ITC142", function = FN_QUOTA,
            description = "Verify that the quota cannot be reduced below the number of students the lecturer is supervising",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /semesters/{semester id}/advisors/{lecturer id}/quota with quota 1 for a supervisor who has approved the registrations of 2 or more students.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Không thể giảm hạn mức xuống 1 vì giảng viên <tên giảng viên> hiện đang hướng dẫn <số SV> sinh viên\".\n"
                    + "2. Data: the quota of the lecturer in the semester is unchanged.",
            precondition = PRE_TBM + "; a supervisor of the major \"Kỹ thuật phần mềm\" has approved the registrations of 2 or more students")
    void ITC142_reduceQuotaBelowAssigned() throws Exception {
        // Số SV đang hướng dẫn tính theo đơn đăng ký GVHD đã được duyệt (TEACHER_APPROVED / HOD_APPROVED / ASSIGNED_BY_HOD)
        Long teacherId = firstLong("SELECT r.lecturer_id FROM advisor_registration r JOIN teacher te ON te.id = r.lecturer_id "
                + "JOIN major m ON m.id = te.major_id WHERE r.semester_id = " + semesterId + " AND m.name = '" + KTPM + "' "
                + "AND r.status IN ('TEACHER_APPROVED', 'HOD_APPROVED', 'ASSIGNED_BY_HOD') "
                + "GROUP BY r.lecturer_id HAVING COUNT(*) >= 2 ORDER BY r.lecturer_id LIMIT 1");
        Integer before = maxStudents(teacherId);
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisors/" + teacherId + "/quota").cookie(hom)
                .contentType(MediaType.APPLICATION_JSON).content("{\"maxStudents\":1}")).andReturn(), 400, 4000);
        assertThat(res.path("message").asText())
                .matches("Không thể giảm hạn mức xuống 1 vì giảng viên .+ hiện đang hướng dẫn \\d+ sinh viên");
        assertThat(maxStudents(teacherId)).isEqualTo(before);
    }

    // ================================================================ Loại bỏ GVHD

    @Test
    @IntegrationTestCase(id = "ITC143", function = FN_REMOVE,
            description = "Verify that a supervisor who is supervising students cannot be removed",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call DELETE /semesters/{semester id}/advisors/{lecturer id} for a supervisor who is supervising students.",
            expected = "1. The API returns HTTP 400 with code = 4007 and message \"Không thể loại bỏ giảng viên <tên giảng viên> khỏi học kỳ vì đã có sinh viên được phân công hướng dẫn\".\n"
                    + "2. Data: the lecturer is still in the semester supervisor list.",
            precondition = PRE_TBM + "; a supervisor of the major \"Kỹ thuật phần mềm\" is supervising students")
    void ITC143_removeAdvisorWithStudents() throws Exception {
        Long teacherId = firstLong("SELECT t.lecturer_id FROM thesis_topic t WHERE t.semester_id = " + semesterId
                + " AND t.lecturer_id IS NOT NULL ORDER BY t.lecturer_id LIMIT 1");
        JsonNode res = expect(mockMvc.perform(delete("/semesters/" + semesterPublicId + "/advisors/" + teacherId).cookie(hom)).andReturn(), 400, 4007);
        assertThat(res.path("message").asText())
                .matches("Không thể loại bỏ giảng viên .+ khỏi học kỳ vì đã có sinh viên được phân công hướng dẫn");
        assertThat(count("SELECT COUNT(*) FROM semester_advisor WHERE semester_id = ? AND teacher_id = ?", semesterId, teacherId)).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(id = "ITC144", function = FN_REMOVE,
            description = "Verify that a supervisor without students stays in the list when no removal is performed",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisors (without calling the remove API).",
            expected = "1. The API returns HTTP 200 with code = 1000; the supervisor without students has 0 current students and no pending registration (eligible for removal).\n"
                    + "2. Data: the lecturer is still in the semester supervisor list.",
            precondition = PRE_TBM + "; at least 1 supervisor of the major \"Kỹ thuật phần mềm\" has no students")
    void ITC144_idleAdvisorStaysWhenNotRemoved() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisors").cookie(hom)).andReturn(), 200, 1000).path("data");
        JsonNode idle = null;
        for (JsonNode a : data) {
            if (KTPM.equals(a.path("majorName").asText()) && a.path("currentStudents").asInt() == 0
                    && a.path("pendingRegistrations").asInt() == 0) {
                idle = a;
                break;
            }
        }
        assertThat(idle).as("Cần GVHD bộ môn chưa nhận sinh viên").isNotNull();
        assertThat(count("SELECT COUNT(*) FROM semester_advisor WHERE semester_id = ? AND teacher_id = ?",
                semesterId, idle.path("teacherId").asLong())).isEqualTo(1);
    }

    // ================================================================ Màn phân công

    @Test
    @IntegrationTestCase(id = "ITC145", function = FN_WORKSPACE,
            description = "Verify that the supervisor assignment workspace returns the number of students in each group",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisor-assignments.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lấy dữ liệu phân công GVHD thành công\".\n"
                    + "2. The counts of \"Đã nhận giảng viên\", \"Chưa nhận giảng viên\" and \"Đã phân công\" match the number of students of each status in the returned list.\n"
                    + "3. Every assigned student has a main supervisor.",
            precondition = PRE_TBM)
    void ITC145_workspaceCounts() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisor-assignments").cookie(hom)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy dữ liệu phân công GVHD thành công");
        JsonNode data = res.path("data");
        int received = 0, unassigned = 0, approved = 0;
        for (JsonNode s : data.path("students")) {
            switch (s.path("status").asText()) {
                case "RECEIVED" -> received++;
                case "UNASSIGNED" -> unassigned++;
                case "APPROVED" -> {
                    approved++;
                    assertThat(s.path("supervisor").isObject()).as("SV %s phải có GVHD 1", s.path("studentCode").asText()).isTrue();
                }
                default -> { }
            }
        }
        assertThat(data.path("counts").path("received").asInt()).isEqualTo(received);
        assertThat(data.path("counts").path("unassigned").asInt()).isEqualTo(unassigned);
        assertThat(data.path("counts").path("approved").asInt()).isEqualTo(approved).isPositive();
    }

    @Test
    @IntegrationTestCase(id = "ITC146", function = FN_WORKSPACE,
            description = "Verify the information of an assigned student in the assignment workspace data",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisor-assignments and find the student by student code.",
            expected = "1. The API returns HTTP 200 with code = 1000; exactly 1 student has the searched student code.\n"
                    + "2. The main supervisor of the student matches the supervisor stored on the thesis.",
            precondition = PRE_TBM)
    void ITC146_findStudentByCode() throws Exception {
        Map<String, Object> topic = jdbcTemplate.queryForMap("SELECT s.student_code, te.public_id AS tp FROM thesis_topic t "
                + "JOIN student s ON s.id = t.student_id JOIN teacher te ON te.id = t.lecturer_id "
                + "WHERE t.semester_id = ? ORDER BY t.id LIMIT 1", semesterId);
        String code = (String) topic.get("student_code");
        JsonNode students = expect(mockMvc.perform(get("/semesters/" + semesterPublicId + "/advisor-assignments").cookie(hom)).andReturn(), 200, 1000)
                .path("data").path("students");
        int found = 0;
        for (JsonNode s : students) {
            if (!code.equals(s.path("studentCode").asText())) continue;
            found++;
            String teacherPublicId = s.path("supervisor").path("teacherPublicId").asText();
            assertThat(count("SELECT COUNT(*) FROM thesis_topic t JOIN student st ON st.id = t.student_id JOIN teacher te ON te.id = t.lecturer_id "
                    + "WHERE st.student_code = ? AND t.semester_id = ? AND te.public_id = UUID_TO_BIN(?)", code, semesterId, teacherPublicId)).isEqualTo(1);
        }
        assertThat(found).isEqualTo(1);
    }

    // ================================================================ Đổi GVHD 1

    @Test
    @IntegrationTestCase(id = "ITC301", function = FN_CHANGE,
            description = "Verify that changing the main supervisor is rejected when the \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" deadline is not configured",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /semesters/{semester id}/advisor-assignments/students/{student id}/supervisor with a lecturer other than the current main supervisor.",
            expected = "1. The API returns HTTP 400 with code = 3064 and message \"" + DEADLINE_MSG + "\".\n"
                    + "2. Data: the main supervisor and the number of supervisor registrations of the student are unchanged.",
            precondition = PRE_DEADLINE)
    void ITC301_changeSupervisor_deadlineNotConfigured() throws Exception {
        Pick p = pickStudentAndOtherLecturer();
        long regsBefore = regCount(p.studentCode);
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/students/" + p.studentPublicId + "/supervisor")
                .cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"newTeacherPublicId\":\"" + p.otherTeacherPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(lecturerOf(p.studentCode)).isEqualTo(p.currentTeacherId);
        assertThat(regCount(p.studentCode)).isEqualTo(regsBefore);
    }

    @Test
    @IntegrationTestCase(id = "ITC302", function = FN_CHANGE,
            description = "Verify changing the main supervisor to the lecturer who is already supervising the student",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /semesters/{semester id}/advisor-assignments/students/{student id}/supervisor with the lecturer who is currently the main supervisor.",
            expected = "1. The API returns HTTP 400 with code = 3064 and message \"" + DEADLINE_MSG + "\" (the deadline is checked before the lecturers are compared).\n"
                    + "2. Data: the main supervisor and the number of supervisor registrations of the student are unchanged.",
            precondition = PRE_DEADLINE)
    void ITC302_changeSupervisor_sameLecturer() throws Exception {
        Pick p = pickStudentAndOtherLecturer();
        long regsBefore = regCount(p.studentCode);
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/students/" + p.studentPublicId + "/supervisor")
                .cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"newTeacherPublicId\":\"" + p.currentTeacherPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(lecturerOf(p.studentCode)).isEqualTo(p.currentTeacherId);
        assertThat(regCount(p.studentCode)).isEqualTo(regsBefore);
    }

    // ================================================================ GVHD 2

    @Test
    @IntegrationTestCase(id = "ITC303", function = FN_CO,
            description = "Verify that assigning a co-supervisor is rejected when the \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" deadline is not configured",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /semesters/{semester id}/advisor-assignments/students/{student id}/co-supervisor with a lecturer other than the main supervisor.",
            expected = "1. The API returns HTTP 400 with code = 3064 and message \"" + DEADLINE_MSG + "\".\n"
                    + "2. Data: the student still has no co-supervisor.",
            precondition = PRE_DEADLINE)
    void ITC303_assignCoSupervisor_deadlineNotConfigured() throws Exception {
        Pick p = pickStudentAndOtherLecturer();
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/students/" + p.studentPublicId + "/co-supervisor")
                .cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"coTeacherPublicId\":\"" + p.otherTeacherPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(coLecturerOf(p.studentCode)).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC304", function = FN_CO,
            description = "Verify assigning a co-supervisor who is the same as the main supervisor of the student",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /semesters/{semester id}/advisor-assignments/students/{student id}/co-supervisor with the lecturer who is currently the main supervisor.",
            expected = "1. The API returns HTTP 400 with code = 3064 and message \"" + DEADLINE_MSG + "\" (the deadline is checked before the lecturers are compared).\n"
                    + "2. Data: the student still has no co-supervisor.",
            precondition = PRE_DEADLINE)
    void ITC304_assignCoSupervisor_sameAsMain() throws Exception {
        Pick p = pickStudentAndOtherLecturer();
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/students/" + p.studentPublicId + "/co-supervisor")
                .cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"coTeacherPublicId\":\"" + p.currentTeacherPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(coLecturerOf(p.studentCode)).isNull();
    }

    // ================================================================ Chốt danh sách

    @Test
    @IntegrationTestCase(id = "ITC305", function = FN_LOCK,
            description = "Verify that finalizing the supervisor list is rejected when the \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" deadline is not configured",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /api/advisors/finalize with the current semester.",
            expected = "1. The API returns HTTP 400 with code = 3064 and message \"" + DEADLINE_MSG + "\".\n"
                    + "2. Data: the supervisor assignment list of the semester is still unlocked.",
            precondition = PRE_DEADLINE + "; 100% of the students have a supervisor and no registration is pending")
    void ITC305_finalize_deadlineNotConfigured() throws Exception {
        JsonNode res = expect(mockMvc.perform(post("/api/advisors/finalize").cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"semesterId\":\"" + semesterPublicId + "\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(DEADLINE_MSG);
        assertThat(locked()).isZero();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-064", scenario = "A student calls the supervisor assignment API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "POST /semesters/{semester id}/advisor-assignments/assign (assign 1 student to 1 lecturer)",
            then = "HTTP 403, code = 2001; the number of supervisor registrations of the student is unchanged")
    void TC_SEC_064_student_assignAdvisor() throws Exception {
        Cookie student = cookieOf(firstLong("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        Pick p = pickStudentAndOtherLecturer();
        long regsBefore = regCount(p.studentCode);
        expect(mockMvc.perform(post("/semesters/" + semesterPublicId + "/advisor-assignments/assign").cookie(student)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentPublicIds\":[\"" + p.studentPublicId + "\"],\"teacherPublicId\":\"" + p.otherTeacherPublicId + "\"}"))
                .andReturn(), 403, 2001);
        assertThat(regCount(p.studentCode)).isEqualTo(regsBefore);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-101", scenario = "An unauthenticated user calls the API that locks the supervisor assignment list",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent; the supervisor assignment list of the semester is unlocked",
            when = "PUT /semesters/{semester id}/advisor-assignments/lock-status (lock)",
            then = "HTTP 401, code = 2000; the assignment list is still unlocked")
    void TC_SEC_101_anonymous_lockAssignment() throws Exception {
        expect(mockMvc.perform(put("/semesters/" + semesterPublicId + "/advisor-assignments/lock-status")
                .contentType(MediaType.APPLICATION_JSON).content("{\"isLocked\":true}")).andReturn(), 401, 2000);
        assertThat(locked()).isZero();
    }

    // ================================================================ helpers

    private record Pick(String studentCode, String studentPublicId, Long currentTeacherId, String currentTeacherPublicId, String otherTeacherPublicId) { }

    /** Sinh viên đã có GVHD 1 thuộc bộ môn, chưa có GVHD 2; giảng viên khác cùng bộ môn đang trong danh sách GVHD của kỳ */
    private Pick pickStudentAndOtherLecturer() {
        Map<String, Object> s = jdbcTemplate.queryForMap("SELECT st.student_code, BIN_TO_UUID(st.public_id) AS sp, t.lecturer_id, "
                + "BIN_TO_UUID(te.public_id) AS tp FROM thesis_topic t JOIN student st ON st.id = t.student_id "
                + "JOIN teacher te ON te.id = t.lecturer_id JOIN major m ON m.id = te.major_id "
                + "WHERE t.semester_id = ? AND t.co_lecturer_id IS NULL AND m.name = ? ORDER BY t.id LIMIT 1", semesterId, KTPM);
        String other = jdbcTemplate.queryForObject("SELECT BIN_TO_UUID(te.public_id) FROM semester_advisor sa JOIN teacher te ON te.id = sa.teacher_id "
                + "JOIN major m ON m.id = te.major_id WHERE sa.semester_id = ? AND m.name = ? AND te.id <> ? ORDER BY te.id LIMIT 1",
                String.class, semesterId, KTPM, ((Number) s.get("lecturer_id")).longValue());
        return new Pick((String) s.get("student_code"), (String) s.get("sp"), ((Number) s.get("lecturer_id")).longValue(),
                (String) s.get("tp"), other);
    }

    private Long lecturerOf(String studentCode) {
        flush();
        return jdbcTemplate.queryForObject("SELECT t.lecturer_id FROM thesis_topic t JOIN student s ON s.id = t.student_id "
                + "WHERE s.student_code = ? AND t.semester_id = ?", Long.class, studentCode, semesterId);
    }

    private Long coLecturerOf(String studentCode) {
        flush();
        return jdbcTemplate.queryForObject("SELECT t.co_lecturer_id FROM thesis_topic t JOIN student s ON s.id = t.student_id "
                + "WHERE s.student_code = ? AND t.semester_id = ?", Long.class, studentCode, semesterId);
    }

    private long regCount(String studentCode) {
        return count("SELECT COUNT(*) FROM advisor_registration r JOIN student s ON s.id = r.student_id "
                + "WHERE s.student_code = ? AND r.semester_id = ?", studentCode, semesterId);
    }

    private Integer maxStudents(Long teacherId) {
        flush();
        return jdbcTemplate.queryForObject("SELECT max_students FROM semester_advisor WHERE semester_id = ? AND teacher_id = ?",
                Integer.class, semesterId, teacherId);
    }

    private long locked() {
        return count("SELECT CAST(is_advisor_assignment_locked AS UNSIGNED) FROM semester WHERE id = ?", semesterId);
    }

    private void flush() {
        entityManager.flush();
    }

    private long count(String sql, Object... args) {
        flush();
        Long n = jdbcTemplate.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private Long firstLong(String sql) {
        List<Long> ids = jdbcTemplate.queryForList(sql, Long.class);
        assertThat(ids).as("Không tìm thấy dữ liệu phù hợp cho test: %s", sql).isNotEmpty();
        return ids.get(0);
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode expect(MvcResult result, int httpStatus, int code) throws Exception {
        JsonNode json = body(result);
        assertThat(result.getResponse().getStatus()).as("HTTP status, body = %s", json).isEqualTo(httpStatus);
        assertThat(json.path("code").asInt()).as("code, body = %s", json).isEqualTo(code);
        return json;
    }
}
