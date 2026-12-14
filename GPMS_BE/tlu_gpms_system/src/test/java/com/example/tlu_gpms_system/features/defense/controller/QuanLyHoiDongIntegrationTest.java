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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Hội đồng bảo vệ của Trưởng bộ môn (/department/councils).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/QuanLyHoiDong.lecturer.spec.ts.
 * ITC189–ITC193 (tạo / sửa phòng / phân công thành viên / xóa hội đồng / sửa ngày chung) CHỈ chạy ở đây:
 * cần mở mốc "Thành lập hội đồng" (tạo bản ghi mốc không xóa được bằng API); MockMvc mở mốc trong transaction và tự rollback.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Defense Council Management",
        sheet = "QuanLyHoiDong",
        requirement = "Verify that a Head of Major creates, updates and deletes defense councils, assigns lecturers and assigns students to councils",
        description = "\"Hội đồng bảo vệ\" screen (/department/councils)",
        precondition = "\"Học kỳ 1 năm học 2026-2027\" has 8 councils of the major \"Kỹ thuật phần mềm\"; the \"Thành lập hội đồng\" deadline is not configured")
class QuanLyHoiDongIntegrationTest {

    private static final String FN_LIST = "View Defense Council List";
    private static final String FN_MEMBERS = "Assign Lecturers To Council";
    private static final String FN_STUDENTS = "Assign Students To Council";
    private static final String FN_WRITE = "Create / Update / Delete Council";

    private static final String BE_BLOCK_MESSAGE = "Thời hạn 'Thành lập hội đồng' chưa được thiết lập cho học kỳ này";

    private static final String PRE_BASE = "The Head of Major of \"Kỹ thuật phần mềm\" is logged in; \"Học kỳ 1 năm học 2026-2027\" has 8 councils of the major: \"HD KTPM 01\" (published, 5 members, 7 students) and \"HD KTPM 02\" – \"HD KTPM 08\" (draft, no members yet); the \"Thành lập hội đồng\" deadline of the semester is NOT configured; no student is waiting to be assigned to a council";
    private static final String PRE_OPEN = PRE_BASE + ". In the test, the \"Thành lập hội đồng\" deadline is opened from 01/11/2026 00:00 to 31/01/2027 23:00";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie tbm;
    private String semesterId;
    private String majorId;
    private Map<String, String> councilIds; // tên hội đồng → publicId

    @BeforeEach
    void setUp() throws Exception {
        tbm = cookieOf("HEAD_OF_MAJOR");
        semesterId = body(mockMvc.perform(get("/semester/current").cookie(tbm)).andReturn()).path("data").path("publicId").asText();
        majorId = body(mockMvc.perform(get("/teacher/managed-major").cookie(tbm)).andReturn()).path("data").path("publicId").asText();
        councilIds = new LinkedHashMap<>();
        for (JsonNode c : overview().path("data").path("councils")) councilIds.put(c.path("name").asText(), c.path("publicId").asText());
        assertThat(councilIds).hasSize(8);
        assertThat(memberCount("KTPM202602")).isZero();
    }

    // ================================================================ Danh sách

