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
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Integration test (MockMvc) chức năng Hội đồng đảm nhận của Chủ tịch / Thư ký hội đồng
 * (/lecturer/defense/councils và chi tiết hội đồng, tab Thành viên).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/HoiDongDamNhan.lecturer.spec.ts.
 * ITC326 (Chủ tịch) và ITC327 (Ủy viên) CHỈ chạy ở đây vì .env.e2e chưa có tài khoản Chủ tịch / Ủy viên.
 * Mọi API trong phạm vi chỉ đọc; vẫn chạy trong transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "My Council Management",
        sheet = "HoiDongDamNhan",
        requirement = "Verify that the Chairperson / Secretary views the list of their councils, the general information and the members of a council",
        description = "\"Hội đồng của tôi\" screen (/lecturer/defense/councils) and council detail",
        precondition = "\"HD KTPM 01\" is published with 5 members and 7 students")
class HoiDongDamNhanIntegrationTest {

    private static final String FN_LIST = "View My Council List";
    private static final String FN_DETAIL = "View Council Detail";

    private static final String SECRETARY = "Nguyễn Kỹ thuật phần mềm";
    private static final String CHAIR = "Lê Hoàng Nam";
    private static final String YEN = "Hoàng Thị Yến";

    private static final String COUNCIL_STATE = "\"HD KTPM 01\" (code \"KTPM202601\", \"Học kỳ 1 năm học 2026-2027\", published, defense 21/11/2026 08:00 – 23/11/2026 17:00, no room yet, 7 students) has Chairperson \"Lê Hoàng Nam\", Secretary \"Nguyễn Kỹ thuật phần mềm\" and Members \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\"";
    private static final String PRE_BASE = "The lecturer \"Nguyễn Kỹ thuật phần mềm\" is logged in and is the Secretary of exactly one council: " + COUNCIL_STATE;
    private static final String PRE_CHAIR = "The lecturer \"Lê Hoàng Nam\" (Chairperson) is logged in. " + COUNCIL_STATE;
    private static final String PRE_MEMBER = "The lecturer \"Hoàng Thị Yến\" (Member) is logged in. " + COUNCIL_STATE;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;

    private Cookie secretary;
    private String council01;
    private String council02;

    @BeforeEach
    void setUp() throws Exception {
        secretary = cookieOfTeacher(SECRETARY);
        JsonNode my = body(mockMvc.perform(get("/defense-council/my").cookie(secretary)).andReturn()).path("data");
        assertThat(my).hasSize(1);
        council01 = my.get(0).path("councilPublicId").asText();
        String semesterId = body(mockMvc.perform(get("/semester/current").cookie(secretary)).andReturn()).path("data").path("publicId").asText();
        String majorId = body(mockMvc.perform(get("/teacher/managed-major").cookie(secretary)).andReturn()).path("data").path("publicId").asText();
        for (JsonNode c : body(mockMvc.perform(get("/defense-council").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(secretary)).andReturn()).path("data").path("councils")) {
            if ("KTPM202602".equals(c.path("code").asText())) council02 = c.path("publicId").asText();
        }
        assertThat(council02).isNotBlank();
    }

    // ================================================================ Danh sách

