package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Quản lý giảng viên của Trưởng bộ môn.
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/account/QuanLyGiaoVien.lecturer.spec.ts.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback, dữ liệu test có mã ITCGV9xxx.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Lecturer Management",
        sheet = "QuanLyGiaoVien",
        requirement = "Verify that a Head of Major views, searches, creates, updates, deletes and imports lecturers within the scope of their major",
        description = "\"Quản lý giảng viên\" screen (/department/lecturer-management)",
        precondition = "The Head of Major is in charge of the major \"Kỹ thuật phần mềm\"; active Admin and Student accounts exist")
class QuanLyGiaoVienIntegrationTest {

    private static final String FN_LIST = "View Lecturer List";
    private static final String FN_DETAIL = "View Lecturer Detail";
    private static final String FN_CREATE = "Create Lecturer";
    private static final String FN_UPDATE = "Update Lecturer";
    private static final String FN_DELETE = "Delete Lecturer";
    private static final String FN_IMPORT = "Import Lecturers";

    private static final String PRE_T1 = "The Head of Major is in charge of the major \"Kỹ thuật phần mềm\"; the internal lecturer \"Nguyễn Văn Kiểm\" (code ITCGV9001, itc.gv9001@tlu.edu.vn, 0999000001, \"TS.\", major \"Kỹ thuật phần mềm\") exists in the system";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private AuthenticationService authenticationService;

    private Cookie tbm;
    private Cookie admin;
    private String ownMajorId;
    private String ownMajorName;
    private String otherMajorId;

    @BeforeEach
    void setUp() throws Exception {
        tbm = cookieOf(firstAccountId(
                "SELECT a.id FROM account a JOIN major m ON m.head_account_id = a.id "
                        + "JOIN user_role ur ON ur.user_id = a.id "
                        + "WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        admin = cookieOf(firstAccountId(
                "SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                        + "WHERE ur.role_name = 'ADMIN' AND a.status = 1 ORDER BY a.id LIMIT 1"));

        JsonNode managed = body(mockMvc.perform(get("/teacher/managed-major").cookie(tbm)).andReturn()).path("data");
        ownMajorId = managed.path("publicId").asText();
        ownMajorName = managed.path("name").asText();
        JsonNode majors = body(mockMvc.perform(get("/major").cookie(tbm)).andReturn()).path("data");
        JsonNode list = majors.has("content") ? majors.path("content") : majors;
        for (JsonNode m : list) {
            if (!m.path("publicId").asText().equals(ownMajorId)) {
                otherMajorId = m.path("publicId").asText();
                break;
            }
        }
        assertThat(ownMajorId).isNotBlank();
        assertThat(otherMajorId).isNotBlank();
    }

    // ================================================================ Xem danh sách

    @Test
    @IntegrationTestCase(id = "ITC086", function = FN_LIST,
            description = "Verify that a Head of Major can load the lecturers of the major they are in charge of",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /teacher/all with the major filter \"Kỹ thuật phần mềm\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lấy toàn bộ danh sách giảng viên thành công\".\n"
                    + "2. The list contains lecturer \"Nguyễn Văn Kiểm\" (ITCGV9001, itc.gv9001@tlu.edu.vn); every returned lecturer belongs to the major \"Kỹ thuật phần mềm\".",
            precondition = PRE_T1)
    void ITC086_listTeachers_ownMajor() throws Exception {
        seedT1();
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").param("majorId", ownMajorId).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy toàn bộ danh sách giảng viên thành công");
        JsonNode t1 = findByCode(res.path("data"), "ITCGV9001");
        assertThat(t1).isNotNull();
        assertThat(t1.path("name").asText()).isEqualTo("Nguyễn Văn Kiểm");
        assertThat(t1.path("email").asText()).isEqualTo("itc.gv9001@tlu.edu.vn");
        for (JsonNode t : res.path("data")) {
            assertThat(t.path("majorName").asText()).isEqualTo(ownMajorName);
        }
    }

    @Test
    @IntegrationTestCase(id = "ITC087", function = FN_LIST,
            description = "Verify that a lecturer can be searched by lecturer code",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /teacher/all with keyword = \"ITCGV9001\" and the major filter \"Kỹ thuật phần mềm\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Exactly 1 lecturer is returned: \"Nguyễn Văn Kiểm\" (ITCGV9001).",
            precondition = PRE_T1)
    void ITC087_searchByTeacherCode() throws Exception {
        seedT1();
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").param("keyword", "ITCGV9001")
                .param("majorId", ownMajorId).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("data")).hasSize(1);
        assertThat(res.path("data").get(0).path("teacherCode").asText()).isEqualTo("ITCGV9001");
        assertThat(res.path("data").get(0).path("name").asText()).isEqualTo("Nguyễn Văn Kiểm");
    }

