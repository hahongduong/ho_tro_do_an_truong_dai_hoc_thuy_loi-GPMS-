package com.example.tlu_gpms_system.features.faculty.controller;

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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Khoa của Quản trị viên (/admin/faculties): khoa và ngành.
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/faculty/QuanLyKhoaNganh.lecturer.spec.ts.
 * Các case mà bộ Playwright kiểm tra ở giao diện (lọc trên danh sách đã tải, chặn nhập trống, hiển thị mô tả)
 * ở đây kiểm tra API tương ứng.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback, dữ liệu test có mã ITCK9xx / ITCN9xx.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Faculty And Major Management (Admin)",
        sheet = "QuanLyKhoaNganh",
        requirement = "Verify that an Admin views, searches, creates and updates faculties, and views, creates and updates the majors of a faculty",
        description = "\"Khoa\" screen (/admin/faculties)",
        precondition = "Active Admin, Head of Major and Student accounts exist; an internal lecturer of the major \"Kỹ thuật phần mềm\" exists")
class QuanLyKhoaNganhIntegrationTest {

    private static final String FN_LIST = "View Faculty List";
    private static final String FN_CREATE = "Create Faculty";
    private static final String FN_UPDATE = "Update Faculty";
    private static final String FN_DETAIL = "View Faculty Detail";
    private static final String FN_MAJOR_CREATE = "Create Major";
    private static final String FN_MAJOR_UPDATE = "Update Major";

    private static final String PRE_ADMIN = "The Admin (ADMIN) is logged in";
    private static final String PRE_K1 = PRE_ADMIN + "; faculty \"Khoa Kiểm thử Tích hợp ITC 901\" (code ITCK901, description \"Mô tả khoa ITC 901\", active) exists in the system with 1 major \"Ngành Kiểm thử 901\" (code ITCN901, description \"Mô tả ngành ITC 901\", active, no Head of Major yet)";

    private static final String K1_CODE = "ITCK901";
    private static final String K1_NAME = "Khoa Kiểm thử Tích hợp ITC 901";
    private static final String K1_DESC = "Mô tả khoa ITC 901";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactionManager;

    private Cookie admin;

    @BeforeEach
    void setUp() {
        admin = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'ADMIN' AND a.status = 1 ORDER BY a.id LIMIT 1"));
    }

    // ================================================================ Xem danh sách khoa

    @Test
    @IntegrationTestCase(id = "ITC120", function = FN_LIST,
            description = "Verify that the faculty list is loaded with the newest faculty first",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /faculty (default page 0, 10 faculties, newest first).",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The first faculty is ITCK901 \"Khoa Kiểm thử Tích hợp ITC 901\" with 1 major and status \"Hoạt động\".",
            precondition = PRE_K1 + "; ITCK901 is the most recently added faculty")
    void ITC120_listFaculties_newestFirst() throws Exception {
        seedK1();
        JsonNode content = expect(mockMvc.perform(get("/faculty").cookie(admin)).andReturn(), 200, 1000)
                .path("data").path("content");
        assertThat(content.size()).isBetween(1, 10);
        JsonNode first = content.get(0);
        assertThat(first.path("code").asText()).isEqualTo(K1_CODE);
        assertThat(first.path("name").asText()).isEqualTo(K1_NAME);
        assertThat(first.path("totalMajors").asLong()).isEqualTo(1);
        assertThat(first.path("status").asText()).isEqualTo("Hoạt động");
    }

