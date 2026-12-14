package com.example.tlu_gpms_system.features.advisor.controller;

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
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình GVHD của kỳ của Trưởng bộ môn (/department/supervisors).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/advisor/QuanLyGVHDKy.lecturer.spec.ts.
 * ITC159–ITC161 (Import giáo viên chưa có trong hệ thống, Loại bỏ GVHD, Lưu thiết lập hạn mức) CHỈ chạy ở đây: dữ liệu tạo ra
 * (thông báo cho giảng viên, hạn mức của mọi GVHD) không dọn được bằng API, còn MockMvc tự rollback.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Semester Supervisor Management",
        sheet = "QuanLyGVHDKy",
        requirement = "Verify that a Head of Major views, filters, updates quotas, removes, imports and exports semester supervisors and configures quotas by academic title",
        description = "\"Hướng dẫn\" screen (/department/supervisors)",
        precondition = "The ongoing \"Học kỳ 1 năm học 2026-2027\" has 17 supervisors and the list is not finalized")
class QuanLyGVHDKyIntegrationTest {

    private static final String FN_LIST = "View Semester Supervisor List";
    private static final String FN_QUOTA = "Update Supervisor Quota";
    private static final String FN_REMOVE = "Remove Supervisor From Semester";
    private static final String FN_TITLE_QUOTA = "Configure Quota By Academic Title";
    private static final String FN_IMPORT = "Import GVHD";
    private static final String FN_EXPORT = "Export Supervisor List";

    private static final String PRE_BASE = "The Head of Major of \"Kỹ thuật phần mềm\" is logged in; the ongoing semester \"Học kỳ 1 năm học 2026-2027\" has 17 supervisors and the list is not finalized";
    private static final String PRE_TRANG = PRE_BASE + "; supervisor \"Phạm Thu Trang\" (\"TS.\", \"Kỹ thuật phần mềm\") has a quota of 2 students, supervises 0 students and has no pending registration";
    private static final String PRE_HAI = PRE_BASE + "; supervisor \"Nguyễn Văn Hải\" (\"ThS.\", \"Kỹ thuật phần mềm\") has a quota of 11 students and supervises 2 students";

    private static final long TRANG_ID = 25L;
    private static final long HAI_ID = 8L;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie tbm;
    private String semesterId;

