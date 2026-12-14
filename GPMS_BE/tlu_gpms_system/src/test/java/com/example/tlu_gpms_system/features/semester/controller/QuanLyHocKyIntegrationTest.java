package com.example.tlu_gpms_system.features.semester.controller;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.entity.SemesterConfig;
import com.example.tlu_gpms_system.features.semester.repository.SemesterConfigRepository;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Quản lý học kỳ của Quản trị viên (/admin/semesters).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/semester/QuanLyHocKy.lecturer.spec.ts.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback nên học kỳ / khung chuẩn không bị đổi thật.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Semester Management",
        sheet = "QuanLyHocKy",
        requirement = "Verify that an Admin views, searches and filters semesters, updates semester periods and configures the standard semester period",
        description = "\"Quản lý học kỳ\" screen (/admin/semesters)",
        precondition = "The system has \"Học kỳ 1 năm học 2026-2027\" (ongoing) and \"Học kỳ 2 năm học 2026-2027\" (not started)")
class QuanLyHocKyIntegrationTest {

    private static final String FN_LIST = "View Semester List";
    private static final String FN_UPDATE = "Update Semester Period";
    private static final String FN_CONFIG = "Configure Standard Semester Period";

    private static final String HK1 = "Học kỳ 1 năm học 2026-2027";
    private static final String HK2 = "Học kỳ 2 năm học 2026-2027";

    private static final String PRE_BASE = "The Admin (ADMIN) is logged in. The system has 2 semesters: \"Học kỳ 1 năm học 2026-2027\" (01/08/2026 – 31/01/2027, \"Đang diễn ra\") and \"Học kỳ 2 năm học 2026-2027\" (01/02/2027 – 31/07/2027, \"Chưa bắt đầu\")";
    private static final String PRE_CONFIG = PRE_BASE + "; standard period: \"Học kỳ 1\" from 01/08 to 31/01, \"Học kỳ 2\" from 01/02 to 31/07";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private SemesterConfigRepository semesterConfigRepository;

    private Cookie admin;
    private String hk2Id;

    @BeforeEach
    void setUp() {
        admin = cookieOf("ADMIN");
        Semester hk1 = semester(HK1);
        Semester hk2 = semester(HK2);
        // Tiền điều kiện: dữ liệu đúng như mô tả trong annotation
        assertThat(hk1.getStartDate()).isEqualTo(LocalDate.of(2026, 8, 1));
        assertThat(hk1.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 31));
        assertThat(hk2.getStartDate()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(hk2.getEndDate()).isEqualTo(LocalDate.of(2027, 7, 31));
        assertThat(semesterRepository.count()).isEqualTo(2);
        hk2Id = hk2.getPublicId().toString();
    }

    // ================================================================ Danh sách