    @Test
    @IntegrationTestCase(id = "ITC121", function = FN_LIST,
            description = "Verify searching a faculty by code combined with the \"Không hoạt động\" status filter",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /faculty with keyword = \"ITCK90\" and status = INACTIVE.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Only faculty ITCK902 \"Khoa Kiểm thử Tích hợp ITC 902\" with status \"Không hoạt động\" is returned; ITCK901 is not.",
            precondition = PRE_K1 + "; faculty \"Khoa Kiểm thử Tích hợp ITC 902\" (code ITCK902, inactive, no major) exists in the system")
    void ITC121_searchAndFilterInactive() throws Exception {
        seedK1();
        seedFaculty("ITCK902", "Khoa Kiểm thử Tích hợp ITC 902", "Mô tả khoa ITC 902");
        expect(putFaculty(facultyId("ITCK902"), facultyBody("ITCK902", "Khoa Kiểm thử Tích hợp ITC 902", "Mô tả khoa ITC 902", "INACTIVE")), 200, 1000);

        JsonNode content = expect(mockMvc.perform(get("/faculty").param("keyword", "ITCK90").param("status", "INACTIVE")
                .cookie(admin)).andReturn(), 200, 1000).path("data").path("content");
        assertThat(field(content, "code")).containsExactly("ITCK902");
        assertThat(content.get(0).path("name").asText()).isEqualTo("Khoa Kiểm thử Tích hợp ITC 902");
        assertThat(content.get(0).path("status").asText()).isEqualTo("Không hoạt động");
    }

