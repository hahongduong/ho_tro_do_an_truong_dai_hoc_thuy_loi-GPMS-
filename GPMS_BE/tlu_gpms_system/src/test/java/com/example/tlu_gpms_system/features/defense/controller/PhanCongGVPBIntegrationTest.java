package com.example.tlu_gpms_system.features.defense.controller;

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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) chức năng Phân công Giảng viên phản biện của Chủ tịch / Thư ký hội đồng
 * (/lecturer/defense/councils/{hội đồng}?tab=assign).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/PhanCongGVPB.lecturer.spec.ts.
 * ITC200–ITC202 CHỈ chạy ở đây: lưu phân công thành công gửi thông báo và cấp role EXAMINER (không dọn được bằng API),
 * và .env.e2e chưa có tài khoản Chủ tịch / Ủy viên. MockMvc tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Examiner Assignment",
        sheet = "PhanCongGVPB",
        requirement = "Verify that the council Chairperson / Secretary views the assignment table and assigns 2 examiners to each student of the council",
        description = "\"Hội đồng của tôi\" screen → \"Phân công\" tab (/lecturer/defense/councils)",
        precondition = "\"HD KTPM 01\" is published with 5 members and 7 students")
class PhanCongGVPBIntegrationTest {

    private static final String FN_VIEW = "View Council And Examiner Assignment Table";
    private static final String FN_ASSIGN = "Save Examiner Assignment";

    private static final String SECRETARY = "Nguyễn Kỹ thuật phần mềm";
    private static final String CHAIR = "Lê Hoàng Nam";
    private static final String THAO = "Lý Thị Thanh Thảo";
    private static final String YEN = "Hoàng Thị Yến";

    private static final String PRE_BASE = "The lecturer \"Nguyễn Kỹ thuật phần mềm\" (Secretary) is logged in. \"HD KTPM 01\" is published with Chairperson \"Lê Hoàng Nam\", Secretary \"Nguyễn Kỹ thuật phần mềm\" and Members \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\"; it has 7 students: 4 waiting for review (2251190001–2251190004) and 3 who passed the review (99B14001–99B14003)";
    private static final String PRE_AN = PRE_BASE + "; for student \"Nguyễn Hoàng An\" (2251190001), examiner 1 \"Nguyễn Kỹ thuật phần mềm\" has approved and submitted the grading sheet, and examiner 2 is \"Lê Hoàng Nam\"";
    private static final String PRE_BAO = PRE_BASE + "; student \"Trần Minh Bảo\" (2251190002) has examiner 1 \"Nguyễn Kỹ thuật phần mềm\" and examiner 2 \"Lê Hoàng Nam\", neither of whom has graded";
    private static final String BAO_STATE = "\"HD KTPM 01\" is published (Chairperson \"Lê Hoàng Nam\", Secretary \"Nguyễn Kỹ thuật phần mềm\", Members \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\"); student \"Trần Minh Bảo\" (2251190002) has examiner 1 \"Nguyễn Kỹ thuật phần mềm\" and examiner 2 \"Lê Hoàng Nam\", neither of whom has graded";
    private static final String PRE_BAO_CHAIR = "The lecturer \"Lê Hoàng Nam\" (Chairperson) is logged in. " + BAO_STATE;
    private static final String PRE_BAO_MEMBER = "The lecturer \"Hoàng Thị Yến\" (Member) is logged in. " + BAO_STATE;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie secretary;
    private String councilId;
    private final Map<String, String> memberIds = new HashMap<>();
    private final Map<String, String> assignmentIds = new HashMap<>();

    @BeforeEach
    void setUp() throws Exception {
        secretary = cookieOfTeacher(SECRETARY);
        for (JsonNode c : body(mockMvc.perform(get("/defense-council/my").cookie(secretary)).andReturn()).path("data")) {
            if ("HD KTPM 01".equals(c.path("name").asText())) councilId = c.path("councilPublicId").asText();
        }
        assertThat(councilId).isNotBlank();
        JsonNode board = body(mockMvc.perform(get("/defense-council/" + councilId + "/examiner").cookie(secretary)).andReturn()).path("data");
        for (JsonNode m : board.path("members")) memberIds.put(m.path("fullName").asText(), m.path("memberPublicId").asText());
        for (JsonNode s : board.path("students")) assignmentIds.put(s.path("studentCode").asText(), s.path("defenseAssignmentPublicId").asText());
        assertThat(examinersOf("2251190001")).containsExactly(SECRETARY, CHAIR);
        assertThat(examinersOf("2251190002")).containsExactly(SECRETARY, CHAIR);
    }

    // ================================================================ Xem