    @Test
    @IntegrationTestCase(id = "ITC183", function = FN_LIST,
            description = "Verify that a Head of Major can load the council overview of the major in the semester",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /defense-council with the current semester and the major \"Kỹ thuật phần mềm\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lấy tổng quan hội đồng bảo vệ thành công\".\n"
                    + "2. There are 8 councils from \"HD KTPM 01\" to \"HD KTPM 08\"; 7 councils do not have enough members; 0 students are waiting.",
            precondition = PRE_BASE)
    void ITC183_overview() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/defense-council").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy tổng quan hội đồng bảo vệ thành công");
        JsonNode d = res.path("data");
        List<String> names = new ArrayList<>();
        for (JsonNode c : d.path("councils")) names.add(c.path("name").asText());
        assertThat(names).containsExactly("HD KTPM 01", "HD KTPM 02", "HD KTPM 03", "HD KTPM 04",
                "HD KTPM 05", "HD KTPM 06", "HD KTPM 07", "HD KTPM 08");
        assertThat(d.path("incompleteCouncilCount").asInt()).isEqualTo(7);
        assertThat(d.path("waitingStudentCount").asInt()).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC184", function = FN_LIST,
            description = "Verify that creating councils is rejected when the \"Thành lập hội đồng\" deadline is not configured",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /defense-council/batch with quantity 9 and defense time 25/11/2026 08:00 – 25/11/2026 17:00.",
            expected = "1. The API returns HTTP 400 with code = 3064 and message \"Thời hạn 'Thành lập hội đồng' chưa được thiết lập cho học kỳ này\".\n"
                    + "2. The major still has 8 councils.",
            precondition = PRE_BASE)
    void ITC184_createBlockedWithoutMilestone() throws Exception {
        JsonNode res = expect(send(post("/defense-council/batch"), batchBody(9)), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(BE_BLOCK_MESSAGE);
        assertThat(councilCount()).isEqualTo(8);
    }

    @Test
    @IntegrationTestCase(id = "ITC185", function = FN_LIST,
            description = "Verify the members of a published council",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /defense-council and inspect council \"HD KTPM 01\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. \"HD KTPM 01\" is published with 7 students and 5 members: Chairperson \"Lê Hoàng Nam\", Secretary \"Nguyễn Kỹ thuật phần mềm\", Members \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\".",
            precondition = PRE_BASE)
    void ITC185_publishedCouncilMembers() throws Exception {
        JsonNode c01 = null;
        for (JsonNode c : expect(mockMvc.perform(get("/defense-council").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(tbm)).andReturn(), 200, 1000).path("data").path("councils")) {
            if ("HD KTPM 01".equals(c.path("name").asText())) c01 = c;
        }
        assertThat(c01).isNotNull();
        assertThat(c01.path("status").asText()).isEqualTo("PUBLISHED");
        assertThat(c01.path("studentCount").asInt()).isEqualTo(7);
        Map<String, String> roles = new LinkedHashMap<>();
        for (JsonNode m : c01.path("members")) roles.put(m.path("fullName").asText(), m.path("role").asText());
        assertThat(roles).containsExactlyInAnyOrderEntriesOf(Map.of(
                "Lê Hoàng Nam", "CHAIRPERSON", "Nguyễn Kỹ thuật phần mềm", "SECRETARY",
                "Lê Văn Khoa", "COUNCIL_MEMBER", "Hoàng Thị Yến", "COUNCIL_MEMBER", "Lý Thị Thanh Thảo", "COUNCIL_MEMBER"));
    }

    // ================================================================ Thành viên

    @Test
    @IntegrationTestCase(id = "ITC186", function = FN_MEMBERS,
            description = "Verify that a Head of Major can load the candidate lecturer list for a council",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /defense-council/teacher with the semester and the major.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lấy danh sách giảng viên thành công\", returning as many lecturers as are stored in the database.\n"
                    + "2. \"Lê Hoàng Nam\" is marked as already belonging to council \"KTPM202601\".",
            precondition = PRE_BASE)
    void ITC186_candidateTeachers() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/defense-council/teacher").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy danh sách giảng viên thành công");
        // API trả về mọi giảng viên trong hệ thống; số lượng lấy từ DB vì DB local dùng chung, dữ liệu thay đổi
        assertThat(res.path("data").size())
                .isEqualTo(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM teacher", Integer.class))
                .isPositive();
        JsonNode nam = null;
        for (JsonNode t : res.path("data")) if ("Lê Hoàng Nam".equals(t.path("fullName").asText())) nam = t;
        assertThat(nam).isNotNull();
        assertThat(nam.path("isAssigned").asBoolean()).isTrue();
        assertThat(nam.path("assignedCouncilCodes").toString()).contains("KTPM202601");
    }

    @Test
    @IntegrationTestCase(id = "ITC187", function = FN_MEMBERS,
            description = "Verify that saving members of a draft council is rejected when the \"Thành lập hội đồng\" deadline is not configured",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /defense-council/{id of \"HD KTPM 02\"}/member with 1 member: lecturer \"Đỗ Đức Long\" as Chairperson.",
            expected = "1. The API returns HTTP 400 with code = 3064 and message \"Thời hạn 'Thành lập hội đồng' chưa được thiết lập cho học kỳ này\".\n"
                    + "2. \"HD KTPM 02\" still has no members.",
            precondition = PRE_BASE)
    void ITC187_assignMembersBlocked() throws Exception {
        long teacherId = teacherIdByName("Đỗ Đức Long");
        JsonNode res = expect(send(put("/defense-council/" + councilIds.get("HD KTPM 02") + "/member"),
                Map.of("members", List.of(Map.of("teacherId", teacherId, "role", "CHAIRPERSON")))), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(BE_BLOCK_MESSAGE);
        assertThat(memberCount("KTPM202602")).isZero();
    }

    // ================================================================ Sinh viên

    @Test
    @IntegrationTestCase(id = "ITC188", function = FN_STUDENTS,
            description = "Verify that a Head of Major can load eligible students that are unassigned and assigned to councils",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /defense-council/student with assigned = false.\n"
                    + "3. Call GET /defense-council/student with assigned = true.",
            expected = "1. With assigned = false: HTTP 200 with code = 1000 and an empty list.\n"
                    + "2. With assigned = true: HTTP 200 with code = 1000; the list contains student \"SV1 Test Đạt\" (99B14001) in council \"HD KTPM 01\".",
            precondition = PRE_BASE + "; student \"SV1 Test Đạt\" (99B14001) is assigned to \"HD KTPM 01\"")
    void ITC188_eligibleStudents() throws Exception {
        JsonNode unassigned = expect(students(false), 200, 1000).path("data").path("content");
        assertThat(unassigned).isEmpty();
        JsonNode assigned = expect(students(true), 200, 1000).path("data").path("content");
        JsonNode dat = null;
        for (JsonNode s : assigned) if ("99B14001".equals(s.path("studentCode").asText())) dat = s;
        assertThat(dat).isNotNull();
        assertThat(dat.path("studentName").asText()).isEqualTo("SV1 Test Đạt");
        assertThat(dat.path("councilName").asText()).isEqualTo("HD KTPM 01");
    }

    // ================================================================ Ghi (chỉ MockMvc)

    @Test
    @IntegrationTestCase(id = "ITC189", function = FN_WRITE,
            description = "Verify that a Head of Major can create one more council while the \"Thành lập hội đồng\" deadline is open (MockMvc only)",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /defense-council/batch with quantity 9 and defense time 25/11/2026 08:00 – 25/11/2026 17:00.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Tạo danh sách hội đồng bảo vệ thành công\".\n"
                    + "2. One more council \"HD KTPM 09\" is created (code \"KTPM202609\", draft status); the major has 9 councils.",
            precondition = PRE_OPEN)
    void ITC189_batchCreate() throws Exception {
        openFormationMilestone();
        JsonNode res = expect(send(post("/defense-council/batch"), batchBody(9)), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Tạo danh sách hội đồng bảo vệ thành công");
        assertThat(res.path("data")).hasSize(1);
        assertThat(res.path("data").get(0).path("name").asText()).isEqualTo("HD KTPM 09");
        assertThat(res.path("data").get(0).path("code").asText()).isEqualTo("KTPM202609");
        assertThat(res.path("data").get(0).path("status").asText()).isEqualTo("DRAFT");
        assertThat(councilCount()).isEqualTo(9);
    }

    @Test
    @IntegrationTestCase(id = "ITC190", function = FN_WRITE,
            description = "Verify that a Head of Major can update the defense room of a council (MockMvc only)",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PATCH /defense-council/{id of \"HD KTPM 02\"} with room \"P.301 – Nhà A1\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật hội đồng bảo vệ thành công\", and the returned room is \"P.301 – Nhà A1\".\n"
                    + "2. The defense room of \"HD KTPM 02\" is \"P.301 – Nhà A1\".",
            precondition = PRE_OPEN)
    void ITC190_updateLocation() throws Exception {
        openFormationMilestone();
        JsonNode res = expect(send(patch("/defense-council/" + councilIds.get("HD KTPM 02")), Map.of("location", "P.301 – Nhà A1")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật hội đồng bảo vệ thành công");
        assertThat(res.path("data").path("location").asText()).isEqualTo("P.301 – Nhà A1");
        entityManager.flush();
        assertThat(jdbcTemplate.queryForObject("SELECT location FROM defense_council WHERE code = 'KTPM202602'", String.class))
                .isEqualTo("P.301 – Nhà A1");
    }

    @Test
    @IntegrationTestCase(id = "ITC191", function = FN_WRITE,
            description = "Verify that a Head of Major can assign all 5 members to a draft council (MockMvc only)",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /defense-council/{id of \"HD KTPM 02\"}/member with 5 internal lecturers who do not belong to any council: 1 Chairperson, 1 Secretary and 3 Members.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Phân công thành viên hội đồng thành công\".\n"
                    + "2. \"HD KTPM 02\" has 5 members and changes to published status.",
            precondition = PRE_OPEN)
    void ITC191_assignFullMembers() throws Exception {
        openFormationMilestone();
        List<Long> ids = freeInternalTeacherIds(5);
        List<String> roles = List.of("CHAIRPERSON", "SECRETARY", "COUNCIL_MEMBER", "COUNCIL_MEMBER", "COUNCIL_MEMBER");
        List<Map<String, Object>> members = new ArrayList<>();
        for (int i = 0; i < 5; i++) members.add(Map.of("teacherId", ids.get(i), "role", roles.get(i)));
        JsonNode res = expect(send(put("/defense-council/" + councilIds.get("HD KTPM 02") + "/member"), Map.of("members", members)), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Phân công thành viên hội đồng thành công");
        assertThat(res.path("data").path("status").asText()).isEqualTo("PUBLISHED");
        assertThat(memberCount("KTPM202602")).isEqualTo(5);
    }

    @Test
    @IntegrationTestCase(id = "ITC192", function = FN_WRITE,
            description = "Verify that a Head of Major can delete a draft council without students (MockMvc only)",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call DELETE /defense-council/{id of \"HD KTPM 08\"}.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Xóa hội đồng bảo vệ thành công\".\n"
                    + "2. The major has 7 councils left and \"HD KTPM 08\" no longer exists.",
            precondition = PRE_OPEN)
    void ITC192_deleteDraftCouncil() throws Exception {
        openFormationMilestone();
        JsonNode res = expect(mockMvc.perform(delete("/defense-council/" + councilIds.get("HD KTPM 08")).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Xóa hội đồng bảo vệ thành công");
        assertThat(councilCount()).isEqualTo(7);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_council WHERE code = 'KTPM202608'", Integer.class)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC193", function = FN_WRITE,
            description = "Verify that a Head of Major can change the common defense date of the councils of the major (MockMvc only)",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PATCH /defense-council/defense-date with defense date 15/12/2026 08:00 – 15/12/2026 17:00.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật ngày bảo vệ chung của các hội đồng thành công\", returning 8 councils.\n"
                    + "2. Every council of the major starts its defense on 15/12/2026 and keeps its own time (\"HD KTPM 02\" starts at 08:00).",
            precondition = PRE_OPEN)
    void ITC193_updateCommonDefenseDate() throws Exception {
        openFormationMilestone();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("semesterId", semesterId);
        body.put("majorId", majorId);
        body.put("defenseStartTime", "2026-12-15T08:00:00");
        body.put("defenseEndTime", "2026-12-15T17:00:00");
        JsonNode res = expect(send(patch("/defense-council/defense-date"), body), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật ngày bảo vệ chung của các hội đồng thành công");
        assertThat(res.path("data")).hasSize(8);
        for (JsonNode c : res.path("data")) assertThat(c.path("defenseStartTime").asText()).startsWith("2026-12-15T");
        entityManager.flush();
        assertThat(jdbcTemplate.queryForObject("SELECT DATE_FORMAT(defense_start_time, '%Y-%m-%d %H:%i') FROM defense_council WHERE code = 'KTPM202602'",
                String.class)).isEqualTo("2026-12-15 08:00");
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-073", scenario = "A student calls the council overview API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "GET /defense-council (current semester, major \"Kỹ thuật phần mềm\") with the Student session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; the council list is not returned")
    void TC_SEC_073_student_overview() throws Exception {
        JsonNode res = expect(mockMvc.perform(get("/defense-council").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(cookieOf("STUDENT"))).andReturn(), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-074", scenario = "An unauthenticated user calls the delete council API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent; council \"HD KTPM 02\" exists",
            when = "DELETE /defense-council/{id of \"HD KTPM 02\"}",
            then = "HTTP 401, code = 2000; \"HD KTPM 02\" still exists")
    void TC_SEC_074_anonymous_deleteCouncil() throws Exception {
        expect(mockMvc.perform(delete("/defense-council/" + councilIds.get("HD KTPM 02"))).andReturn(), 401, 2000);
        assertThat(councilCount()).isEqualTo(8);
    }

    // ================================================================ helpers

    private Cookie cookieOf(String role) {
        List<Long> ids = "HEAD_OF_MAJOR".equals(role)
                ? jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN major m ON m.head_account_id = a.id JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 AND m.code = 'KTPM01' ORDER BY a.id LIMIT 1", Long.class)
                : jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = ? AND a.status = 1 ORDER BY a.id LIMIT 1", Long.class, role);
        assertThat(ids).as("Không có tài khoản " + role).isNotEmpty();
        Account account = accountRepository.findByIdAndStatus(ids.get(0)).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    // Mở mốc "Thành lập hội đồng" trong transaction của test (rollback sau test)
    private void openFormationMilestone() throws Exception {
        JsonNode data = body(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", semesterId).cookie(tbm)).andReturn()).path("data");
        JsonNode thanhLap = null;
        for (JsonNode d : data.path("danhGiaDeadlines")) if ("THANH_LAP_HOI_DONG".equals(d.path("code").asText())) thanhLap = d;
        assertThat(thanhLap).isNotNull();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("templateId", thanhLap.path("templateId").asText());
        item.put("startDate", "2026-11-01T00:00:00");
        item.put("endDate", "2027-01-31T23:00:00");
        expect(send(put("/api/v1/deadlines/batch-update"), Map.of("semesterId", semesterId, "deadlines", List.of(item))), 200, 1000);
    }

    private Map<String, Object> batchBody(int quantity) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("semesterId", semesterId);
        m.put("majorId", majorId);
        m.put("quantity", quantity);
        m.put("defenseStartTime", "2026-11-25T08:00:00");
        m.put("defenseEndTime", "2026-11-25T17:00:00");
        return m;
    }

    private MvcResult send(MockHttpServletRequestBuilder req, Object body) throws Exception {
        return mockMvc.perform(req.cookie(tbm).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private JsonNode overview() throws Exception {
        return body(mockMvc.perform(get("/defense-council").param("semesterId", semesterId).param("majorId", majorId).cookie(tbm)).andReturn());
    }

    private MvcResult students(boolean assigned) throws Exception {
        return mockMvc.perform(get("/defense-council/student").param("semesterId", semesterId).param("majorId", majorId)
                .param("assigned", String.valueOf(assigned)).param("size", "50").cookie(tbm)).andReturn();
    }

    private JsonNode candidates() throws Exception {
        return body(mockMvc.perform(get("/defense-council/teacher").param("semesterId", semesterId).param("majorId", majorId)
                .cookie(tbm)).andReturn()).path("data");
    }

    private long teacherIdByName(String name) throws Exception {
        for (JsonNode t : candidates()) if (name.equals(t.path("fullName").asText())) return t.path("teacherId").asLong();
        throw new AssertionError("Không có giảng viên " + name);
    }

    private List<Long> freeInternalTeacherIds(int n) throws Exception {
        List<Long> ids = new ArrayList<>();
        for (JsonNode t : candidates()) {
            if (!"EXTERNAL".equals(t.path("scope").asText()) && !t.path("isAssigned").asBoolean() && t.path("accountStatus").asBoolean()) {
                ids.add(t.path("teacherId").asLong());
            }
            if (ids.size() == n) break;
        }
        assertThat(ids).as("Cần %d giảng viên trong trường chưa thuộc hội đồng", n).hasSize(n);
        return ids;
    }

    private int councilCount() {
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_council dc JOIN semester s ON s.id = dc.semester_id "
                + "JOIN major m ON m.id = dc.major_id WHERE s.status = 'ONGOING' AND m.code = 'KTPM01'", Integer.class);
        return n == null ? 0 : n;
    }

    private int memberCount(String code) {
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_council_member x JOIN defense_council dc ON dc.id = x.council_id "
                + "WHERE dc.code = ?", Integer.class, code);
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