    @Test
    @IntegrationTestCase(id = "ITC321", function = FN_LIST,
            description = "Verify that a lecturer can load the list of their councils with the role in each council",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call GET /defense-council/my.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. It returns 1 council \"KTPM202601\" \"HD KTPM 01\" with role Secretary, 7 students, published, defense from 21/11/2026 08:00, no room yet.",
            precondition = PRE_BASE)
    void ITC321_myCouncils() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/defense-council/my").cookie(secretary)).andReturn(), 200, 1000).path("data");
        assertThat(data).hasSize(1);
        JsonNode c = data.get(0);
        assertThat(c.path("code").asText()).isEqualTo("KTPM202601");
        assertThat(c.path("name").asText()).isEqualTo("HD KTPM 01");
        assertThat(c.path("myRole").asText()).isEqualTo("SECRETARY");
        assertThat(c.path("studentCount").asInt()).isEqualTo(7);
        assertThat(c.path("status").asText()).isEqualTo("PUBLISHED");
        assertThat(c.path("defenseStartTime").asText()).startsWith("2026-11-21T08:00");
        assertThat(c.path("location").isNull() || c.path("location").asText().isEmpty()).isTrue();
    }

    @Test
    @IntegrationTestCase(id = "ITC322", function = FN_LIST,
            description = "Verify that the councils of a lecturer are classified by role",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call GET /defense-council/my and count the councils by role.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. There are 0 councils with role Chairperson, 1 with role Secretary and 0 with role Member.",
            precondition = PRE_BASE)
    void ITC322_countByRole() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/defense-council/my").cookie(secretary)).andReturn(), 200, 1000).path("data");
        Map<String, Integer> byRole = new LinkedHashMap<>(Map.of("CHAIRPERSON", 0, "SECRETARY", 0, "COUNCIL_MEMBER", 0));
        for (JsonNode c : data) byRole.merge(c.path("myRole").asText(), 1, Integer::sum);
        assertThat(byRole).containsExactlyInAnyOrderEntriesOf(Map.of("CHAIRPERSON", 0, "SECRETARY", 1, "COUNCIL_MEMBER", 0));
    }

    // ================================================================ Chi tiết

    @Test
    @IntegrationTestCase(id = "ITC323", function = FN_DETAIL,
            description = "Verify that a lecturer can view the general information and member list of a council",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call GET /defense-council/{id of \"HD KTPM 01\"}/examiner.",
            expected = "1. The API returns HTTP 200 with code = 1000; \"KTPM202601\" \"HD KTPM 01\", no room yet, my role is Secretary, assigning examiners is allowed, 7 students.\n"
                    + "2. 5 members: \"Lê Hoàng Nam\" – Chairperson, \"Nguyễn Kỹ thuật phần mềm\" – Secretary, \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\" – Members.",
            precondition = PRE_BASE)
    void ITC323_councilDetail() throws Exception {
        JsonNode d = board(secretary, council01, 200, 1000).path("data");
        assertThat(d.path("code").asText()).isEqualTo("KTPM202601");
        assertThat(d.path("name").asText()).isEqualTo("HD KTPM 01");
        assertThat(d.path("location").isNull() || d.path("location").asText().isEmpty()).isTrue();
        assertThat(d.path("myRole").asText()).isEqualTo("SECRETARY");
        assertThat(d.path("canAssignExaminers").asBoolean()).isTrue();
        assertThat(d.path("students")).hasSize(7);
        Map<String, String> roles = new LinkedHashMap<>();
        for (JsonNode m : d.path("members")) roles.put(m.path("fullName").asText(), m.path("role").asText());
        assertThat(roles).containsExactlyInAnyOrderEntriesOf(Map.of(CHAIR, "CHAIRPERSON", SECRETARY, "SECRETARY",
                "Lê Văn Khoa", "COUNCIL_MEMBER", YEN, "COUNCIL_MEMBER", "Lý Thị Thanh Thảo", "COUNCIL_MEMBER"));
    }

    @Test
    @IntegrationTestCase(id = "ITC324", function = FN_DETAIL,
            description = "Verify that the Secretary has permission to manage the council (assign examiners)",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call GET /defense-council/{id of \"HD KTPM 01\"}/examiner.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. My role is Secretary, the council is published and assigning examiners is allowed.",
            precondition = PRE_BASE)
    void ITC324_secretaryCanManage() throws Exception {
        JsonNode d = board(secretary, council01, 200, 1000).path("data");
        assertThat(d.path("myRole").asText()).isEqualTo("SECRETARY");
        assertThat(d.path("status").asText()).isEqualTo("PUBLISHED");
        assertThat(d.path("canAssignExaminers").asBoolean()).isTrue();
    }

    @Test
    @IntegrationTestCase(id = "ITC325", function = FN_DETAIL,
            description = "Verify returning to the council list after viewing the council detail",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call GET /defense-council/{id of \"HD KTPM 01\"}/examiner, then call GET /defense-council/my again.",
            expected = "1. Both calls return HTTP 200 with code = 1000.\n"
                    + "2. The list still contains council \"KTPM202601\".",
            precondition = PRE_BASE)
    void ITC325_backToList() throws Exception {
        board(secretary, council01, 200, 1000);
        JsonNode data = expect(mockMvc.perform(get("/defense-council/my").cookie(secretary)).andReturn(), 200, 1000).path("data");
        assertThat(data.get(0).path("code").asText()).isEqualTo("KTPM202601");
    }

    @Test
    @IntegrationTestCase(id = "ITC326", function = FN_LIST,
            description = "Verify that the Chairperson can view their council and has management permission (MockMvc only)",
            procedure = "1. Log in as the Council Chairperson (\"Lê Hoàng Nam\").\n"
                    + "2. Call GET /defense-council/my.\n"
                    + "3. Call GET /defense-council/{id of \"HD KTPM 01\"}/examiner.",
            expected = "1. GET /defense-council/my returns HTTP 200 with code = 1000 and contains council \"KTPM202601\" with role Chairperson.\n"
                    + "2. The detail API returns HTTP 200 with code = 1000, my role is Chairperson and assigning examiners is allowed.",
            precondition = PRE_CHAIR)
    void ITC326_chairperson() throws Exception {
        Cookie chair = cookieOfTeacher(CHAIR);
        JsonNode c01 = null;
        for (JsonNode c : expect(mockMvc.perform(get("/defense-council/my").cookie(chair)).andReturn(), 200, 1000).path("data")) {
            if ("KTPM202601".equals(c.path("code").asText())) c01 = c;
        }
        assertThat(c01).isNotNull();
        assertThat(c01.path("myRole").asText()).isEqualTo("CHAIRPERSON");
        JsonNode d = board(chair, council01, 200, 1000).path("data");
        assertThat(d.path("myRole").asText()).isEqualTo("CHAIRPERSON");
        assertThat(d.path("canAssignExaminers").asBoolean()).isTrue();
    }

    @Test
    @IntegrationTestCase(id = "ITC327", function = FN_DETAIL,
            description = "Verify that a Member can only view the council and has no management permission (MockMvc only)",
            procedure = "1. Log in as a Council Member (\"Hoàng Thị Yến\").\n"
                    + "2. Call GET /defense-council/{id of \"HD KTPM 01\"}/examiner.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. My role is Member and assigning examiners is not allowed; the 5 members are still visible.",
            precondition = PRE_MEMBER)
    void ITC327_memberViewOnly() throws Exception {
        JsonNode d = board(cookieOfTeacher(YEN), council01, 200, 1000).path("data");
        assertThat(d.path("myRole").asText()).isEqualTo("COUNCIL_MEMBER");
        assertThat(d.path("canAssignExaminers").asBoolean()).isFalse();
        assertThat(d.path("members")).hasSize(5);
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-106", scenario = "A lecturer views the detail of a council they are not a member of",
            roleSession = "Lecturer \"Nguyễn Kỹ thuật phần mềm\" (Secretary of \"HD KTPM 01\"), logged in", technique = Technique.DECISION_TABLE,
            given = "The lecturer does not belong to council \"HD KTPM 02\"",
            when = "GET /defense-council/{id of \"HD KTPM 02\"}/examiner",
            then = "HTTP 403, code = 3120, message \"Bạn không phải là thành viên của Hội đồng này\"; no members / students are returned")
    void TC_SEC_106_notCouncilMember() throws Exception {
        JsonNode res = board(secretary, council02, 403, 3120);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không phải là thành viên của Hội đồng này");
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-107", scenario = "A student calls the my councils API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "GET /defense-council/my with the Student session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; no data is returned")
    void TC_SEC_107_student_myCouncils() throws Exception {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1", Long.class);
        JsonNode res = expect(mockMvc.perform(get("/defense-council/my").cookie(cookieOf(ids.get(0)))).andReturn(), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-108", scenario = "An unauthenticated user calls the my councils API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent",
            when = "GET /defense-council/my",
            then = "HTTP 401, code = 2000")
    void TC_SEC_108_anonymous_myCouncils() throws Exception {
        expect(mockMvc.perform(get("/defense-council/my")).andReturn(), 401, 2000);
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

    private JsonNode board(Cookie cookie, String councilId, int httpStatus, int code) throws Exception {
        return expect(mockMvc.perform(get("/defense-council/" + councilId + "/examiner").cookie(cookie)).andReturn(), httpStatus, code);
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