    @Test
    @IntegrationTestCase(id = "ITC194", function = FN_VIEW,
            description = "Verify that a lecturer can view the councils they take part in with their role",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call GET /defense-council/my.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Council \"HD KTPM 01\" is returned with role Secretary, 7 students and published status.",
            precondition = PRE_BASE)
    void ITC194_myCouncils() throws Exception {
        JsonNode c01 = null;
        for (JsonNode c : expect(mockMvc.perform(get("/defense-council/my").cookie(secretary)).andReturn(), 200, 1000).path("data")) {
            if ("HD KTPM 01".equals(c.path("name").asText())) c01 = c;
        }
        assertThat(c01).isNotNull();
        assertThat(c01.path("myRole").asText()).isEqualTo("SECRETARY");
        assertThat(c01.path("studentCount").asInt()).isEqualTo(7);
        assertThat(c01.path("status").asText()).isEqualTo("PUBLISHED");
    }

    @Test
    @IntegrationTestCase(id = "ITC195", function = FN_VIEW,
            description = "Verify that the examiner assignment table of a council can be loaded",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call GET /defense-council/{id of \"HD KTPM 01\"}/examiner.",
            expected = "1. The API returns HTTP 200 with code = 1000; my role is Secretary and assigning is allowed; 5 members and 7 students.\n"
                    + "2. \"Nguyễn Hoàng An\" (2251190001) has examiner 1 \"Nguyễn Kỹ thuật phần mềm\" and examiner 2 \"Lê Hoàng Nam\".\n"
                    + "3. \"SV1 Test Đạt\" (99B14001, defense completed) cannot be reassigned; \"Trần Minh Bảo\" (2251190002) can be assigned.",
            precondition = PRE_AN)
    void ITC195_board() throws Exception {
        JsonNode d = expect(mockMvc.perform(get("/defense-council/" + councilId + "/examiner").cookie(secretary)).andReturn(), 200, 1000).path("data");
        assertThat(d.path("myRole").asText()).isEqualTo("SECRETARY");
        assertThat(d.path("canAssignExaminers").asBoolean()).isTrue();
        assertThat(d.path("members")).hasSize(5);
        assertThat(d.path("students")).hasSize(7);
        Map<String, JsonNode> byCode = new HashMap<>();
        for (JsonNode s : d.path("students")) byCode.put(s.path("studentCode").asText(), s);
        JsonNode an = byCode.get("2251190001");
        assertThat(an.path("examiners").get(0).path("fullName").asText()).isEqualTo(SECRETARY);
        assertThat(an.path("examiners").get(1).path("fullName").asText()).isEqualTo(CHAIR);
        assertThat(byCode.get("99B14001").path("canAssignExaminers").asBoolean()).isFalse();
        assertThat(byCode.get("2251190002").path("canAssignExaminers").asBoolean()).isTrue();
    }

    // ================================================================ Lưu phân công

    @Test
    @IntegrationTestCase(id = "ITC196", function = FN_ASSIGN,
            description = "Verify saving an assignment without any change",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-council/{id of \"HD KTPM 01\"}/examiner keeping examiner 1 \"Nguyễn Kỹ thuật phần mềm\" and examiner 2 \"Lê Hoàng Nam\" for \"Trần Minh Bảo\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Phân công phản biện không có thay đổi\".\n"
                    + "2. The assignment of \"Trần Minh Bảo\" is unchanged.",
            precondition = PRE_BAO)
    void ITC196_noChange() throws Exception {
        JsonNode res = expect(save(secretary, "2251190002", SECRETARY, CHAIR), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Phân công phản biện không có thay đổi");
        assertThat(examinersOf("2251190002")).containsExactly(SECRETARY, CHAIR);
    }

    @Test
    @IntegrationTestCase(id = "ITC197", function = FN_ASSIGN,
            description = "Verify that an assignment with the same lecturer as both examiners of a student is rejected",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-council/{id of \"HD KTPM 01\"}/examiner for \"Trần Minh Bảo\" with \"Nguyễn Kỹ thuật phần mềm\" as both examiner 1 and examiner 2.",
            expected = "1. The API returns HTTP 400 with code = 3124 and message \"Sinh viên Trần Minh Bảo (2251190002): Hai Giảng viên phản biện phải là hai người khác nhau\".\n"
                    + "2. The assignment of \"Trần Minh Bảo\" is unchanged.",
            precondition = PRE_BAO)
    void ITC197_duplicateExaminer() throws Exception {
        JsonNode res = expect(save(secretary, "2251190002", SECRETARY, SECRETARY), 400, 3124);
        assertThat(res.path("message").asText())
                .isEqualTo("Sinh viên Trần Minh Bảo (2251190002): Hai Giảng viên phản biện phải là hai người khác nhau");
        assertThat(examinersOf("2251190002")).containsExactly(SECRETARY, CHAIR);
    }

    @Test
    @IntegrationTestCase(id = "ITC198", function = FN_ASSIGN,
            description = "Verify that an examiner who has submitted a grading sheet and approved cannot be replaced",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-council/{id of \"HD KTPM 01\"}/examiner for \"Nguyễn Hoàng An\" with examiner 1 \"Lý Thị Thanh Thảo\" and examiner 2 \"Lê Hoàng Nam\".",
            expected = "1. The API returns HTTP 409 with code = 3126 and message \"Sinh viên Nguyễn Hoàng An (2251190001): Không thể thay Giảng viên phản biện đã nộp phiếu chấm hoặc đã đưa ra quyết định\".\n"
                    + "2. \"Nguyễn Hoàng An\" still has examiner 1 \"Nguyễn Kỹ thuật phần mềm\" and examiner 2 \"Lê Hoàng Nam\".",
            precondition = PRE_AN)
    void ITC198_replaceLockedExaminer() throws Exception {
        JsonNode res = expect(save(secretary, "2251190001", THAO, CHAIR), 409, 3126);
        assertThat(res.path("message").asText()).isEqualTo(
                "Sinh viên Nguyễn Hoàng An (2251190001): Không thể thay Giảng viên phản biện đã nộp phiếu chấm hoặc đã đưa ra quyết định");
        assertThat(examinersOf("2251190001")).containsExactly(SECRETARY, CHAIR);
    }

    @Test
    @IntegrationTestCase(id = "ITC199", function = FN_ASSIGN,
            description = "Verify that the assignment is unchanged when nothing is saved",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Do not call the save API; call GET /defense-council/{id of \"HD KTPM 01\"}/examiner again.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. \"Trần Minh Bảo\" still has examiner 1 \"Nguyễn Kỹ thuật phần mềm\" and examiner 2 \"Lê Hoàng Nam\".",
            precondition = PRE_BAO)
    void ITC199_noSaveKeepsAssignment() throws Exception {
        JsonNode d = expect(mockMvc.perform(get("/defense-council/" + councilId + "/examiner").cookie(secretary)).andReturn(), 200, 1000).path("data");
        for (JsonNode s : d.path("students")) {
            if ("2251190002".equals(s.path("studentCode").asText())) {
                assertThat(s.path("examiners").get(0).path("fullName").asText()).isEqualTo(SECRETARY);
                assertThat(s.path("examiners").get(1).path("fullName").asText()).isEqualTo(CHAIR);
            }
        }
    }

    @Test
    @IntegrationTestCase(id = "ITC200", function = FN_ASSIGN,
            description = "Verify that the Secretary can replace an examiner who has not graded a student (MockMvc only)",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-council/{id of \"HD KTPM 01\"}/examiner for \"Trần Minh Bảo\" with examiner 1 \"Lý Thị Thanh Thảo\" and examiner 2 \"Lê Hoàng Nam\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Đã lưu phân công phản biện cho 1 sinh viên\".\n"
                    + "2. The examiners of \"Trần Minh Bảo\" are \"Lý Thị Thanh Thảo\" and \"Lê Hoàng Nam\"; \"Lý Thị Thanh Thảo\" and the student receive an assignment notification.",
            precondition = PRE_BAO)
    void ITC200_secretaryAssigns() throws Exception {
        int before = notificationCount();
        JsonNode res = expect(save(secretary, "2251190002", THAO, CHAIR), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Đã lưu phân công phản biện cho 1 sinh viên");
        assertThat(examinersOf("2251190002")).containsExactlyInAnyOrder(THAO, CHAIR);
        assertThat(notificationCount()).isEqualTo(before + 2);
    }

    @Test
    @IntegrationTestCase(id = "ITC201", function = FN_ASSIGN,
            description = "Verify that the Chairperson can replace an examiner who has not graded a student (MockMvc only)",
            procedure = "1. Log in as the Council Chairperson (\"Lê Hoàng Nam\").\n"
                    + "2. Call PUT /defense-council/{id of \"HD KTPM 01\"}/examiner for \"Trần Minh Bảo\" with examiner 1 \"Nguyễn Kỹ thuật phần mềm\" and examiner 2 \"Lý Thị Thanh Thảo\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Đã lưu phân công phản biện cho 1 sinh viên\".\n"
                    + "2. The examiners of \"Trần Minh Bảo\" are \"Nguyễn Kỹ thuật phần mềm\" and \"Lý Thị Thanh Thảo\".",
            precondition = PRE_BAO_CHAIR)
    void ITC201_chairAssigns() throws Exception {
        JsonNode res = expect(save(cookieOfTeacher(CHAIR), "2251190002", SECRETARY, THAO), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Đã lưu phân công phản biện cho 1 sinh viên");
        assertThat(examinersOf("2251190002")).containsExactlyInAnyOrder(SECRETARY, THAO);
    }

    @Test
    @IntegrationTestCase(id = "ITC202", function = FN_ASSIGN,
            description = "Verify that a council Member cannot assign examiners (MockMvc only)",
            procedure = "1. Log in as a Council Member (\"Hoàng Thị Yến\").\n"
                    + "2. Call PUT /defense-council/{id of \"HD KTPM 01\"}/examiner for \"Trần Minh Bảo\" with examiner 1 \"Lý Thị Thanh Thảo\" and examiner 2 \"Lê Hoàng Nam\".",
            expected = "1. The API returns HTTP 403 with code = 3119 and message \"Chỉ Chủ tịch hoặc Thư ký của Hội đồng mới được thực hiện thao tác này\".\n"
                    + "2. The assignment of \"Trần Minh Bảo\" is unchanged.",
            precondition = PRE_BAO_MEMBER)
    void ITC202_memberForbidden() throws Exception {
        JsonNode res = expect(save(cookieOfTeacher(YEN), "2251190002", THAO, CHAIR), 403, 3119);
        assertThat(res.path("message").asText()).isEqualTo("Chỉ Chủ tịch hoặc Thư ký của Hội đồng mới được thực hiện thao tác này");
        assertThat(examinersOf("2251190002")).containsExactly(SECRETARY, CHAIR);
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-075", scenario = "A student calls the save examiner assignment API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "PUT /defense-council/{id of \"HD KTPM 01\"}/examiner (keep both examiners of \"Trần Minh Bảo\") with the Student session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; the assignment is unchanged")
    void TC_SEC_075_student_saveExaminers() throws Exception {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1", Long.class);
        Cookie student = cookieOf(ids.get(0));
        JsonNode res = expect(save(student, "2251190002", SECRETARY, CHAIR), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(examinersOf("2251190002")).containsExactly(SECRETARY, CHAIR);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-076", scenario = "An unauthenticated user calls the save examiner assignment API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent",
            when = "PUT /defense-council/{id of \"HD KTPM 01\"}/examiner",
            then = "HTTP 401, code = 2000; the assignment is unchanged")
    void TC_SEC_076_anonymous_saveExaminers() throws Exception {
        expect(save(null, "2251190002", SECRETARY, CHAIR), 401, 2000);
        assertThat(examinersOf("2251190002")).containsExactly(SECRETARY, CHAIR);
    }

    // ================================================================ helpers

    private Cookie cookieOfTeacher(String fullName) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN teacher t ON t.account_id = a.id "
                + "JOIN defense_council_member m ON m.teacher_id = t.id JOIN defense_council dc ON dc.id = m.council_id "
                + "WHERE dc.code = 'KTPM202601' AND CONCAT(a.first_name, ' ', a.last_name) = ?", Long.class, fullName);
        assertThat(ids).as("Không có thành viên " + fullName).hasSize(1);
        return cookieOf(ids.get(0));
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private MvcResult save(Cookie cookie, String studentCode, String examiner1, String examiner2) throws Exception {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("defenseAssignmentPublicId", assignmentIds.get(studentCode));
        item.put("councilMemberPublicId1", memberIds.get(examiner1));
        item.put("councilMemberPublicId2", memberIds.get(examiner2));
        var req = put("/defense-council/" + councilId + "/examiner").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("items", List.of(item))));
        if (cookie != null) req = req.cookie(cookie);
        return mockMvc.perform(req).andReturn();
    }

    // Tên GVPB theo thứ tự (1, 2) của sinh viên, đọc thẳng DB sau khi đẩy thay đổi JPA (vẫn rollback)
    private List<String> examinersOf(String studentCode) {
        entityManager.flush();
        return jdbcTemplate.queryForList("SELECT CONCAT(a.first_name, ' ', a.last_name) FROM examiner_assignment ea "
                + "JOIN defense_council_member m ON m.id = ea.council_member_id JOIN teacher t ON t.id = m.teacher_id "
                + "JOIN account a ON a.id = t.account_id JOIN defense_assignment d ON d.id = ea.defense_assignment_id "
                + "JOIN thesis_topic tt ON tt.id = d.thesis_topic_id JOIN student s ON s.id = tt.student_id "
                + "WHERE s.student_code = ? ORDER BY ea.examiner_order", String.class, studentCode);
    }

    private int notificationCount() {
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notification", Integer.class);
        return n == null ? 0 : n;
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