    @Test
    @IntegrationTestCase(id = "ITC088", function = FN_LIST,
            description = "Verify searching lecturers with a keyword that matches no lecturer",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /teacher/all with keyword = \"KHONGTONTAI9999\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The lecturer list is empty.",
            precondition = "No lecturer matches the keyword \"KHONGTONTAI9999\"")
    void ITC088_searchNoMatch_emptyList() throws Exception {
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").param("keyword", "KHONGTONTAI9999").cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("data")).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC089", function = FN_LIST,
            description = "Verify filtering external lecturers without restricting the major",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /teacher/all with unitType = EXTERNAL and keyword = \"ITCGV900\", without a major filter.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Only the external lecturer \"Trần Thị Hoa\" (ITCGV9002) is returned; \"Nguyễn Văn Kiểm\" (ITCGV9001) is not.",
            precondition = PRE_T1 + "; the external lecturer \"Trần Thị Hoa\" (ITCGV9002, itc.gv9002@gmail.com, \"Trường Đại học Bách khoa Hà Nội\", no major) exists in the system")
    void ITC089_filterExternal() throws Exception {
        seedT1();
        seed("ITCGV9002", "Trần Thị", "Hoa", "itc.gv9002@gmail.com", "0999000002", "Trường Đại học Bách khoa Hà Nội", null, "ThS.");
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").param("unitType", "EXTERNAL")
                .param("keyword", "ITCGV900").cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("data")).hasSize(1);
        assertThat(res.path("data").get(0).path("teacherCode").asText()).isEqualTo("ITCGV9002");
        assertThat(res.path("data").get(0).path("name").asText()).isEqualTo("Trần Thị Hoa");
    }

    // ================================================================ Chi tiết

    @Test
    @IntegrationTestCase(id = "ITC090", function = FN_DETAIL,
            description = "Verify that the detail of a lecturer can be viewed",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /teacher/{public id of lecturer ITCGV9001}.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lấy thông tin chi tiết giáo viên thành công\".\n"
                    + "2. Returned data: \"Nguyễn Văn Kiểm\", \"Trường Đại học Thủy lợi\", major \"Kỹ thuật phần mềm\", \"TS.\", \"0999000001\", \"itc.gv9001@tlu.edu.vn\".",
            precondition = PRE_T1)
    void ITC090_teacherDetail() throws Exception {
        seedT1();
        Teacher t1 = teacher("ITCGV9001");
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/" + t1.getPublicId()).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy thông tin chi tiết giáo viên thành công");
        JsonNode d = res.path("data");
        assertThat(d.path("name").asText()).isEqualTo("Nguyễn Văn Kiểm");
        assertThat(d.path("organization").asText()).isEqualTo("Trường Đại học Thủy lợi");
        assertThat(d.path("majorName").asText()).isEqualTo(ownMajorName);
        assertThat(d.path("academicTitle").asText()).isEqualTo("TS.");
        assertThat(d.path("phone").asText()).isEqualTo("0999000001");
        assertThat(d.path("email").asText()).isEqualTo("itc.gv9001@tlu.edu.vn");
    }

    // ================================================================ Thêm

    @Test
    @IntegrationTestCase(id = "ITC091", function = FN_CREATE,
            description = "Verify that an internal lecturer can be created manually with valid information",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /teacher with code ITCGV9011, last name \"Đỗ Thanh\", first name \"Bình\", email itc.gv9011@tlu.edu.vn, phone 0999000011, organization \"Trường Đại học Thủy lợi\", major \"Kỹ thuật phần mềm\", academic title \"ThS.\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Thêm giáo viên thành công\".\n"
                    + "2. Lecturer ITCGV9011 belongs to the major \"Kỹ thuật phần mềm\" with academic title \"ThS.\", the account is active and has the LECTURER role.",
            precondition = "The Head of Major is in charge of the major \"Kỹ thuật phần mềm\"; code ITCGV9011, email itc.gv9011@tlu.edu.vn and phone 0999000011 do not exist in the system")
    void ITC091_createInternalTeacher_success() throws Exception {
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9011", "Đỗ Thanh", "Bình", "itc.gv9011@tlu.edu.vn",
                "0999000011", "Trường Đại học Thủy lợi", ownMajorId, "ThS.")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Thêm giáo viên thành công");
        Teacher t = teacher("ITCGV9011");
        assertThat(t.getMajor().getName()).isEqualTo(ownMajorName);
        assertThat(t.getAcademicTitle().getAbbreviation()).isEqualTo("ThS.");
        assertThat(t.getAccount().getStatus()).isTrue();
        assertThat(t.getAccount().getRoles()).extracting(r -> r.getName()).contains("LECTURER");
    }

    @Test
    @IntegrationTestCase(id = "ITC092", function = FN_CREATE,
            description = "Verify that an external lecturer (@gmail.com email) without a major can be created manually",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /teacher with code ITCGV9012, last name \"Vũ Thị\", first name \"Lan\", email itc.gv9012@gmail.com, phone 0999000012, organization \"Trường Đại học Bách khoa Hà Nội\", no major, academic title \"TS.\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Thêm giáo viên thành công\".\n"
                    + "2. Lecturer ITCGV9012 belongs to no major and works at \"Trường Đại học Bách khoa Hà Nội\".",
            precondition = "Code ITCGV9012, email itc.gv9012@gmail.com and phone 0999000012 do not exist in the system")
    void ITC092_createExternalTeacher_noMajor() throws Exception {
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9012", "Vũ Thị", "Lan", "itc.gv9012@gmail.com",
                "0999000012", "Trường Đại học Bách khoa Hà Nội", null, "TS.")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Thêm giáo viên thành công");
        Teacher t = teacher("ITCGV9012");
        assertThat(t.getMajor()).isNull();
        assertThat(t.getOrganization()).isEqualTo("Trường Đại học Bách khoa Hà Nội");
    }

    @Test
    @IntegrationTestCase(id = "ITC093", function = FN_CREATE,
            description = "Verify that creating a lecturer with empty required fields is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /teacher with all fields empty.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Mã giảng viên không được để trống\".\n"
                    + "2. No account is created.",
            precondition = "The Head of Major is logged in")
    void ITC093_createTeacher_emptyFields() throws Exception {
        long before = accountRepository.count();
        JsonNode res = expectOk(postTeacher(tbm, payload("", "", "", "", "", "", null, "")), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Mã giảng viên không được để trống");
        assertThat(accountRepository.count()).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC094", function = FN_CREATE,
            description = "Verify that creating a lecturer with an existing lecturer code is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /teacher with code ITCGV9001, last name \"Hoàng Văn\", first name \"Nam\", email itc.gv9013@tlu.edu.vn, phone 0999000013, academic title \"ThS.\".",
            expected = "1. The API returns HTTP 409 with code = 3015 and message \"Mã giảng viên đã tồn tại trong hệ thống\".\n"
                    + "2. No account with email itc.gv9013@tlu.edu.vn is created; code ITCGV9001 still has only 1 lecturer.",
            precondition = PRE_T1)
    void ITC094_createTeacher_duplicateCode() throws Exception {
        seedT1();
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9001", "Hoàng Văn", "Nam", "itc.gv9013@tlu.edu.vn",
                "0999000013", "Trường Đại học Thủy lợi", ownMajorId, "ThS.")), 409, 3015);
        assertThat(res.path("message").asText()).isEqualTo("Mã giảng viên đã tồn tại trong hệ thống");
        assertThat(accountRepository.findByEmail("itc.gv9013@tlu.edu.vn")).isEmpty();
        assertThat(teacherRepository.findByTeacherCode("ITCGV9001")).isPresent();
    }

    @Test
    @IntegrationTestCase(id = "ITC095", function = FN_CREATE,
            description = "Verify that creating a lecturer with the same email and full name as an active lecturer only warns and changes no data",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /teacher with code ITCGV9014, last name \"Nguyễn Văn\", first name \"Kiểm\", email itc.gv9001@tlu.edu.vn, phone 0999000001, academic title \"TS.\".",
            expected = "1. The API returns HTTP 200 with code = 1100 and message \"Giáo viên đã có trong hệ thống, thông tin không thay đổi\".\n"
                    + "2. There is no lecturer with code ITCGV9014; email itc.gv9001@tlu.edu.vn still belongs to lecturer ITCGV9001.",
            precondition = PRE_T1)
    void ITC095_createTeacher_alreadyActive_warning() throws Exception {
        seedT1();
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9014", "Nguyễn Văn", "Kiểm", "itc.gv9001@tlu.edu.vn",
                "0999000001", "Trường Đại học Thủy lợi", ownMajorId, "TS.")), 200, 1100);
        assertThat(res.path("message").asText()).isEqualTo("Giáo viên đã có trong hệ thống, thông tin không thay đổi");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9014")).isEmpty();
        assertThat(teacher("ITCGV9001").getAccount().getEmail()).isEqualTo("itc.gv9001@tlu.edu.vn");
    }

    @Test
    @IntegrationTestCase(id = "ITC096", function = FN_CREATE,
            description = "Verify that creating a lecturer with another account's phone number is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /teacher with code ITCGV9015, last name \"Bùi Đức\", first name \"Long\", email itc.gv9015@tlu.edu.vn, phone 0999000001, academic title \"ThS.\".",
            expected = "1. The API returns HTTP 409 with code = 3014 and message \"Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống\".\n"
                    + "2. There is no lecturer with code ITCGV9015.",
            precondition = PRE_T1)
    void ITC096_createTeacher_duplicatePhone() throws Exception {
        seedT1();
        JsonNode res = expectOk(postTeacher(tbm, payload("ITCGV9015", "Bùi Đức", "Long", "itc.gv9015@tlu.edu.vn",
                "0999000001", "Trường Đại học Thủy lợi", ownMajorId, "ThS.")), 409, 3014);
        assertThat(res.path("message").asText()).isEqualTo("Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9015")).isEmpty();
    }

    // ================================================================ Cập nhật

    @Test
    @IntegrationTestCase(id = "ITC097", function = FN_UPDATE,
            description = "Verify updating the phone number and academic title of a lecturer in the major in charge",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /teacher/{public id of lecturer ITCGV9001} with phone 0999000091 and academic title \"PGS.TS.\", keeping the other information.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật thông tin giảng viên thành công\".\n"
                    + "2. Lecturer ITCGV9001 has phone 0999000091 and academic title \"PGS.TS.\".",
            precondition = PRE_T1)
    void ITC097_updateTeacher_phoneAndTitle() throws Exception {
        seedT1();
        Teacher t1 = teacher("ITCGV9001");
        Map<String, Object> body = updatePayload("ITCGV9001", "itc.gv9001@tlu.edu.vn", "0999000091");
        body.put("academicTitleId", 3);
        body.put("academicTitle", "PGS.TS.");
        JsonNode res = expectOk(putTeacher(tbm, t1.getId(), body), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật thông tin giảng viên thành công");
        Teacher updated = teacher("ITCGV9001");
        assertThat(updated.getAccount().getPhone()).isEqualTo("0999000091");
        assertThat(updated.getAcademicTitle().getAbbreviation()).isEqualTo("PGS.TS.");
    }

    @Test
    @IntegrationTestCase(id = "ITC098", function = FN_UPDATE,
            description = "Verify that updating a lecturer email to another account's email is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /teacher/{public id of lecturer ITCGV9001} with email itc.gv9003@tlu.edu.vn.",
            expected = "1. The API returns HTTP 409 with code = 3001 and message \"Email đã tồn tại trong hệ thống\".\n"
                    + "2. The email of lecturer ITCGV9001 is still itc.gv9001@tlu.edu.vn.",
            precondition = PRE_T1 + "; lecturer \"Lê Minh Tuấn\" (ITCGV9003, itc.gv9003@tlu.edu.vn) exists in the system")
    void ITC098_updateTeacher_duplicateEmail() throws Exception {
        seedT1();
        seedT3();
        Teacher t1 = teacher("ITCGV9001");
        JsonNode res = expectOk(putTeacher(tbm, t1.getId(), updatePayload("ITCGV9001", "itc.gv9003@tlu.edu.vn", "0999000001")), 409, 3001);
        assertThat(res.path("message").asText()).isEqualTo("Email đã tồn tại trong hệ thống");
        assertThat(teacher("ITCGV9001").getAccount().getEmail()).isEqualTo("itc.gv9001@tlu.edu.vn");
    }

    @Test
    @IntegrationTestCase(id = "ITC099", function = FN_UPDATE,
            description = "Verify that updating a lecturer code to another lecturer's code is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call PUT /teacher/{public id of lecturer ITCGV9001} with lecturer code ITCGV9003.",
            expected = "1. The API returns HTTP 409 with code = 3015 and message \"Mã giảng viên đã tồn tại trong hệ thống\".\n"
                    + "2. The lecturer with email itc.gv9001@tlu.edu.vn still has code ITCGV9001.",
            precondition = PRE_T1 + "; lecturer \"Lê Minh Tuấn\" (ITCGV9003) exists in the system")
    void ITC099_updateTeacher_duplicateCode() throws Exception {
        seedT1();
        seedT3();
        Teacher t1 = teacher("ITCGV9001");
        JsonNode res = expectOk(putTeacher(tbm, t1.getId(), updatePayload("ITCGV9003", "itc.gv9001@tlu.edu.vn", "0999000001")), 409, 3015);
        assertThat(res.path("message").asText()).isEqualTo("Mã giảng viên đã tồn tại trong hệ thống");
        assertThat(teacherRepository.findById(t1.getId()).orElseThrow().getTeacherCode()).isEqualTo("ITCGV9001");
    }

    // ================================================================ Xóa

    @Test
    @IntegrationTestCase(id = "ITC100", function = FN_DELETE,
            description = "Verify deleting a lecturer who has no supervised students and no related thesis data",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call DELETE /teacher/{public id of lecturer ITCGV9001}.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Xóa giảng viên thành công\".\n"
                    + "2. The profile of lecturer ITCGV9001 and the account itc.gv9001@tlu.edu.vn are removed from the system.",
            precondition = PRE_T1 + "; the lecturer has no assignment, registration or thesis")
    void ITC100_deleteTeacher_success() throws Exception {
        seedT1();
        Teacher t1 = teacher("ITCGV9001");
        JsonNode res = expectOk(mockMvc.perform(delete("/teacher/" + t1.getId()).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Xóa giảng viên thành công");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9001")).isEmpty();
        assertThat(accountRepository.findByEmail("itc.gv9001@tlu.edu.vn")).isEmpty();
    }

    // ================================================================ Import

    @Test
    @IntegrationTestCase(id = "ITC101", function = FN_IMPORT,
            description = "Verify importing an Excel file with 1 valid row and 1 row with an invalid phone number",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /teacher/import with file giang_vien_itc.xlsx containing 2 rows: row 2 valid (ITCGV9021, \"Đinh Công Mạnh\", itc.gv9021@tlu.edu.vn, 0999000021, \"Kỹ thuật phần mềm\", \"ThS.\"); row 3 with phone \"12345\" (ITCGV9022).",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Xử lý file import hoàn tất\"; 2 rows in total, 1 succeeded, 1 failed.\n"
                    + "2. Row 2 \"Thêm giáo viên thành công\"; row 3 fails with \"Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0\".\n"
                    + "3. Lecturer ITCGV9021 exists in the major \"Kỹ thuật phần mềm\"; there is no lecturer ITCGV9022.",
            precondition = "The Head of Major is in charge of the major \"Kỹ thuật phần mềm\"; codes ITCGV9021 and ITCGV9022 do not exist in the system")
    void ITC101_importTeachers_mixedRows() throws Exception {
        byte[] xlsx = buildXlsx(List.of(
                List.of("Mã giảng viên", "Họ và tên đệm", "Tên", "Email", "Số điện thoại", "Đơn vị công tác", "Ngành", "Học hàm / Học vị"),
                List.of("ITCGV9021", "Đinh Công", "Mạnh", "itc.gv9021@tlu.edu.vn", "0999000021", "Trường Đại học Thủy lợi", ownMajorName, "ThS."),
                List.of("ITCGV9022", "Ngô Thị", "Mai", "itc.gv9022@tlu.edu.vn", "12345", "Trường Đại học Thủy lợi", ownMajorName, "ThS.")));
        MockMultipartFile file = new MockMultipartFile("file", "giang_vien_itc.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);
        JsonNode res = expectOk(mockMvc.perform(multipart("/teacher/import").file(file).cookie(tbm)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Xử lý file import hoàn tất");
        JsonNode d = res.path("data");
        assertThat(d.path("totalRows").asInt()).isEqualTo(2);
        assertThat(d.path("successCount").asInt()).isEqualTo(1);
        assertThat(d.path("errorCount").asInt()).isEqualTo(1);
        Map<Integer, JsonNode> byRow = new HashMap<>();
        for (JsonNode r : d.path("rowResults")) byRow.put(r.path("rowNumber").asInt(), r);
        assertThat(byRow.get(2).path("message").asText()).isEqualTo("Thêm giáo viên thành công");
        assertThat(byRow.get(3).path("message").asText()).isEqualTo("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0");
        assertThat(teacher("ITCGV9021").getMajor().getName()).isEqualTo(ownMajorName);
        assertThat(teacherRepository.findByTeacherCode("ITCGV9022")).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC102", function = FN_IMPORT,
            description = "Verify that importing a non-.xlsx file is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /teacher/import with file giang_vien.docx.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"File import phải có định dạng .xlsx\".\n"
                    + "2. No lecturer is created.",
            precondition = "The Head of Major is logged in")
    void ITC102_importTeachers_wrongExtension() throws Exception {
        long before = teacherRepository.count();
        MockMultipartFile file = new MockMultipartFile("file", "giang_vien.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "Day khong phai file Excel".getBytes(StandardCharsets.UTF_8));
        JsonNode res = expectOk(mockMvc.perform(multipart("/teacher/import").file(file).cookie(tbm)).andReturn(), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("File import phải có định dạng .xlsx");
        assertThat(teacherRepository.count()).isEqualTo(before);
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-054", scenario = "An unauthenticated user calls the lecturer list API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent",
            when = "GET /teacher/all",
            then = "HTTP 401, code = 2000, the lecturer list is not returned")
    void TC_SEC_054_anonymous_listTeachers() throws Exception {
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all")).andReturn(), 401, 2000);
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-055", scenario = "A student calls the lecturer list API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "GET /teacher/all with the Student session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\", no data is returned")
    void TC_SEC_055_student_listTeachers() throws Exception {
        Cookie student = cookieOf(firstAccountId(
                "SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                        + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        JsonNode res = expectOk(mockMvc.perform(get("/teacher/all").cookie(student)).andReturn(), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-056", scenario = "A Head of Major updates a lecturer of another major",
            roleSession = "Head of Major (HEAD_OF_MAJOR) of \"Kỹ thuật phần mềm\"", technique = Technique.DECISION_TABLE,
            given = "Lecturer \"Phạm Quốc Bảo\" (ITCGV9004, 0999000004) of the major \"Công nghệ thông tin\" exists in the system",
            when = "PUT /teacher/{public id of lecturer ITCGV9004} with phone 0999000094",
            then = "HTTP 403, code = 3019, message \"Giáo viên thuộc ngành khác, bạn không có quyền cập nhật\"; the phone number of ITCGV9004 is still 0999000004")
    void TC_SEC_056_updateTeacherOfOtherMajor() throws Exception {
        seedT4();
        Teacher t4 = teacher("ITCGV9004");
        Map<String, Object> body = updatePayload("ITCGV9004", "itc.gv9004@tlu.edu.vn", "0999000094");
        body.put("firstName", "Phạm Quốc");
        body.put("lastName", "Bảo");
        body.put("majorId", ownMajorId);
        JsonNode res = expectOk(putTeacher(tbm, t4.getId(), body), 403, 3019);
        assertThat(res.path("message").asText()).isEqualTo("Giáo viên thuộc ngành khác, bạn không có quyền cập nhật");
        assertThat(teacher("ITCGV9004").getAccount().getPhone()).isEqualTo("0999000004");
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-057", scenario = "A Head of Major deletes a lecturer of another major",
            roleSession = "Head of Major (HEAD_OF_MAJOR) of \"Kỹ thuật phần mềm\"", technique = Technique.DECISION_TABLE,
            given = "Lecturer \"Phạm Quốc Bảo\" (ITCGV9004) of the major \"Công nghệ thông tin\" exists in the system",
            when = "DELETE /teacher/{public id of lecturer ITCGV9004}",
            then = "HTTP 403, code = 3019, message \"Giáo viên thuộc ngành khác, bạn không có quyền cập nhật\"; lecturer ITCGV9004 still exists in the system")
    void TC_SEC_057_deleteTeacherOfOtherMajor() throws Exception {
        seedT4();
        Teacher t4 = teacher("ITCGV9004");
        JsonNode res = expectOk(mockMvc.perform(delete("/teacher/" + t4.getId()).cookie(tbm)).andReturn(), 403, 3019);
        assertThat(res.path("message").asText()).isEqualTo("Giáo viên thuộc ngành khác, bạn không có quyền cập nhật");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9004")).isPresent();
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

    private Map<String, Object> payload(String code, String first, String last, String email, String phone,
                                        String org, String majorId, String title) {
        Map<String, Object> m = new HashMap<>();
        m.put("teacherCode", code);
        m.put("firstName", first);
        m.put("lastName", last);
        m.put("email", email);
        m.put("phone", phone);
        m.put("organization", org);
        m.put("majorId", majorId);
        m.put("academicTitle", title);
        return m;
    }

    // Body giống FE gửi khi sửa giảng viên ITCGV9001 (chỉ đổi các trường truyền vào)
    private Map<String, Object> updatePayload(String code, String email, String phone) {
        Map<String, Object> m = payload(code, "Nguyễn Văn", "Kiểm", email, phone, "Trường Đại học Thủy lợi", ownMajorId, "TS.");
        m.put("academicTitleId", 2);
        return m;
    }

    private MvcResult postTeacher(Cookie cookie, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/teacher").cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private MvcResult putTeacher(Cookie cookie, Long id, Map<String, Object> body) throws Exception {
        return mockMvc.perform(put("/teacher/" + id).cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private void seed(String code, String first, String last, String email, String phone, String org, String majorId, String title) throws Exception {
        expectOk(postTeacher(admin, payload(code, first, last, email, phone, org, majorId, title)), 200, 1000);
    }

    private void seedT1() throws Exception {
        seed("ITCGV9001", "Nguyễn Văn", "Kiểm", "itc.gv9001@tlu.edu.vn", "0999000001", "Trường Đại học Thủy lợi", ownMajorId, "TS.");
    }

    private void seedT3() throws Exception {
        seed("ITCGV9003", "Lê Minh", "Tuấn", "itc.gv9003@tlu.edu.vn", "0999000003", "Trường Đại học Thủy lợi", ownMajorId, "ThS.");
    }

    private void seedT4() throws Exception {
        seed("ITCGV9004", "Phạm Quốc", "Bảo", "itc.gv9004@tlu.edu.vn", "0999000004", "Trường Đại học Thủy lợi", otherMajorId, "TS.");
    }

    private Teacher teacher(String code) {
        return teacherRepository.findByTeacherCode(code).orElseThrow(() -> new AssertionError("Không có giảng viên " + code));
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode expectOk(MvcResult result, int httpStatus, int code) throws Exception {
        JsonNode json = body(result);
        assertThat(result.getResponse().getStatus()).as("HTTP status, body = %s", json).isEqualTo(httpStatus);
        assertThat(json.path("code").asInt()).as("code, body = %s", json).isEqualTo(code);
        return json;
    }

    private static JsonNode findByCode(JsonNode list, String code) {
        for (JsonNode t : list) if (code.equals(t.path("teacherCode").asText())) return t;
        return null;
    }

    private static byte[] buildXlsx(List<List<String>> rows) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Sheet1");
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < rows.get(r).size(); c++) row.createCell(c).setCellValue(rows.get(r).get(c));
            }
            wb.write(out);
            return out.toByteArray();
        }
    }
}
