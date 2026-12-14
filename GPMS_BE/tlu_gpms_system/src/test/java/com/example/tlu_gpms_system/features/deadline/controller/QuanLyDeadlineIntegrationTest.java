package com.example.tlu_gpms_system.features.deadline.controller;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Kế hoạch & Tiến độ của Trưởng bộ môn (/department/schedule).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/deadline/QuanLyDeadline.lecturer.spec.ts.
 * ITC182 (thiết lập mốc chưa có → tạo bản ghi mới) CHỈ chạy ở đây vì BE không có API xóa mốc, MockMvc tự rollback.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Deadline Plan Management",
        sheet = "QuanLyDeadline",
        requirement = "Verify that a Head of Major views and configures the start / end time of the thesis progress deadlines of a semester",
        description = "\"Kế hoạch & Tiến độ\" screen (/department/schedule)",
        precondition = "The ongoing \"Học kỳ 1 năm học 2026-2027\" has 2 configured deadlines; \"Học kỳ 2 năm học 2026-2027\" has none")
class QuanLyDeadlineIntegrationTest {

    private static final String FN_VIEW = "View Deadline Plan";
    private static final String FN_UPDATE = "Configure Deadline Time";

    private static final String HK1 = "Học kỳ 1 năm học 2026-2027";
    private static final String HK2 = "Học kỳ 2 năm học 2026-2027";

    private static final String PRE_BASE = "The Head of Major is logged in. \"Học kỳ 1 năm học 2026-2027\" (01/08/2026 – 31/01/2027, ongoing) has 2 configured deadlines: \"Đăng kí giáo viên hướng dẫn\" (17h48 08/10/2026 – 17h48 02/11/2026, ended) and \"Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN\" (17h49 23/11/2026 – 17h49 25/11/2026); the other deadlines are not configured";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie tbm;
    private String hk1Id;
    private String hk2Id;
    private JsonNode dangKy;   // mốc "Đăng kí giáo viên hướng dẫn" của HK1
    private JsonNode tbmChot;  // mốc "Hạn TBM chốt & gửi danh sách GVHD dự kiến" của HK2 (chưa thiết lập)

    @BeforeEach
    void setUp() throws Exception {
        tbm = cookieOf("HEAD_OF_MAJOR");
        hk1Id = body(mockMvc.perform(get("/semester/current").cookie(tbm)).andReturn()).path("data").path("publicId").asText();
        for (JsonNode s : body(mockMvc.perform(get("/semester").param("size", "50").cookie(tbm)).andReturn()).path("data").path("content")) {
            if (HK2.equals(s.path("name").asText())) hk2Id = s.path("publicId").asText();
        }
        dangKy = find(getDeadlines(hk1Id).path("data").path("giaoNhanDeadlines"), "DANG_KY_GVHD");
        tbmChot = find(getDeadlines(hk2Id).path("data").path("giaoNhanDeadlines"), "TBM_CHOT_DS_GVHD_DU_KIEN");
        assertThat(dangKy.path("startDate").asText()).startsWith("2026-10-08T17:48");
        assertThat(dangKy.path("endDate").asText()).startsWith("2026-11-02T17:48");
        assertThat(deadlineCount(HK1)).isEqualTo(2);
        assertThat(deadlineCount(HK2)).isZero();
    }

    // ================================================================ Xem