    @Test
    @IntegrationTestCase(id = "ITC162", function = FN_LIST,
            description = "Verify that the semester list can be loaded",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /semester.",
            expected = "1. The API returns HTTP 200 with code = 1000 and a total of 2 semesters.\n"
                    + "2. The data has \"Học kỳ 2 năm học 2026-2027\" (01-02-2027 – 31-07-2027, \"Chưa bắt đầu\") and \"Học kỳ 1 năm học 2026-2027\" (01-08-2026 – 31-01-2027, \"Đang diễn ra\").",
            precondition = PRE_BASE)
    void ITC162_listSemesters() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semester").cookie(admin)).andReturn(), 200, 1000).path("data");
        assertThat(data.path("totalElements").asInt()).isEqualTo(2);
        Map<String, JsonNode> byName = byName(data.path("content"));
        assertThat(byName.get(HK2).path("startDate").asText()).isEqualTo("01-02-2027");
        assertThat(byName.get(HK2).path("endDate").asText()).isEqualTo("31-07-2027");
        assertThat(byName.get(HK2).path("statusCode").asText()).isEqualTo("UPCOMING");
        assertThat(byName.get(HK1).path("startDate").asText()).isEqualTo("01-08-2026");
        assertThat(byName.get(HK1).path("endDate").asText()).isEqualTo("31-01-2027");
        assertThat(byName.get(HK1).path("statusCode").asText()).isEqualTo("ONGOING");
    }

    @Test
    @IntegrationTestCase(id = "ITC163", function = FN_LIST,
            description = "Verify that semesters can be searched by name",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /semester with keyword = \"Học kỳ 2\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Exactly 1 semester \"Học kỳ 2 năm học 2026-2027\" is returned.",
            precondition = PRE_BASE)
    void ITC163_searchByName() throws Exception {
        JsonNode content = expect(mockMvc.perform(get("/semester").param("keyword", "Học kỳ 2").cookie(admin)).andReturn(), 200, 1000)
                .path("data").path("content");
        assertThat(names(content)).containsExactly(HK2);
    }

    @Test
    @IntegrationTestCase(id = "ITC164", function = FN_LIST,
            description = "Verify that semesters can be filtered by status \"Đang diễn ra\"",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /semester with status = ONGOING.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Only \"Học kỳ 1 năm học 2026-2027\" with status \"Đang diễn ra\" is returned.",
            precondition = PRE_BASE)
    void ITC164_filterOngoing() throws Exception {
        JsonNode content = expect(mockMvc.perform(get("/semester").param("status", "ONGOING").cookie(admin)).andReturn(), 200, 1000)
                .path("data").path("content");
        assertThat(names(content)).containsExactly(HK1);
        assertThat(content.get(0).path("statusCode").asText()).isEqualTo("ONGOING");
    }

    @Test
    @IntegrationTestCase(id = "ITC165", function = FN_LIST,
            description = "Verify searching with a keyword that matches no semester",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /semester with keyword = \"Học kỳ 9\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The list is empty and the total number of semesters is 0.",
            precondition = PRE_BASE)
    void ITC165_searchNoMatch() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semester").param("keyword", "Học kỳ 9").cookie(admin)).andReturn(), 200, 1000).path("data");
        assertThat(data.path("content")).isEmpty();
        assertThat(data.path("totalElements").asInt()).isZero();
    }

    // ================================================================ Sửa thời gian

    @Test
    @IntegrationTestCase(id = "ITC166", function = FN_UPDATE,
            description = "Verify changing the end date of a semester that has not started without applying it to later years",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /semester/{public id of \"Học kỳ 2 năm học 2026-2027\"} with start date 2027-02-01 and end date 2027-07-30, without applying to later years.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật thời gian học kỳ thành công\".\n"
                    + "2. The semester ends on 2027-07-30 and is still not started; the standard period is unchanged (\"Học kỳ 2\" ends on 31/07).",
            precondition = PRE_CONFIG)
    void ITC166_updateEndDate_notApplyFuture() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-02-01", "2027-07-30", false), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật thời gian học kỳ thành công");
        Semester hk2 = semester(HK2);
        assertThat(hk2.getEndDate()).isEqualTo(LocalDate.of(2027, 7, 30));
        assertThat(hk2.getStatus()).isEqualTo(SemesterStatus.UPCOMING);
        assertThat(config().getTerm2EndDay()).isEqualTo(31);
    }

    @Test
    @IntegrationTestCase(id = "ITC167", function = FN_UPDATE,
            description = "Verify changing the semester end date and applying it as the standard period for later years",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /semester/{public id of \"Học kỳ 2 năm học 2026-2027\"} with start date 2027-02-01 and end date 2027-07-30, applying to later years.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật thời gian học kỳ thành công\".\n"
                    + "2. The semester ends on 2027-07-30; the standard period of \"Học kỳ 2\" changes to 01/02 – 30/07.",
            precondition = PRE_CONFIG)
    void ITC167_updateEndDate_applyFuture() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-02-01", "2027-07-30", true), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật thời gian học kỳ thành công");
        assertThat(semester(HK2).getEndDate()).isEqualTo(LocalDate.of(2027, 7, 30));
        SemesterConfig cfg = config();
        assertThat(List.of(cfg.getTerm2StartDay(), cfg.getTerm2StartMonth(), cfg.getTerm2EndDay(), cfg.getTerm2EndMonth()))
                .containsExactly(1, 2, 30, 7);
    }

    @Test
    @IntegrationTestCase(id = "ITC168", function = FN_UPDATE,
            description = "Verify that a semester whose end date is before its start date is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /semester/{public id of \"Học kỳ 2 năm học 2026-2027\"} with start date 2027-02-01 and end date 2027-01-15.",
            expected = "1. The API returns HTTP 400 with code = 3006 and message \"Ngày bắt đầu phải đứng trước ngày kết thúc\".\n"
                    + "2. The semester period is still 01/02/2027 – 31/07/2027.",
            precondition = PRE_BASE)
    void ITC168_updateEndBeforeStart() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-02-01", "2027-01-15", false), 400, 3006);
        assertThat(res.path("message").asText()).isEqualTo("Ngày bắt đầu phải đứng trước ngày kết thúc");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC169", function = FN_UPDATE,
            description = "Verify that a semester whose end date equals its start date is rejected (boundary value)",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /semester/{public id of \"Học kỳ 2 năm học 2026-2027\"} with start date 2027-02-01 and end date 2027-02-01.",
            expected = "1. The API returns HTTP 400 with code = 3006 and message \"Ngày bắt đầu phải đứng trước ngày kết thúc\".\n"
                    + "2. The semester period is still 01/02/2027 – 31/07/2027.",
            precondition = PRE_BASE)
    void ITC169_updateEndEqualsStart() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-02-01", "2027-02-01", false), 400, 3006);
        assertThat(res.path("message").asText()).isEqualTo("Ngày bắt đầu phải đứng trước ngày kết thúc");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC170", function = FN_UPDATE,
            description = "Verify that a semester period overlapping another semester is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /semester/{public id of \"Học kỳ 2 năm học 2026-2027\"} with start date 2027-01-15 (overlaps \"Học kỳ 1\", which ends on 31/01/2027) and end date 2027-07-31.",
            expected = "1. The API returns HTTP 409 with code = 3020 and message \"Khoảng thời gian học kỳ bị trùng lặp với học kỳ khác\".\n"
                    + "2. The semester period is still 01/02/2027 – 31/07/2027.",
            precondition = PRE_BASE)
    void ITC170_updateOverlap() throws Exception {
        JsonNode res = expect(putSemester(admin, "2027-01-15", "2027-07-31", false), 409, 3020);
        assertThat(res.path("message").asText()).isEqualTo("Khoảng thời gian học kỳ bị trùng lặp với học kỳ khác");
        assertUnchanged();
    }

    @Test
    @IntegrationTestCase(id = "ITC171", function = FN_UPDATE,
            description = "Verify that updating a semester with an empty start date is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /semester/{public id of \"Học kỳ 2 năm học 2026-2027\"} without a start date, with end date 2027-07-31.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Ngày bắt đầu không được để trống\".\n"
                    + "2. The semester is unchanged.",
            precondition = PRE_BASE)
    void ITC171_updateMissingStartDate() throws Exception {
        JsonNode res = expect(putSemester(admin, null, "2027-07-31", false), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Ngày bắt đầu không được để trống");
        assertUnchanged();
    }

    // ================================================================ Khung thời gian chuẩn

    @Test
    @IntegrationTestCase(id = "ITC172", function = FN_CONFIG,
            description = "Verify that the current standard period can be viewed",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /semester/config.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Data: \"Học kỳ 1\" from 01/08 to 31/01 and \"Học kỳ 2\" from 01/02 to 31/07.",
            precondition = PRE_CONFIG)
    void ITC172_getConfig() throws Exception {
        JsonNode d = expect(mockMvc.perform(get("/semester/config").cookie(admin)).andReturn(), 200, 1000).path("data");
        Map<String, Object> expected = defaultConfig();
        expected.forEach((k, v) -> assertThat(d.path(k).asInt()).as(k).isEqualTo(v));
    }

    @Test
    @IntegrationTestCase(id = "ITC173", function = FN_CONFIG,
            description = "Verify that the standard period of \"Học kỳ 2\" can be updated",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /semester/config with \"Học kỳ 2\" ending on 30 July, keeping the other dates.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật khung thời gian học kỳ thành công, các năm học tiếp theo sẽ tự động áp dụng\".\n"
                    + "2. The standard period of \"Học kỳ 2\" ends on 30/07; the number of semesters is unchanged (2) and the dates of existing semesters are unchanged.",
            precondition = PRE_CONFIG)
    void ITC173_updateConfig() throws Exception {
        Map<String, Object> body = defaultConfig();
        body.put("term2EndDay", 30);
        JsonNode res = expect(mockMvc.perform(put("/semester/config").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn(), 200, 1000);
        assertThat(res.path("message").asText())
                .isEqualTo("Cập nhật khung thời gian học kỳ thành công, các năm học tiếp theo sẽ tự động áp dụng");
        assertThat(config().getTerm2EndDay()).isEqualTo(30);
        assertThat(semesterRepository.count()).isEqualTo(2);
        assertThat(semester(HK1).getEndDate()).isEqualTo(LocalDate.of(2027, 1, 31));
        assertUnchanged();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-068", scenario = "A Head of Major calls the update semester API",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in", technique = Technique.EP,
            given = "Logged in with a Head of Major account (without the ADMIN role)",
            when = "PUT /semester/{public id of \"Học kỳ 2 năm học 2026-2027\"} with 01/02/2027 – 30/07/2027",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; the semester still ends on 31/07/2027")
    void TC_SEC_068_headOfMajor_updateSemester() throws Exception {
        JsonNode res = expect(putSemester(cookieOf("HEAD_OF_MAJOR"), "2027-02-01", "2027-07-30", false), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertUnchanged();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-069", scenario = "A student calls the API that changes the standard period",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "PUT /semester/config with \"Học kỳ 2\" ending on 30/07",
            then = "HTTP 403, code = 2001; the standard period of \"Học kỳ 2\" still ends on 31/07")
    void TC_SEC_069_student_updateConfig() throws Exception {
        Map<String, Object> body = defaultConfig();
        body.put("term2EndDay", 30);
        expect(mockMvc.perform(put("/semester/config").cookie(cookieOf("STUDENT")).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn(), 403, 2001);
        assertThat(config().getTerm2EndDay()).isEqualTo(31);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-070", scenario = "An unauthenticated user calls the update semester API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent",
            when = "PUT /semester/{public id of \"Học kỳ 2 năm học 2026-2027\"} with 01/02/2027 – 30/07/2027",
            then = "HTTP 401, code = 2000; the semester is unchanged")
    void TC_SEC_070_anonymous_updateSemester() throws Exception {
        expect(putSemester(null, "2027-02-01", "2027-07-30", false), 401, 2000);
        assertUnchanged();
    }

    // ================================================================ helpers

    private Cookie cookieOf(String role) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = ? AND a.status = 1 ORDER BY a.id LIMIT 1", Long.class, role);
        assertThat(ids).as("Không có tài khoản " + role).isNotEmpty();
        Account account = accountRepository.findByIdAndStatus(ids.get(0)).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private MvcResult putSemester(Cookie cookie, String start, String end, boolean applyFuture) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", HK2);
        body.put("startDate", start);
        body.put("endDate", end);
        body.put("applyToFutureSemesters", applyFuture);
        var req = put("/semester/" + hk2Id).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        if (cookie != null) req = req.cookie(cookie);
        return mockMvc.perform(req).andReturn();
    }

    private static Map<String, Object> defaultConfig() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("term1StartMonth", 8);
        m.put("term1StartDay", 1);
        m.put("term1EndMonth", 1);
        m.put("term1EndDay", 31);
        m.put("term2StartMonth", 2);
        m.put("term2StartDay", 1);
        m.put("term2EndMonth", 7);
        m.put("term2EndDay", 31);
        return m;
    }

    private Semester semester(String name) {
        return semesterRepository.findByName(name).orElseThrow(() -> new AssertionError("Không có học kỳ " + name));
    }

    private SemesterConfig config() {
        return semesterConfigRepository.findFirstByOrderByIdAsc().orElseThrow();
    }

    private void assertUnchanged() {
        Semester hk2 = semester(HK2);
        assertThat(hk2.getStartDate()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(hk2.getEndDate()).isEqualTo(LocalDate.of(2027, 7, 31));
    }

    private JsonNode expect(MvcResult result, int httpStatus, int code) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(result.getResponse().getStatus()).as("HTTP status, body = %s", json).isEqualTo(httpStatus);
        assertThat(json.path("code").asInt()).as("code, body = %s", json).isEqualTo(code);
        return json;
    }

    private static Map<String, JsonNode> byName(JsonNode list) {
        Map<String, JsonNode> m = new LinkedHashMap<>();
        for (JsonNode s : list) m.put(s.path("name").asText(), s);
        return m;
    }

    private static List<String> names(JsonNode list) {
        List<String> out = new ArrayList<>();
        for (JsonNode s : list) out.add(s.path("name").asText());
        return out;
    }
}