    @BeforeEach
    void setUp() throws Exception {
        tbm = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN major m ON m.head_account_id = a.id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 "
                + "AND m.code = 'KTPM01' ORDER BY a.id LIMIT 1"));
        JsonNode cur = body(mockMvc.perform(get("/semester/current").cookie(tbm)).andReturn()).path("data");
        semesterId = cur.path("publicId").asText();
        assertThat(cur.path("isAdvisorAssignmentLocked").asBoolean()).isFalse();
        assertThat(activeAdvisorCount()).isEqualTo(17);
        assertThat(maxStudents(TRANG_ID)).isEqualTo(2);
        assertThat(maxStudents(HAI_ID)).isEqualTo(11);
    }

    // ================================================================ Danh sách

    @Test
    @IntegrationTestCase(id = "ITC147", function = FN_LIST,
            description = "Verify that the supervisor list of the ongoing semester can be loaded",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{ongoing semester id}/advisors.",
            expected = "1. The API returns HTTP 200 with code = 1000, message \"Lấy danh sách giáo viên hướng dẫn trong kỳ thành công\" and 17 supervisors.\n"
                    + "2. \"Phạm Thu Trang\": degree \"TS.\", major \"Kỹ thuật phần mềm\", internal, quota 2, supervising 0 students.",
            precondition = PRE_TRANG)
    void ITC147_listAdvisors() throws Exception {
        JsonNode res = expect(listAdvisors(null), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy danh sách giáo viên hướng dẫn trong kỳ thành công");
        assertThat(res.path("data")).hasSize(17);
        JsonNode trang = byName(res.path("data")).get("Phạm Thu Trang");
        assertThat(trang.path("academicTitle").asText()).isEqualTo("TS.");
        assertThat(trang.path("majorName").asText()).isEqualTo("Kỹ thuật phần mềm");
        assertThat(trang.path("isInternal").asBoolean()).isTrue();
        assertThat(trang.path("maxStudents").asInt()).isEqualTo(2);
        assertThat(trang.path("currentStudents").asInt()).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC148", function = FN_LIST,
            description = "Verify that supervisors can be searched by lecturer name",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisors with keyword = \"Phạm Thu Trang\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Exactly 1 supervisor \"Phạm Thu Trang\" is returned.",
            precondition = PRE_TRANG)
    void ITC148_searchByName() throws Exception {
        JsonNode data = expect(listAdvisors("Phạm Thu Trang"), 200, 1000).path("data");
        assertThat(names(data)).containsExactly("Phạm Thu Trang");
    }

    @Test
    @IntegrationTestCase(id = "ITC149", function = FN_LIST,
            description = "Verify the data of external supervisors in the semester list",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisors and inspect the external supervisors.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. There are exactly 4 external supervisors: \"Nguyễn Văn Bình\", \"Lý Thị Thanh Thảo\", \"Vũ Hải Yến\", \"Trịnh Quốc Bảo\", none of whom belongs to a major.",
            precondition = PRE_BASE + "; 4 of them are external supervisors")
    void ITC149_externalAdvisors() throws Exception {
        JsonNode data = expect(listAdvisors(null), 200, 1000).path("data");
        List<String> externals = new ArrayList<>();
        for (JsonNode a : data) {
            if (!a.path("isInternal").asBoolean()) {
                externals.add(a.path("name").asText());
                assertThat(a.path("majorName").isNull() || a.path("majorName").isMissingNode()).isTrue();
            }
        }
        assertThat(externals).containsExactlyInAnyOrder("Nguyễn Văn Bình", "Lý Thị Thanh Thảo", "Vũ Hải Yến", "Trịnh Quốc Bảo");
    }

    @Test
    @IntegrationTestCase(id = "ITC150", function = FN_LIST,
            description = "Verify the number of students supervised by the semester supervisors",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisors and inspect the supervisors who are supervising students.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Exactly 4 supervisors are supervising: \"Nguyễn Kỹ thuật phần mềm\" (1 student), \"Nguyễn Văn Hải\" (2 students), \"Trần Quốc Bảo\" (4 students), \"Nguyễn Văn Minh\" (3 students); \"Phạm Thu Trang\" has 0 students.",
            precondition = PRE_BASE + "; 4 supervisors are supervising at least 1 student")
    void ITC150_activeAdvisors() throws Exception {
        JsonNode data = expect(listAdvisors(null), 200, 1000).path("data");
        Map<String, Integer> active = new LinkedHashMap<>();
        for (JsonNode a : data) {
            if (a.path("currentStudents").asInt() > 0) active.put(a.path("name").asText(), a.path("currentStudents").asInt());
        }
        assertThat(active).containsExactlyInAnyOrderEntriesOf(Map.of(
                "Nguyễn Kỹ thuật phần mềm", 1, "Nguyễn Văn Hải", 2, "Trần Quốc Bảo", 4, "Nguyễn Văn Minh", 3));
    }

    @Test
    @IntegrationTestCase(id = "ITC151", function = FN_LIST,
            description = "Verify the supervisors of the major \"Hệ thống thông tin\" in the semester list",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisors and inspect the supervisors of the major \"Hệ thống thông tin\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Only 1 supervisor \"Trần Thị Hoa\" belongs to the major \"Hệ thống thông tin\".",
            precondition = PRE_BASE + "; \"Trần Thị Hoa\" is the only supervisor of the major \"Hệ thống thông tin\"")
    void ITC151_advisorsOfMajor() throws Exception {
        JsonNode data = expect(listAdvisors(null), 200, 1000).path("data");
        List<String> htt = new ArrayList<>();
        for (JsonNode a : data) if ("Hệ thống thông tin".equals(a.path("majorName").asText())) htt.add(a.path("name").asText());
        assertThat(htt).containsExactly("Trần Thị Hoa");
    }

    // ================================================================ Hạn mức

    @Test
    @IntegrationTestCase(id = "ITC152", function = FN_QUOTA,
            description = "Verify that the student quota of a supervisor can be increased",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /semesters/{semester id}/advisors/{lecturer id of \"Phạm Thu Trang\"}/quota with quota 3.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật hạn mức hướng dẫn cho giáo viên thành công\", and the returned quota is 3.\n"
                    + "2. The quota of \"Phạm Thu Trang\" in the semester is 3.",
            precondition = PRE_TRANG)
    void ITC152_increaseQuota() throws Exception {
        JsonNode res = expect(putQuota(tbm, TRANG_ID, 3), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật hạn mức hướng dẫn cho giáo viên thành công");
        assertThat(res.path("data").path("maxStudents").asInt()).isEqualTo(3);
        assertThat(maxStudents(TRANG_ID)).isEqualTo(3);
    }

    @Test
    @IntegrationTestCase(id = "ITC153", function = FN_QUOTA,
            description = "Verify that the quota cannot be reduced below the number of supervised students",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /semesters/{semester id}/advisors/{lecturer id of \"Nguyễn Văn Hải\"}/quota with quota 1.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Không thể giảm hạn mức xuống 1 vì giảng viên ... hiện đang hướng dẫn 2 sinh viên\".\n"
                    + "2. The quota is still 11.",
            precondition = PRE_HAI)
    void ITC153_decreaseQuotaBelowCurrent() throws Exception {
        JsonNode res = expect(putQuota(tbm, HAI_ID, 1), 400, 4000);
        assertThat(res.path("message").asText())
                .startsWith("Không thể giảm hạn mức xuống 1 vì giảng viên")
                .endsWith("hiện đang hướng dẫn 2 sinh viên");
        assertThat(maxStudents(HAI_ID)).isEqualTo(11);
    }

    // ================================================================ Loại bỏ

    @Test
    @IntegrationTestCase(id = "ITC154", function = FN_REMOVE,
            description = "Verify that a supervisor who is supervising students cannot be removed",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call DELETE /semesters/{semester id}/advisors/{lecturer id of \"Nguyễn Văn Hải\"}.",
            expected = "1. The API returns HTTP 400 with code = 4007 and a message starting with \"Không thể loại bỏ giảng viên\".\n"
                    + "2. \"Nguyễn Văn Hải\" is still a supervisor of the semester.",
            precondition = PRE_HAI)
    void ITC154_removeAdvisorWithStudents() throws Exception {
        JsonNode res = expect(mockMvc.perform(delete("/semesters/" + semesterId + "/advisors/" + HAI_ID).cookie(tbm)).andReturn(), 400, 4007);
        assertThat(res.path("message").asText()).startsWith("Không thể loại bỏ giảng viên");
        assertThat(advisorStatus(HAI_ID)).isEqualTo("ACTIVE");
    }

    @Test
    @IntegrationTestCase(id = "ITC160", function = FN_REMOVE,
            description = "Verify that a supervisor without students can be removed from the semester (MockMvc only)",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call DELETE /semesters/{semester id}/advisors/{lecturer id of \"Phạm Thu Trang\"}.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công\".\n"
                    + "2. \"Phạm Thu Trang\" is no longer in the semester supervisor list; the semester has 16 supervisors.",
            precondition = PRE_TRANG)
    void ITC160_removeAdvisor() throws Exception {
        JsonNode res = expect(mockMvc.perform(delete("/semesters/" + semesterId + "/advisors/" + TRANG_ID).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công");
        assertThat(advisorStatus(TRANG_ID)).isNull();
        assertThat(activeAdvisorCount()).isEqualTo(16);
    }

    // ================================================================ Hạn mức theo chức danh

    @Test
    @IntegrationTestCase(id = "ITC155", function = FN_TITLE_QUOTA,
            description = "Verify that the default quotas by academic title of the semester can be viewed",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /semesters/{semester id}/advisor-quotas.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Quotas (internal / external): \"Thạc sĩ\" 11 / 7, \"Tiến sĩ\" 14 / 10, \"Phó Giáo sư\" 19 / 16, \"Giáo sư\" 22 / 14.",
            precondition = PRE_BASE + "; the title quotas of the major \"Kỹ thuật phần mềm\" are \"ThS.\" 11/7, \"TS.\" 14/10, \"PGS.TS.\" 19/16, \"GS.TS.\" 22/14")
    void ITC155_getTitleQuotas() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/semesters/" + semesterId + "/advisor-quotas").cookie(tbm)).andReturn(), 200, 1000).path("data");
        Map<String, int[]> got = new LinkedHashMap<>();
        for (JsonNode q : data) got.put(q.path("titleName").asText(), new int[]{q.path("internalQuota").asInt(), q.path("externalQuota").asInt()});
        assertThat(got.get("Thạc sĩ")).containsExactly(11, 7);
        assertThat(got.get("Tiến sĩ")).containsExactly(14, 10);
        assertThat(got.get("Phó Giáo sư")).containsExactly(19, 16);
        assertThat(got.get("Giáo sư")).containsExactly(22, 14);
    }

    @Test
    @IntegrationTestCase(id = "ITC161", function = FN_TITLE_QUOTA,
            description = "Verify that the quotas by academic title can be saved (MockMvc only)",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /semesters/{semester id}/advisor-quotas with \"Thạc sĩ\" 12 / 7, \"Tiến sĩ\" 14 / 10, \"Phó Giáo sư\" 19 / 16, \"Giáo sư\" 22 / 14.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lưu thiết lập hạn mức theo chức danh thành công\".\n"
                    + "2. The returned internal quota of \"Thạc sĩ\" is 12; calling GET /semesters/{semester id}/advisor-quotas again also returns 12.",
            precondition = PRE_BASE + "; the internal quota of \"Thạc sĩ\" is 11")
    void ITC161_saveTitleQuotas() throws Exception {
        List<Map<String, Object>> payload = List.of(
                quota(1, "MASTER", 12, 7), quota(2, "DOCTOR", 14, 10),
                quota(3, "ASSOCIATE_PROFESSOR", 19, 16), quota(4, "PROFESSOR", 22, 14));
        JsonNode res = expect(mockMvc.perform(put("/semesters/" + semesterId + "/advisor-quotas").cookie(tbm)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(payload))).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lưu thiết lập hạn mức theo chức danh thành công");
        assertThat(masterInternal(res.path("data"))).isEqualTo(12);
        JsonNode again = expect(mockMvc.perform(get("/semesters/" + semesterId + "/advisor-quotas").cookie(tbm)).andReturn(), 200, 1000);
        assertThat(masterInternal(again.path("data"))).isEqualTo(12);
    }

    // ================================================================ Import

    @Test
    @IntegrationTestCase(id = "ITC156", function = FN_IMPORT,
            description = "Verify that importing supervisors from a non-.xlsx file is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /semesters/{semester id}/advisors/import-excel with file gvhd.docx.",
            expected = "1. The API returns HTTP 400 with code = 4005 and message \"Định dạng file tải lên không hợp lệ, yêu cầu file .xlsx\".\n"
                    + "2. The semester still has 17 supervisors.",
            precondition = PRE_BASE)
    void ITC156_importWrongFormat() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "gvhd.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Day khong phai file Excel".getBytes(StandardCharsets.UTF_8));
        JsonNode res = expect(importFile(file), 400, 4005);
        assertThat(res.path("message").asText()).isEqualTo("Định dạng file tải lên không hợp lệ, yêu cầu file .xlsx");
        assertThat(activeAdvisorCount()).isEqualTo(17);
    }

    @Test
    @IntegrationTestCase(id = "ITC157", function = FN_IMPORT,
            description = "Verify that importing an Excel file that only has a header row is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /semesters/{semester id}/advisors/import-excel with file gvhd_rong.xlsx that only has a header row.",
            expected = "1. The API returns HTTP 400 with code = 4002 and message \"File Excel tải lên không có dữ liệu\".\n"
                    + "2. The semester still has 17 supervisors.",
            precondition = PRE_BASE)
    void ITC157_importHeaderOnly() throws Exception {
        JsonNode res = expect(importFile(xlsxFile("gvhd_rong.xlsx", List.of(header()))), 400, 4002);
        assertThat(res.path("message").asText()).isEqualTo("File Excel tải lên không có dữ liệu");
        assertThat(activeAdvisorCount()).isEqualTo(17);
    }

    @Test
    @IntegrationTestCase(id = "ITC159", function = FN_IMPORT,
            description = "Verify that importing a lecturer who does not exist in the system yet is rejected for that row (MockMvc only)",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /semesters/{semester id}/advisors/import-excel with file gvhd_moi.xlsx containing 1 row: ITCGV9061, \"Đinh Văn Quang\", itc.gv9061@tlu.edu.vn, 0999000061, \"Trường Đại học Thủy lợi\", \"Kỹ thuật phần mềm\", \"ThS.\", quota 5.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Nhập danh sách giáo viên hướng dẫn từ Excel hoàn tất\"; 0 succeeded, 0 skipped, 1 failed.\n"
                    + "2. Row 2 has the reason \"Giáo viên chưa có trong hệ thống, vui lòng thêm giáo viên ở trang Giảng viên trước\".\n"
                    + "3. No account or lecturer ITCGV9061 is created; the semester still has 17 supervisors.",
            precondition = PRE_BASE + "; code ITCGV9061 and email itc.gv9061@tlu.edu.vn do not exist in the system yet")
    void ITC159_importNewAdvisor_rowRejected() throws Exception {
        MockMultipartFile file = xlsxFile("gvhd_moi.xlsx", List.of(header(),
                List.of("ITCGV9061", "Đinh Văn", "Quang", "itc.gv9061@tlu.edu.vn", "0999000061", "Trường Đại học Thủy lợi",
                        "Kỹ thuật phần mềm", "ThS.", "5")));
        JsonNode res = expect(importFile(file), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Nhập danh sách giáo viên hướng dẫn từ Excel hoàn tất");
        JsonNode d = res.path("data");
        assertThat(d.path("successCount").asInt()).as("data = %s", d).isZero();
        assertThat(d.path("skippedCount").asInt()).isZero();
        assertThat(d.path("failedCount").asInt()).isEqualTo(1);
        assertThat(d.path("errors").get(0).path("rowNumber").asInt()).isEqualTo(2);
        assertThat(d.path("errors").get(0).path("reason").asText())
                .isEqualTo("Giáo viên chưa có trong hệ thống, vui lòng thêm giáo viên ở trang Giảng viên trước");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM teacher WHERE teacher_code = 'ITCGV9061'", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM account WHERE email = 'itc.gv9061@tlu.edu.vn'", Integer.class)).isZero();
        assertThat(activeAdvisorCount()).isEqualTo(17);
    }

    // ================================================================ Export

    @Test
    @IntegrationTestCase(id = "ITC158", function = FN_EXPORT,
            description = "Verify that the semester supervisor list can be exported to an Excel file",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /api/advisors/export with the ongoing semester id.",
            expected = "1. The API returns HTTP 200 with a downloadable Excel (.xlsx) file.\n"
                    + "2. The content is a valid .xlsx file.",
            precondition = PRE_BASE)
    void ITC158_export() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/advisors/export").param("semesterId", semesterId).cookie(tbm)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentType()).contains("spreadsheetml");
        assertThat(result.getResponse().getHeader("Content-Disposition")).contains(".xlsx");
        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertThat(new String(bytes, 0, 2, StandardCharsets.ISO_8859_1)).isEqualTo("PK");
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-066", scenario = "A student calls the update supervisor quota API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account; the quota of supervisor \"Phạm Thu Trang\" is 2",
            when = "PUT /semesters/{semester id}/advisors/{lecturer id}/quota (quota 3) with the Student session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; the quota is still 2")
    void TC_SEC_066_student_updateQuota() throws Exception {
        Cookie student = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        JsonNode res = expect(putQuota(student, TRANG_ID, 3), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(maxStudents(TRANG_ID)).isEqualTo(2);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-067", scenario = "An unauthenticated user calls the remove supervisor API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent; \"Phạm Thu Trang\" is a supervisor of the semester",
            when = "DELETE /semesters/{semester id}/advisors/{lecturer id}",
            then = "HTTP 401, code = 2000; \"Phạm Thu Trang\" is still a supervisor of the semester")
    void TC_SEC_067_anonymous_removeAdvisor() throws Exception {
        expect(mockMvc.perform(delete("/semesters/" + semesterId + "/advisors/" + TRANG_ID)).andReturn(), 401, 2000);
        assertThat(advisorStatus(TRANG_ID)).isEqualTo("ACTIVE");
    }

    // ================================================================ helpers

    private Long firstAccountId(String sql) {
        List<Long> ids = jdbcTemplate.queryForList(sql, Long.class);
        assertThat(ids).as("Không tìm thấy tài khoản phù hợp cho test").isNotEmpty();
        return ids.get(0);
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private MvcResult listAdvisors(String keyword) throws Exception {
        var req = get("/semesters/" + semesterId + "/advisors").cookie(tbm);
        if (keyword != null) req = req.param("keyword", keyword);
        return mockMvc.perform(req).andReturn();
    }

    private MvcResult putQuota(Cookie cookie, long teacherId, int max) throws Exception {
        return mockMvc.perform(put("/semesters/" + semesterId + "/advisors/" + teacherId + "/quota").cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON).content("{\"maxStudents\":" + max + "}")).andReturn();
    }

    private MvcResult importFile(MockMultipartFile file) throws Exception {
        return mockMvc.perform(multipart("/semesters/" + semesterId + "/advisors/import-excel").file(file).cookie(tbm)).andReturn();
    }

    private Integer maxStudents(long teacherId) {
        entityManager.flush();
        List<Integer> v = jdbcTemplate.queryForList("SELECT sa.max_students FROM semester_advisor sa JOIN semester s ON s.id = sa.semester_id "
                + "WHERE s.status = 'ONGOING' AND sa.teacher_id = ?", Integer.class, teacherId);
        return v.isEmpty() ? null : v.get(0);
    }

    private String advisorStatus(long teacherId) {
        entityManager.flush();
        List<String> v = jdbcTemplate.queryForList("SELECT sa.status FROM semester_advisor sa JOIN semester s ON s.id = sa.semester_id "
                + "WHERE s.status = 'ONGOING' AND sa.teacher_id = ?", String.class, teacherId);
        return v.isEmpty() ? null : v.get(0);
    }

    private int activeAdvisorCount() {
        // Đẩy thay đổi JPA chưa ghi xuống DB trước khi đọc bằng JDBC (cùng transaction, vẫn rollback)
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM semester_advisor sa JOIN semester s ON s.id = sa.semester_id "
                + "WHERE s.status = 'ONGOING' AND sa.status = 'ACTIVE'", Integer.class);
        return n == null ? 0 : n;
    }

    private static Map<String, Object> quota(int titleId, String code, int internal, int external) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("academicTitleId", titleId);
        m.put("titleCode", code);
        m.put("internalQuota", internal);
        m.put("externalQuota", external);
        return m;
    }

    private static int masterInternal(JsonNode list) {
        for (JsonNode q : list) if ("MASTER".equals(q.path("titleCode").asText())) return q.path("internalQuota").asInt();
        return -1;
    }

    private static List<String> header() {
        return List.of("Mã giảng viên", "Họ và tên đệm", "Tên", "Email", "Số điện thoại", "Đơn vị công tác", "Ngành", "Học hàm / Học vị", "Hạn mức");
    }

    private static MockMultipartFile xlsxFile(String name, List<List<String>> rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Sheet1");
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < rows.get(r).size(); c++) row.createCell(c).setCellValue(rows.get(r).get(c));
            }
            wb.write(out);
            return new MockMultipartFile("file", name, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
        }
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

    private static Map<String, JsonNode> byName(JsonNode list) {
        Map<String, JsonNode> m = new LinkedHashMap<>();
        for (JsonNode a : list) m.put(a.path("name").asText(), a);
        return m;
    }

    private static List<String> names(JsonNode list) {
        List<String> out = new ArrayList<>();
        for (JsonNode a : list) out.add(a.path("name").asText());
        return out;
    }
}