    @Test
    @IntegrationTestCase(id = "ITC122", function = FN_LIST,
            description = "Verify searching faculties with a keyword that matches no faculty",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /faculty with keyword = \"KHONGTONTAI9999\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The total number of faculties is 0 and the list is empty.",
            precondition = PRE_ADMIN + "; no faculty matches the keyword \"KHONGTONTAI9999\"")
    void ITC122_searchNoMatch() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/faculty").param("keyword", "KHONGTONTAI9999").cookie(admin)).andReturn(), 200, 1000).path("data");
        assertThat(totalOf(data)).isZero();
        assertThat(data.path("content")).isEmpty();
    }

    // ================================================================ Thêm khoa

    @Test
    @IntegrationTestCase(id = "ITC123", function = FN_CREATE,
            description = "Verify that an Admin can create a new valid faculty",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /faculty with code \"ITCK911\", name \"Khoa Kiểm thử Tích hợp ITC 911\", description \"Mô tả khoa ITC 911\", status ACTIVE.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Thêm mới khoa thành công\".\n"
                    + "2. Data: faculty ITCK911 is stored with the entered name and description, active, with no major.",
            precondition = PRE_ADMIN + "; code ITCK911 and name \"Khoa Kiểm thử Tích hợp ITC 911\" do not exist in the system")
    void ITC123_createFaculty_success() throws Exception {
        JsonNode res = expect(postFaculty(facultyBody("ITCK911", "Khoa Kiểm thử Tích hợp ITC 911", "Mô tả khoa ITC 911", "ACTIVE")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Thêm mới khoa thành công");
        Map<String, Object> row = facultyRow("ITCK911");
        assertThat(row.get("name")).isEqualTo("Khoa Kiểm thử Tích hợp ITC 911");
        assertThat(row.get("description")).isEqualTo("Mô tả khoa ITC 911");
        assertThat(row.get("status")).isEqualTo("ACTIVE");
        assertThat(majorCountOf("ITCK911")).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC124", function = FN_CREATE,
            description = "Verify that creating a faculty with an empty code and name is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /faculty with an empty faculty code and name.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Mã khoa không được để trống\" or \"Tên khoa không được để trống\".\n"
                    + "2. Data: no new faculty is created.",
            precondition = PRE_ADMIN)
    void ITC124_createFaculty_blankFields() throws Exception {
        long before = count("SELECT COUNT(*) FROM faculty");
        JsonNode res = expect(postFaculty(facultyBody("", "", null, "ACTIVE")), 400, 4000);
        assertThat(res.path("message").asText()).isIn("Mã khoa không được để trống", "Tên khoa không được để trống");
        assertThat(count("SELECT COUNT(*) FROM faculty")).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC125", function = FN_CREATE,
            description = "Verify that creating a faculty with an existing faculty name is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /faculty with code \"ITCK912\" and name \"Khoa Kiểm thử Tích hợp ITC 901\".",
            expected = "1. The API returns HTTP 409 with code = 3010 and message \"Tên khoa đã tồn tại trong hệ thống\".\n"
                    + "2. Data: there is no faculty ITCK912.",
            precondition = PRE_K1)
    void ITC125_createFaculty_duplicateName() throws Exception {
        seedK1();
        JsonNode res = expect(postFaculty(facultyBody("ITCK912", K1_NAME, null, "ACTIVE")), 409, 3010);
        assertThat(res.path("message").asText()).isEqualTo("Tên khoa đã tồn tại trong hệ thống");
        assertThat(count("SELECT COUNT(*) FROM faculty WHERE code = ?", "ITCK912")).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC126", function = FN_CREATE,
            description = "Verify that creating a faculty with an existing faculty code is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /faculty with code \"ITCK901\" and name \"Khoa Kiểm thử Tích hợp ITC 913\".",
            expected = "1. The API returns HTTP 409 with code = 3009 and message \"Mã khoa đã tồn tại trong hệ thống\".\n"
                    + "2. Data: there is no faculty named \"Khoa Kiểm thử Tích hợp ITC 913\".",
            precondition = PRE_K1)
    void ITC126_createFaculty_duplicateCode() throws Exception {
        seedK1();
        JsonNode res = expect(postFaculty(facultyBody(K1_CODE, "Khoa Kiểm thử Tích hợp ITC 913", null, "ACTIVE")), 409, 3009);
        assertThat(res.path("message").asText()).isEqualTo("Mã khoa đã tồn tại trong hệ thống");
        assertThat(count("SELECT COUNT(*) FROM faculty WHERE name = ?", "Khoa Kiểm thử Tích hợp ITC 913")).isZero();
    }

    // ================================================================ Cập nhật khoa

    @Test
    @IntegrationTestCase(id = "ITC127", function = FN_UPDATE,
            description = "Verify that an Admin can rename a faculty",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /faculty/{public id of faculty ITCK901} with code ITCK901, name \"Khoa Kiểm thử Tích hợp ITC 901 Sửa\", status ACTIVE.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật thông tin khoa thành công\".\n"
                    + "2. Data: faculty ITCK901 is named \"Khoa Kiểm thử Tích hợp ITC 901 Sửa\" and is still active.",
            precondition = PRE_K1)
    void ITC127_updateFaculty_rename() throws Exception {
        seedK1();
        JsonNode res = expect(putFaculty(facultyId(K1_CODE), facultyBody(K1_CODE, K1_NAME + " Sửa", K1_DESC, "ACTIVE")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật thông tin khoa thành công");
        Map<String, Object> row = facultyRow(K1_CODE);
        assertThat(row.get("name")).isEqualTo(K1_NAME + " Sửa");
        assertThat(row.get("status")).isEqualTo("ACTIVE");
    }

    @Test
    @IntegrationTestCase(id = "ITC128", function = FN_UPDATE,
            description = "Verify that renaming a faculty does not change its description",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /faculty/{public id of faculty ITCK901} to get the stored description.\n"
                    + "3. Call PUT /faculty/{public id of faculty ITCK901} with the new name \"Khoa Kiểm thử Tích hợp ITC 901 Sửa\", keeping the description just retrieved.",
            expected = "1. GET returns the description \"Mô tả khoa ITC 901\".\n"
                    + "2. PUT returns HTTP 200 with code = 1000.\n"
                    + "3. Data: the description of faculty ITCK901 is still \"Mô tả khoa ITC 901\".",
            precondition = PRE_K1)
    void ITC128_updateFaculty_keepsDescription() throws Exception {
        seedK1();
        String id = facultyId(K1_CODE);
        String desc = expect(mockMvc.perform(get("/faculty/" + id).cookie(admin)).andReturn(), 200, 1000)
                .path("data").path("description").asText();
        assertThat(desc).isEqualTo(K1_DESC);
        expect(putFaculty(id, facultyBody(K1_CODE, K1_NAME + " Sửa", desc, "ACTIVE")), 200, 1000);
        assertThat(facultyRow(K1_CODE).get("description")).isEqualTo(K1_DESC);
    }

    @Test
    @IntegrationTestCase(id = "ITC129", function = FN_UPDATE,
            description = "Verify that a faculty with an active major cannot be deactivated",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /faculty/{public id of faculty ITCK901} with status INACTIVE.",
            expected = "1. The API returns HTTP 400 with code = 3012 and message \"Không thể vô hiệu hóa khoa nếu vẫn còn ngành hoặc sinh viên/giảng viên đang hoạt động trong khoa đó\".\n"
                    + "2. Data: faculty ITCK901 is still active.",
            precondition = PRE_K1)
    void ITC129_deactivateFaculty_withActiveMajor() throws Exception {
        seedK1();
        JsonNode res = expect(putFaculty(facultyId(K1_CODE), facultyBody(K1_CODE, K1_NAME, K1_DESC, "INACTIVE")), 400, 3012);
        assertThat(res.path("message").asText())
                .isEqualTo("Không thể vô hiệu hóa khoa nếu vẫn còn ngành hoặc sinh viên/giảng viên đang hoạt động trong khoa đó");
        assertThat(facultyRow(K1_CODE).get("status")).isEqualTo("ACTIVE");
    }

    // ================================================================ Chi tiết khoa

    @Test
    @IntegrationTestCase(id = "ITC130", function = FN_DETAIL,
            description = "Verify that the majors of a faculty can be viewed",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /faculty/{public id of faculty ITCK901}/majors.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Exactly 1 major ITCN901 \"Ngành Kiểm thử 901\" is returned, with description \"Mô tả ngành ITC 901\", status \"Hoạt động\" and no Head of Major.",
            precondition = PRE_K1)
    void ITC130_listMajorsOfFaculty() throws Exception {
        seedK1();
        JsonNode content = expect(mockMvc.perform(get("/faculty/" + facultyId(K1_CODE) + "/majors").cookie(admin)).andReturn(), 200, 1000)
                .path("data").path("content");
        assertThat(field(content, "code")).containsExactly("ITCN901");
        JsonNode m = content.get(0);
        assertThat(m.path("name").asText()).isEqualTo("Ngành Kiểm thử 901");
        assertThat(m.path("description").asText()).isEqualTo("Mô tả ngành ITC 901");
        assertThat(m.path("status").asText()).isEqualTo("Hoạt động");
        assertThat(m.path("headFullName").isNull() || m.path("headFullName").isMissingNode()).isTrue();
    }

    @Test
    @IntegrationTestCase(id = "ITC131", function = FN_DETAIL,
            description = "Verify that the faculty detail returns the stored faculty description",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /faculty/{public id of faculty ITCK901}.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Data: code ITCK901, name \"Khoa Kiểm thử Tích hợp ITC 901\", description \"Mô tả khoa ITC 901\", status \"Hoạt động\", with 1 major ITCN901.",
            precondition = PRE_K1)
    void ITC131_facultyDetail_description() throws Exception {
        seedK1();
        JsonNode data = expect(mockMvc.perform(get("/faculty/" + facultyId(K1_CODE)).cookie(admin)).andReturn(), 200, 1000).path("data");
        assertThat(data.path("code").asText()).isEqualTo(K1_CODE);
        assertThat(data.path("name").asText()).isEqualTo(K1_NAME);
        assertThat(data.path("description").asText()).isEqualTo(K1_DESC);
        assertThat(data.path("status").asText()).isEqualTo("Hoạt động");
        assertThat(field(data.path("majors"), "code")).containsExactly("ITCN901");
    }

    // ================================================================ Thêm ngành

    @Test
    @IntegrationTestCase(id = "ITC132", function = FN_MAJOR_CREATE,
            description = "Verify that an Admin can add a new major to a faculty without choosing a Head of Major",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /faculty/{public id of faculty ITCK901}/majors with code \"ITCN911\", name \"Ngành Kiểm thử 911\", description \"Mô tả ngành ITC 911\", status ACTIVE, without a Head of Major.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Thêm mới ngành thành công\".\n"
                    + "2. Data: major ITCN911 belongs to faculty ITCK901, is active and has no Head of Major.",
            precondition = PRE_K1 + "; major code ITCN911 does not exist in the system")
    void ITC132_addMajor_success() throws Exception {
        seedK1();
        JsonNode res = expect(postMajor(facultyId(K1_CODE), majorBody("ITCN911", "Ngành Kiểm thử 911", "Mô tả ngành ITC 911", "ACTIVE", null)), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Thêm mới ngành thành công");
        Map<String, Object> row = majorRow("ITCN911");
        assertThat(row.get("faculty_code")).isEqualTo(K1_CODE);
        assertThat(row.get("status")).isEqualTo("ACTIVE");
        assertThat(row.get("head_account_id")).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC133", function = FN_MAJOR_CREATE,
            description = "Verify that creating a major with an empty code and name is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /faculty/{public id of faculty ITCK901}/majors with an empty major code and name.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Tên ngành không được để trống\".\n"
                    + "2. Data: faculty ITCK901 still has only 1 major.",
            precondition = PRE_K1)
    void ITC133_addMajor_blankFields() throws Exception {
        seedK1();
        JsonNode res = expect(postMajor(facultyId(K1_CODE), majorBody("", "", null, "ACTIVE", null)), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Tên ngành không được để trống");
        assertThat(majorCountOf(K1_CODE)).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(id = "ITC134", function = FN_MAJOR_CREATE,
            description = "Verify that creating a major with an existing major code is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /faculty/{public id of faculty ITCK901}/majors with code \"ITCN901\" and name \"Ngành Kiểm thử 912\".",
            expected = "1. The API returns HTTP 409 with code = 3021 and message \"Mã ngành đã tồn tại trong hệ thống\".\n"
                    + "2. Data: there is no major \"Ngành Kiểm thử 912\"; faculty ITCK901 still has only 1 major.",
            precondition = PRE_K1)
    void ITC134_addMajor_duplicateCode() throws Exception {
        seedK1();
        JsonNode res = expect(postMajor(facultyId(K1_CODE), majorBody("ITCN901", "Ngành Kiểm thử 912", null, "ACTIVE", null)), 409, 3021);
        assertThat(res.path("message").asText()).isEqualTo("Mã ngành đã tồn tại trong hệ thống");
        assertThat(count("SELECT COUNT(*) FROM major WHERE name = ?", "Ngành Kiểm thử 912")).isZero();
        assertThat(majorCountOf(K1_CODE)).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(id = "ITC135", function = FN_MAJOR_CREATE,
            description = "Verify that creating a major with the name of another major in the same faculty is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /faculty/{public id of faculty ITCK901}/majors with code \"ITCN912\" and name \"Ngành Kiểm thử 901\".",
            expected = "1. The API returns HTTP 409 with code = 3011 and message \"Tên ngành đã tồn tại trong cùng một khoa\".\n"
                    + "2. Data: there is no major ITCN912.",
            precondition = PRE_K1)
    void ITC135_addMajor_duplicateNameInFaculty() throws Exception {
        seedK1();
        JsonNode res = expect(postMajor(facultyId(K1_CODE), majorBody("ITCN912", "Ngành Kiểm thử 901", null, "ACTIVE", null)), 409, 3011);
        assertThat(res.path("message").asText()).isEqualTo("Tên ngành đã tồn tại trong cùng một khoa");
        assertThat(count("SELECT COUNT(*) FROM major WHERE code = ?", "ITCN912")).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC136", function = FN_MAJOR_CREATE,
            description = "Verify that creating a major whose Head of Major belongs to another major is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /faculty/{public id of faculty ITCK901}/majors with code \"ITCN913\", name \"Ngành Kiểm thử 913\" and, as Head of Major, an internal lecturer who belongs to the major \"Kỹ thuật phần mềm\".",
            expected = "1. The API returns HTTP 400 with code = 3016 and message \"Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động\".\n"
                    + "2. Data: there is no major ITCN913 (nothing is partially saved).",
            precondition = PRE_K1 + "; an internal lecturer with an active account belongs to the major \"Kỹ thuật phần mềm\"")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void ITC136_addMajor_headFromOtherMajor() throws Exception {
        // Chạy ngoài transaction của test để thấy đúng việc API rollback toàn bộ; dữ liệu test được dọn bằng API ở finally
        try {
            itc136Body();
        } finally {
            cleanupCommitted();
        }
    }

    private void itc136Body() throws Exception {
        seedK1();
        List<Long> teacherIds = jdbcTemplate.queryForList(
                "SELECT t.id FROM teacher t JOIN account a ON a.id = t.account_id JOIN major m ON m.id = t.major_id "
                        + "WHERE m.name = 'Kỹ thuật phần mềm' AND a.status = 1 AND t.organization = 'Trường Đại học Thủy lợi' ORDER BY t.id LIMIT 1",
                Long.class);
        assertThat(teacherIds).as("Cần có giảng viên trong trường thuộc ngành Kỹ thuật phần mềm").isNotEmpty();

        JsonNode res = expect(postMajor(facultyId(K1_CODE), majorBody("ITCN913", "Ngành Kiểm thử 913", null, "ACTIVE", teacherIds.get(0))), 400, 3016);
        assertThat(res.path("message").asText())
                .isEqualTo("Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động");
        assertThat(count("SELECT COUNT(*) FROM major WHERE code = ?", "ITCN913")).isZero();
    }

    // ================================================================ Cập nhật ngành

    @Test
    @IntegrationTestCase(id = "ITC137", function = FN_MAJOR_UPDATE,
            description = "Verify that an Admin can rename a major and set it to inactive",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /major/{public id of major ITCN901} with name \"Ngành Kiểm thử 901 Sửa\" and status INACTIVE.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật ngành thành công\".\n"
                    + "2. Data: major ITCN901 is named \"Ngành Kiểm thử 901 Sửa\" and is inactive.",
            precondition = PRE_K1)
    void ITC137_updateMajor_renameAndDeactivate() throws Exception {
        seedK1();
        JsonNode res = expect(putMajor(majorId(K1_CODE, "ITCN901"),
                majorBody("ITCN901", "Ngành Kiểm thử 901 Sửa", "Mô tả ngành ITC 901", "INACTIVE", null)), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật ngành thành công");
        Map<String, Object> row = majorRow("ITCN901");
        assertThat(row.get("name")).isEqualTo("Ngành Kiểm thử 901 Sửa");
        assertThat(row.get("status")).isEqualTo("INACTIVE");
    }

    @Test
    @IntegrationTestCase(id = "ITC138", function = FN_MAJOR_UPDATE,
            description = "Verify that renaming a major to the name of another major in the same faculty is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /major/{public id of major ITCN902} with name \"Ngành Kiểm thử 901\".",
            expected = "1. The API returns HTTP 409 with code = 3011 and message \"Tên ngành đã tồn tại trong cùng một khoa\".\n"
                    + "2. Data: major ITCN902 is still named \"Ngành Kiểm thử 902\".",
            precondition = PRE_K1 + "; faculty ITCK901 also has the major \"Ngành Kiểm thử 902\" (code ITCN902)")
    void ITC138_updateMajor_duplicateName() throws Exception {
        seedK1();
        expect(postMajor(facultyId(K1_CODE), majorBody("ITCN902", "Ngành Kiểm thử 902", "Mô tả ngành ITC 902", "ACTIVE", null)), 200, 1000);
        JsonNode res = expect(putMajor(majorId(K1_CODE, "ITCN902"),
                majorBody("ITCN902", "Ngành Kiểm thử 901", "Mô tả ngành ITC 902", "ACTIVE", null)), 409, 3011);
        assertThat(res.path("message").asText()).isEqualTo("Tên ngành đã tồn tại trong cùng một khoa");
        assertThat(majorRow("ITCN902").get("name")).isEqualTo("Ngành Kiểm thử 902");
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-061", scenario = "A Head of Major calls the Admin's faculty list API",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in", technique = Technique.EP,
            given = "Logged in with a Head of Major account (without the ADMIN role)",
            when = "GET /faculty",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; the faculty list is not returned")
    void TC_SEC_061_headOfMajor_listFaculties() throws Exception {
        Cookie hom = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 "
                + "AND a.id NOT IN (SELECT user_id FROM user_role WHERE role_name = 'ADMIN') ORDER BY a.id LIMIT 1"));
        JsonNode res = expect(mockMvc.perform(get("/faculty").cookie(hom)).andReturn(), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-062", scenario = "A student calls the create faculty API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "POST /faculty with code ITCK951",
            then = "HTTP 403, code = 2001; faculty ITCK951 is not created")
    void TC_SEC_062_student_createFaculty() throws Exception {
        Cookie student = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        MvcResult result = mockMvc.perform(post("/faculty").cookie(student).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(facultyBody("ITCK951", "Khoa Kiểm thử Tích hợp ITC 951", null, "ACTIVE")))).andReturn();
        expect(result, 403, 2001);
        assertThat(count("SELECT COUNT(*) FROM faculty WHERE code = ?", "ITCK951")).isZero();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-063", scenario = "An unauthenticated user calls the update major API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent; major ITCN901 \"Ngành Kiểm thử 901\" exists in the system",
            when = "PUT /major/{public id of major ITCN901} to rename it",
            then = "HTTP 401, code = 2000; major ITCN901 is still named \"Ngành Kiểm thử 901\"")
    void TC_SEC_063_anonymous_updateMajor() throws Exception {
        seedK1();
        String id = majorId(K1_CODE, "ITCN901");
        MvcResult result = mockMvc.perform(put("/major/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(majorBody("ITCN901", "Ngành bị sửa trái phép", null, "ACTIVE", null)))).andReturn();
        expect(result, 401, 2000);
        assertThat(majorRow("ITCN901").get("name")).isEqualTo("Ngành Kiểm thử 901");
    }

    // ================================================================ helpers

    private Long firstAccountId(String sql) {
        List<Long> ids = jdbcTemplate.queryForList(sql, Long.class);
        assertThat(ids).as("Không tìm thấy tài khoản phù hợp cho test").isNotEmpty();
        return ids.get(0);
    }

    private Cookie cookieOf(Long accountId) {
        // Tạo token cần đọc quyền (lazy) của role, nên luôn chạy trong transaction (kể cả test ngoài transaction)
        String token = new TransactionTemplate(transactionManager).execute(status -> {
            Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
            return authenticationService.createToken(account);
        });
        return new Cookie("access_token", token);
    }

    private Map<String, Object> facultyBody(String code, String name, String description, String status) {
        Map<String, Object> m = new HashMap<>();
        m.put("code", code);
        m.put("name", name);
        m.put("description", description);
        m.put("status", status);
        return m;
    }

    private Map<String, Object> majorBody(String code, String name, String description, String status, Long headTeacherId) {
        Map<String, Object> m = new HashMap<>();
        m.put("code", code);
        m.put("name", name);
        m.put("description", description);
        m.put("status", status);
        m.put("headTeacherId", headTeacherId);
        return m;
    }

    private MvcResult postFaculty(Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/faculty").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private MvcResult putFaculty(String id, Map<String, Object> body) throws Exception {
        return mockMvc.perform(put("/faculty/" + id).cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private MvcResult postMajor(String facultyId, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/faculty/" + facultyId + "/majors").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private MvcResult putMajor(String majorId, Map<String, Object> body) throws Exception {
        return mockMvc.perform(put("/major/" + majorId).cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private void seedFaculty(String code, String name, String description) throws Exception {
        expect(postFaculty(facultyBody(code, name, description, "ACTIVE")), 200, 1000);
    }

    /** Khoa ITCK901 kèm ngành ITCN901 */
    private void seedK1() throws Exception {
        seedFaculty(K1_CODE, K1_NAME, K1_DESC);
        expect(postMajor(facultyId(K1_CODE), majorBody("ITCN901", "Ngành Kiểm thử 901", "Mô tả ngành ITC 901", "ACTIVE", null)), 200, 1000);
    }

    private String facultyId(String code) throws Exception {
        JsonNode content = expect(mockMvc.perform(get("/faculty").param("keyword", code).param("size", "50").cookie(admin)).andReturn(), 200, 1000)
                .path("data").path("content");
        for (JsonNode f : content) if (code.equals(f.path("code").asText())) return f.path("id").asText();
        throw new AssertionError("Không có khoa " + code);
    }

    private String majorId(String facultyCode, String majorCode) throws Exception {
        JsonNode content = expect(mockMvc.perform(get("/faculty/" + facultyId(facultyCode) + "/majors").param("size", "50").cookie(admin)).andReturn(), 200, 1000)
                .path("data").path("content");
        for (JsonNode m : content) if (majorCode.equals(m.path("code").asText())) return m.path("publicId").asText();
        throw new AssertionError("Không có ngành " + majorCode);
    }

    /** Dọn khoa ITCK9xx / ngành ITCN9xx đã commit (chỉ dùng cho test chạy ngoài transaction) */
    private void cleanupCommitted() throws Exception {
        JsonNode content = body(mockMvc.perform(get("/faculty").param("keyword", "ITCK9").param("size", "100").cookie(admin)).andReturn())
                .path("data").path("content");
        for (JsonNode f : content) {
            if (!f.path("code").asText().startsWith("ITCK9")) continue;
            JsonNode majors = body(mockMvc.perform(get("/faculty/" + f.path("id").asText() + "/majors").param("size", "100").cookie(admin)).andReturn())
                    .path("data").path("content");
            for (JsonNode m : majors) {
                expect(mockMvc.perform(delete("/major/" + m.path("publicId").asText()).cookie(admin)).andReturn(), 200, 1000);
            }
            expect(mockMvc.perform(delete("/faculty/" + f.path("id").asText()).cookie(admin)).andReturn(), 200, 1000);
        }
    }

    /** Đẩy thay đổi JPA đang chờ xuống DB (trong transaction của test) trước khi đọc bằng JdbcTemplate */
    private void flush() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) entityManager.flush();
    }

    private Map<String, Object> facultyRow(String code) {
        flush();
        return jdbcTemplate.queryForMap("SELECT code, name, description, status FROM faculty WHERE code = ?", code);
    }

    private Map<String, Object> majorRow(String code) {
        flush();
        return jdbcTemplate.queryForMap("SELECT m.name, m.description, m.status, m.head_account_id, f.code AS faculty_code "
                + "FROM major m LEFT JOIN faculty f ON f.id = m.faculty_id WHERE m.code = ?", code);
    }

    private long majorCountOf(String facultyCode) {
        return count("SELECT COUNT(*) FROM major m JOIN faculty f ON f.id = m.faculty_id WHERE f.code = ?", facultyCode);
    }

    private long count(String sql, Object... args) {
        flush();
        Long n = jdbcTemplate.queryForObject(sql, Long.class, args);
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

    private static long totalOf(JsonNode data) {
        JsonNode total = data.has("totalElements") ? data.path("totalElements") : data.path("page").path("totalElements");
        return total.asLong();
    }

    private static List<String> field(JsonNode list, String name) {
        List<String> out = new ArrayList<>();
        for (JsonNode n : list) out.add(n.path(name).asText());
        return out;
    }
}