    @Test
    @IntegrationTestCase(id = "ITC174", function = FN_VIEW,
            description = "Verify that the deadline plan of the current semester can be loaded",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /api/v1/deadlines with semester \"Học kỳ 1 năm học 2026-2027\".",
            expected = "1. The API returns HTTP 200 with code = 1000; the data has 3 \"Giao nhận\" deadlines, 1 \"Thực hiện\" deadline and 5 \"Đánh giá\" deadlines.\n"
                    + "2. \"Đăng kí giáo viên hướng dẫn\" runs 08/10/2026 17:48 – 02/11/2026 17:48; \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" has no time.\n"
                    + "3. The semester has exactly 2 stored deadlines.",
            precondition = PRE_BASE)
    void ITC174_getDeadlinesCurrentSemester() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", hk1Id).cookie(tbm)).andReturn(), 200, 1000).path("data");
        assertThat(data.path("giaoNhanDeadlines")).hasSize(3);
        assertThat(data.path("thucHienDeadlines")).hasSize(1);
        assertThat(data.path("danhGiaDeadlines")).hasSize(5);
        JsonNode dk = find(data.path("giaoNhanDeadlines"), "DANG_KY_GVHD");
        assertThat(dk.path("name").asText()).isEqualTo("Đăng kí giáo viên hướng dẫn");
        assertThat(dk.path("startDate").asText()).startsWith("2026-10-08T17:48");
        assertThat(dk.path("endDate").asText()).startsWith("2026-11-02T17:48");
        JsonNode chot = find(data.path("giaoNhanDeadlines"), "TBM_CHOT_DS_GVHD_DU_KIEN");
        assertThat(chot.path("startDate").isNull()).isTrue();
        assertThat(chot.path("endDate").isNull()).isTrue();
        assertThat(deadlineCount(HK1)).isEqualTo(2);
    }

    @Test
    @IntegrationTestCase(id = "ITC175", function = FN_VIEW,
            description = "Verify the deadlines of the \"Đánh giá đồ án\" phase of the current semester",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /api/v1/deadlines with semester \"Học kỳ 1 năm học 2026-2027\" and inspect the deadlines of the evaluation phase.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The evaluation phase has 5 deadlines; \"Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN\" runs 23/11/2026 17:49 – 25/11/2026 17:49.",
            precondition = PRE_BASE)
    void ITC175_evaluationStage() throws Exception {
        JsonNode list = expect(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", hk1Id).cookie(tbm)).andReturn(), 200, 1000)
                .path("data").path("danhGiaDeadlines");
        assertThat(list).hasSize(5);
        JsonNode toChuc = find(list, "TO_CHUC_HOI_DONG_BAO_VE");
        assertThat(toChuc.path("name").asText()).isEqualTo("Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN");
        assertThat(toChuc.path("startDate").asText()).startsWith("2026-11-23T17:49");
        assertThat(toChuc.path("endDate").asText()).startsWith("2026-11-25T17:49");
    }

    @Test
    @IntegrationTestCase(id = "ITC176", function = FN_VIEW,
            description = "Verify the plan of a semester that has no configured deadline",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /api/v1/deadlines with semester \"Học kỳ 2 năm học 2026-2027\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and all 9 template deadlines, none of them with a time.\n"
                    + "2. No deadline of \"Học kỳ 2\" is stored.",
            precondition = PRE_BASE + "; \"Học kỳ 2 năm học 2026-2027\" (01/02/2027 – 31/07/2027) has no configured deadline")
    void ITC176_semesterWithoutDeadlines() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", hk2Id).cookie(tbm)).andReturn(), 200, 1000).path("data");
        int total = 0;
        for (String key : List.of("giaoNhanDeadlines", "thucHienDeadlines", "danhGiaDeadlines")) {
            for (JsonNode d : data.path(key)) {
                total++;
                assertThat(d.path("startDate").isNull()).as(d.path("code").asText()).isTrue();
                assertThat(d.path("endDate").isNull()).as(d.path("code").asText()).isTrue();
            }
        }
        assertThat(total).isEqualTo(9);
        assertThat(deadlineCount(HK2)).isZero();
    }

    // ================================================================ Thiết lập

    @Test
    @IntegrationTestCase(id = "ITC177", function = FN_UPDATE,
            description = "Verify that the end time of a configured deadline can be changed",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /api/v1/deadlines/batch-update with semester \"Học kỳ 1 năm học 2026-2027\" and 1 deadline \"Đăng kí giáo viên hướng dẫn\": unchanged start, end 2026-11-01T17:48:00.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật kế hoạch mốc thời hạn thành công\".\n"
                    + "2. The deadline ends at 2026-11-01 17:48 with ended status; the semester still has exactly 2 stored deadlines.",
            precondition = PRE_BASE)
    void ITC177_updateExistingDeadline() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk1Id, item(dangKy, dangKy.path("startDate").asText(), "2026-11-01T17:48:00")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật kế hoạch mốc thời hạn thành công");
        Map<String, Object> row = deadlineRow(HK1, "DANG_KY_GVHD");
        assertThat(row.get("end_date").toString()).startsWith("2026-11-01 17:48:00");
        assertThat(row.get("status")).isEqualTo("COMPLETED");
        assertThat(deadlineCount(HK1)).isEqualTo(2);
    }

    @Test
    @IntegrationTestCase(id = "ITC178", function = FN_UPDATE,
            description = "Verify that the deadline time is unchanged when nothing is saved",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Do not call the update API; call GET /api/v1/deadlines again with semester \"Học kỳ 1 năm học 2026-2027\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. \"Đăng kí giáo viên hướng dẫn\" still ends at 02/11/2026 17:48.",
            precondition = PRE_BASE)
    void ITC178_noSaveKeepsDeadline() throws Exception {
        JsonNode dk = find(expect(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", hk1Id).cookie(tbm)).andReturn(), 200, 1000)
                .path("data").path("giaoNhanDeadlines"), "DANG_KY_GVHD");
        assertThat(dk.path("endDate").asText()).startsWith("2026-11-02T17:48");
    }

    @Test
    @IntegrationTestCase(id = "ITC179", function = FN_UPDATE,
            description = "Verify that a deadline whose end time is before its start time is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /api/v1/deadlines/batch-update with deadline \"Đăng kí giáo viên hướng dẫn\": unchanged start (08/10/2026 17:48), end 2026-10-01T08:00:00.",
            expected = "1. The API returns HTTP 400 with code = 3062 and message \"Thời gian bắt đầu phải trước hoặc bằng thời gian kết thúc\".\n"
                    + "2. The deadline is unchanged.",
            precondition = PRE_BASE)
    void ITC179_endBeforeStart() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk1Id, item(dangKy, dangKy.path("startDate").asText(), "2026-10-01T08:00:00")), 400, 3062);
        assertThat(res.path("message").asText()).isEqualTo("Thời gian bắt đầu phải trước hoặc bằng thời gian kết thúc");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC180", function = FN_UPDATE,
            description = "Verify that a deadline outside the semester period is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /api/v1/deadlines/batch-update with deadline \"Đăng kí giáo viên hướng dẫn\": unchanged start, end 2027-02-05T08:00:00 (after the semester end date 31/01/2027).",
            expected = "1. The API returns HTTP 400 with code = 3183 and message \"Thời gian của mốc phải nằm trong khoảng thời gian của học kỳ\".\n"
                    + "2. The deadline is unchanged.",
            precondition = PRE_BASE)
    void ITC180_outOfSemester() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk1Id, item(dangKy, dangKy.path("startDate").asText(), "2027-02-05T08:00:00")), 400, 3183);
        assertThat(res.path("message").asText()).isEqualTo("Thời gian của mốc phải nằm trong khoảng thời gian của học kỳ");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC181", function = FN_UPDATE,
            description = "Verify that a deadline with an empty start time is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /api/v1/deadlines/batch-update with deadline \"Đăng kí giáo viên hướng dẫn\": no start time, unchanged end.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Thời gian bắt đầu không được để trống\".\n"
                    + "2. The deadline is unchanged.",
            precondition = PRE_BASE)
    void ITC181_missingStartDate() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk1Id, item(dangKy, null, dangKy.path("endDate").asText())), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Thời gian bắt đầu không được để trống");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC182", function = FN_UPDATE,
            description = "Verify that a time can be configured for a deadline the semester does not have yet (MockMvc only)",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /api/v1/deadlines/batch-update with semester \"Học kỳ 2 năm học 2026-2027\", deadline \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\": 2027-02-10T08:00:00 – 2027-02-20T17:00:00.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật kế hoạch mốc thời hạn thành công\".\n"
                    + "2. \"Học kỳ 2\" has 1 stored deadline: \"Hạn TBM chốt & gửi danh sách GVHD dự kiến\" 10/02/2027 08:00 – 20/02/2027 17:00, with not-started status.",
            precondition = PRE_BASE + "; \"Học kỳ 2 năm học 2026-2027\" (01/02/2027 – 31/07/2027) has no configured deadline")
    void ITC182_createNewDeadline() throws Exception {
        JsonNode res = expect(batchUpdate(tbm, hk2Id, item(tbmChot, "2027-02-10T08:00:00", "2027-02-20T17:00:00")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật kế hoạch mốc thời hạn thành công");
        assertThat(deadlineCount(HK2)).isEqualTo(1);
        Map<String, Object> row = deadlineRow(HK2, "TBM_CHOT_DS_GVHD_DU_KIEN");
        assertThat(row.get("start_date").toString()).startsWith("2027-02-10 08:00:00");
        assertThat(row.get("end_date").toString()).startsWith("2027-02-20 17:00:00");
        assertThat(row.get("status")).isEqualTo("NOT_STARTED");
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-071", scenario = "A student calls the deadline update API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "PUT /api/v1/deadlines/batch-update (deadline \"Đăng kí giáo viên hướng dẫn\", unchanged time) with the Student session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; the deadline is unchanged")
    void TC_SEC_071_student_updateDeadline() throws Exception {
        JsonNode res = expect(batchUpdate(cookieOf("STUDENT"), hk1Id,
                item(dangKy, dangKy.path("startDate").asText(), "2026-11-01T17:48:00")), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertUnchanged();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-072", scenario = "An unauthenticated user calls the deadline update API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent",
            when = "PUT /api/v1/deadlines/batch-update",
            then = "HTTP 401, code = 2000; the deadline is unchanged")
    void TC_SEC_072_anonymous_updateDeadline() throws Exception {
        expect(batchUpdate(null, hk1Id, item(dangKy, dangKy.path("startDate").asText(), "2026-11-01T17:48:00")), 401, 2000);
        assertUnchanged();
    }

    // ================================================================ helpers

    private Cookie cookieOf(String role) {
        String sql = "HEAD_OF_MAJOR".equals(role)
                ? "SELECT a.id FROM account a JOIN major m ON m.head_account_id = a.id JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 AND m.code = 'KTPM01' ORDER BY a.id LIMIT 1"
                : "SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id WHERE ur.role_name = ? AND a.status = 1 ORDER BY a.id LIMIT 1";
        List<Long> ids = "HEAD_OF_MAJOR".equals(role)
                ? jdbcTemplate.queryForList(sql, Long.class)
                : jdbcTemplate.queryForList(sql, Long.class, role);
        assertThat(ids).as("Không có tài khoản " + role).isNotEmpty();
        Account account = accountRepository.findByIdAndStatus(ids.get(0)).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private JsonNode getDeadlines(String semesterId) throws Exception {
        return body(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", semesterId).cookie(tbm)).andReturn());
    }

    private static Map<String, Object> item(JsonNode deadline, String start, String end) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("deadlineId", deadline.path("deadlineId").isNull() ? null : deadline.path("deadlineId").asText());
        m.put("templateId", deadline.path("templateId").asText());
        m.put("startDate", start);
        m.put("endDate", end);
        return m;
    }

    private MvcResult batchUpdate(Cookie cookie, String semesterId, Map<String, Object> item) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("semesterId", semesterId);
        payload.put("deadlines", List.of(item));
        var req = put("/api/v1/deadlines/batch-update").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload));
        if (cookie != null) req = req.cookie(cookie);
        return mockMvc.perform(req).andReturn();
    }

    private int deadlineCount(String semesterName) {
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM semester_deadlines d JOIN semester s ON s.id = d.semester_id "
                + "WHERE s.name = ?", Integer.class, semesterName);
        return n == null ? 0 : n;
    }

    private Map<String, Object> deadlineRow(String semesterName, String code) {
        // Đẩy thay đổi JPA xuống DB trước khi đọc bằng JDBC (cùng transaction, vẫn rollback)
        entityManager.flush();
        return jdbcTemplate.queryForMap("SELECT DATE_FORMAT(d.start_date, '%Y-%m-%d %H:%i:%s') AS start_date, "
                + "DATE_FORMAT(d.end_date, '%Y-%m-%d %H:%i:%s') AS end_date, d.status FROM semester_deadlines d "
                + "JOIN semester s ON s.id = d.semester_id JOIN deadline_templates t ON t.id = d.template_id "
                + "WHERE s.name = ? AND t.code = ?", semesterName, code);
    }

    private void assertUnchanged() {
        Map<String, Object> row = deadlineRow(HK1, "DANG_KY_GVHD");
        assertThat(row.get("start_date").toString()).startsWith("2026-10-08 17:48");
        assertThat(row.get("end_date").toString()).startsWith("2026-11-02 17:48");
    }

    private static JsonNode find(JsonNode list, String code) {
        for (JsonNode d : list) if (code.equals(d.path("code").asText())) return d;
        throw new AssertionError("Không có mốc " + code);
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
