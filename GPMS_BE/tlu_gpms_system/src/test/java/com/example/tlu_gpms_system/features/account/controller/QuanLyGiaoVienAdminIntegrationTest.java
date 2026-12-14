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
import java.util.ArrayList;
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
 * Integration test (MockMvc) màn hình Tài khoản giảng viên của Quản trị viên (/admin/accounts-lecturer).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/account/QuanLyGiaoVienAdmin.lecturer.spec.ts.
 * Chạy trên DB local thật; mỗi test nằm trong 1 transaction và tự rollback, dữ liệu test có mã ITCGV9xxx.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Lecturer Management (Admin)",
        sheet = "QuanLyGiaoVienAdmin",
        requirement = "Verify that an Admin views, searches, creates, updates, deletes and imports lecturers of every major",
        description = "\"Tài khoản giảng viên\" screen (/admin/accounts-lecturer)",
        precondition = "Active Admin, Head of Major and Student accounts exist; the majors \"Kỹ thuật phần mềm\" and \"Công nghệ thông tin\" exist")
class QuanLyGiaoVienAdminIntegrationTest {

    private static final String FN_LIST = "View Lecturer List";
    private static final String FN_DETAIL = "View Lecturer Detail";
    private static final String FN_CREATE = "Create Lecturer";
    private static final String FN_UPDATE = "Update Lecturer";
    private static final String FN_DELETE = "Delete Lecturer";
    private static final String FN_IMPORT = "Import Lecturers";

    private static final String PRE_ADMIN = "The Admin (ADMIN) is logged in and may act on every major";
    private static final String PRE_T1 = PRE_ADMIN + "; the internal lecturer \"Nguyễn Văn Kiểm\" (ITCGV9001, itc.gv9001@tlu.edu.vn, 0999000001, \"TS.\", major \"Kỹ thuật phần mềm\") exists in the system";
    private static final String PRE_T4 = PRE_ADMIN + "; lecturer \"Phạm Quốc Bảo\" (ITCGV9004, itc.gv9004@tlu.edu.vn, 0999000004, \"TS.\", major \"Công nghệ thông tin\") exists in the system";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private AuthenticationService authenticationService;

    private Cookie admin;
    private String ktpmId;
    private String ktpmName;
    private String cnttId;
    private String cnttName;

    @BeforeEach
    void setUp() throws Exception {
        admin = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'ADMIN' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        JsonNode majors = body(mockMvc.perform(get("/major").cookie(admin)).andReturn()).path("data");
        for (JsonNode m : majors.has("content") ? majors.path("content") : majors) {
            if ("KTPM01".equals(m.path("code").asText())) {
                ktpmId = m.path("publicId").asText();
                ktpmName = m.path("name").asText();
            } else if ("CNTT01".equals(m.path("code").asText())) {
                cnttId = m.path("publicId").asText();
                cnttName = m.path("name").asText();
            }
        }
        assertThat(ktpmId).as("Cần ngành KTPM01").isNotBlank();
        assertThat(cnttId).as("Cần ngành CNTT01").isNotBlank();
    }

    // ================================================================ Xem danh sách

    @Test
    @IntegrationTestCase(id = "ITC103", function = FN_LIST,
            description = "Verify that the paged lecturer list of every major is loaded with the newest lecturer first",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /teacher with page = 0 and size = 10, without a major filter.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lấy danh sách giảng viên thành công\".\n"
                    + "2. The page returns at most 10 lecturers and the first one is \"Nguyễn Văn Kiểm\" (ITCGV9001).",
            precondition = PRE_T1 + " and is the most recently added lecturer")
    void ITC103_listTeachers_firstPage() throws Exception {
        seedT1();
        JsonNode res = expect(mockMvc.perform(get("/teacher").param("page", "0").param("size", "10").cookie(admin)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lấy danh sách giảng viên thành công");
        JsonNode content = res.path("data").path("content");
        assertThat(content.size()).isBetween(1, 10);
        assertThat(content.get(0).path("teacherCode").asText()).isEqualTo("ITCGV9001");
        assertThat(content.get(0).path("name").asText()).isEqualTo("Nguyễn Văn Kiểm");
    }

    @Test
    @IntegrationTestCase(id = "ITC104", function = FN_LIST,
            description = "Verify searching a lecturer by lecturer code and the data shown on the row",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /teacher with keyword = \"ITCGV9001\", page = 0, size = 10.",
            expected = "1. The API returns HTTP 200 with code = 1000 and exactly 1 lecturer.\n"
                    + "2. Data: academic title \"TS.\", \"Nguyễn Văn Kiểm\", code ITCGV9001, itc.gv9001@tlu.edu.vn, 0999000001, major \"Kỹ thuật phần mềm\", internal, active.",
            precondition = PRE_T1)
    void ITC104_searchByCode() throws Exception {
        seedT1();
        JsonNode content = expect(mockMvc.perform(get("/teacher").param("keyword", "ITCGV9001")
                .param("page", "0").param("size", "10").cookie(admin)).andReturn(), 200, 1000).path("data").path("content");
        assertThat(content).hasSize(1);
        JsonNode t = content.get(0);
        assertThat(t.path("academicTitle").asText()).isEqualTo("TS.");
        assertThat(t.path("name").asText()).isEqualTo("Nguyễn Văn Kiểm");
        assertThat(t.path("teacherCode").asText()).isEqualTo("ITCGV9001");
        assertThat(t.path("email").asText()).isEqualTo("itc.gv9001@tlu.edu.vn");
        assertThat(t.path("phone").asText()).isEqualTo("0999000001");
        assertThat(t.path("majorName").asText()).isEqualTo(ktpmName);
        assertThat(t.path("isInternal").asBoolean()).isTrue();
        assertThat(t.path("status").asBoolean()).isTrue();
    }

    @Test
    @IntegrationTestCase(id = "ITC105", function = FN_LIST,
            description = "Verify filtering lecturers by the major \"Công nghệ thông tin\"",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /teacher with majorId = major \"Công nghệ thông tin\" and keyword = \"ITCGV900\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Only lecturer \"Phạm Quốc Bảo\" (ITCGV9004) is returned; ITCGV9001 is not.",
            precondition = PRE_T1 + "; lecturer \"Phạm Quốc Bảo\" (ITCGV9004, major \"Công nghệ thông tin\") exists in the system")
    void ITC105_filterByMajor() throws Exception {
        seedT1();
        seedT4();
        JsonNode content = expect(mockMvc.perform(get("/teacher").param("majorId", cnttId).param("keyword", "ITCGV900")
                .param("page", "0").param("size", "10").cookie(admin)).andReturn(), 200, 1000).path("data").path("content");
        assertThat(codes(content)).containsExactly("ITCGV9004");
        assertThat(content.get(0).path("name").asText()).isEqualTo("Phạm Quốc Bảo");
    }

    @Test
    @IntegrationTestCase(id = "ITC106", function = FN_LIST,
            description = "Verify filtering external lecturers",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /teacher with unitType = EXTERNAL and keyword = \"ITCGV900\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Only the external lecturer \"Trần Thị Hoa\" (ITCGV9002) of \"Trường Đại học Bách khoa Hà Nội\" is returned; ITCGV9001 is not.",
            precondition = PRE_T1 + "; the external lecturer \"Trần Thị Hoa\" (ITCGV9002, itc.gv9002@gmail.com, \"Trường Đại học Bách khoa Hà Nội\") exists in the system")
    void ITC106_filterExternal() throws Exception {
        seedT1();
        seed("ITCGV9002", "Trần Thị", "Hoa", "itc.gv9002@gmail.com", "0999000002", "Trường Đại học Bách khoa Hà Nội", null, "ThS.");
        JsonNode content = expect(mockMvc.perform(get("/teacher").param("unitType", "EXTERNAL").param("keyword", "ITCGV900")
                .param("page", "0").param("size", "10").cookie(admin)).andReturn(), 200, 1000).path("data").path("content");
        assertThat(codes(content)).containsExactly("ITCGV9002");
        assertThat(content.get(0).path("isInternal").asBoolean()).isFalse();
        assertThat(content.get(0).path("organization").asText()).isEqualTo("Trường Đại học Bách khoa Hà Nội");
    }

    @Test
    @IntegrationTestCase(id = "ITC107", function = FN_LIST,
            description = "Verify searching with a keyword that matches no lecturer",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /teacher with keyword = \"KHONGTONTAI9999\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The total number of lecturers is 0 and the list is empty.",
            precondition = "No lecturer matches the keyword \"KHONGTONTAI9999\"")
    void ITC107_searchNoMatch() throws Exception {
        JsonNode data = expect(mockMvc.perform(get("/teacher").param("keyword", "KHONGTONTAI9999").cookie(admin)).andReturn(), 200, 1000).path("data");
        JsonNode total = data.has("totalElements") ? data.path("totalElements") : data.path("page").path("totalElements");
        assertThat(total.asInt()).isZero();
        assertThat(data.path("content")).isEmpty();
    }

    // ================================================================ Chi tiết

    @Test
    @IntegrationTestCase(id = "ITC108", function = FN_DETAIL,
            description = "Verify that an Admin can view the detail of a lecturer of any major",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call GET /teacher/{public id of lecturer ITCGV9004}.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. Data: \"Phạm Quốc Bảo\", \"Trường Đại học Thủy lợi\", major \"Công nghệ thông tin\", \"TS.\", \"0999000004\", \"itc.gv9004@tlu.edu.vn\".",
            precondition = PRE_T4)
    void ITC108_detailOtherMajor() throws Exception {
        seedT4();
        JsonNode d = expect(mockMvc.perform(get("/teacher/" + teacher("ITCGV9004").getPublicId()).cookie(admin)).andReturn(), 200, 1000).path("data");
        assertThat(d.path("name").asText()).isEqualTo("Phạm Quốc Bảo");
        assertThat(d.path("organization").asText()).isEqualTo("Trường Đại học Thủy lợi");
        assertThat(d.path("majorName").asText()).isEqualTo(cnttName);
        assertThat(d.path("academicTitle").asText()).isEqualTo("TS.");
        assertThat(d.path("phone").asText()).isEqualTo("0999000004");
        assertThat(d.path("email").asText()).isEqualTo("itc.gv9004@tlu.edu.vn");
    }

    // ================================================================ Thêm

    @Test
    @IntegrationTestCase(id = "ITC109", function = FN_CREATE,
            description = "Verify that an Admin can create an internal lecturer and choose the major",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /teacher with code ITCGV9011, last name \"Đỗ Thanh\", first name \"Bình\", email itc.gv9011@tlu.edu.vn, phone 0999000011, organization \"Trường Đại học Thủy lợi\", major \"Công nghệ thông tin\", academic title \"ThS.\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Thêm giáo viên thành công\".\n"
                    + "2. Lecturer ITCGV9011 belongs to the major \"Công nghệ thông tin\" with academic title \"ThS.\" and an active account.",
            precondition = PRE_ADMIN + "; code ITCGV9011, email itc.gv9011@tlu.edu.vn and phone 0999000011 do not exist in the system")
    void ITC109_createInternal_anyMajor() throws Exception {
        JsonNode res = expect(postTeacher(payload("ITCGV9011", "Đỗ Thanh", "Bình", "itc.gv9011@tlu.edu.vn", "0999000011",
                "Trường Đại học Thủy lợi", cnttId, "ThS.")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Thêm giáo viên thành công");
        Teacher t = teacher("ITCGV9011");
        assertThat(t.getMajor().getName()).isEqualTo(cnttName);
        assertThat(t.getAcademicTitle().getAbbreviation()).isEqualTo("ThS.");
        assertThat(t.getAccount().getStatus()).isTrue();
    }

    @Test
    @IntegrationTestCase(id = "ITC110", function = FN_CREATE,
            description = "Verify that creating an internal lecturer without a major is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /teacher with code ITCGV9012, last name \"Vũ Thị\", first name \"Lan\", email itc.gv9012@tlu.edu.vn, phone 0999000012, organization \"Trường Đại học Thủy lợi\", academic title \"ThS.\", no major.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Ngành học không được để trống\".\n"
                    + "2. There is no lecturer ITCGV9012.",
            precondition = PRE_ADMIN)
    void ITC110_createInternal_noMajor() throws Exception {
        JsonNode res = expect(postTeacher(payload("ITCGV9012", "Vũ Thị", "Lan", "itc.gv9012@tlu.edu.vn", "0999000012",
                "Trường Đại học Thủy lợi", null, "ThS.")), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Ngành học không được để trống");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9012")).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC111", function = FN_CREATE,
            description = "Verify that an Admin can create an external lecturer without a major",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /teacher with code ITCGV9013, last name \"Hoàng Văn\", first name \"Nam\", email itc.gv9013@gmail.com, phone 0999000013, organization \"Trường Đại học Bách khoa Hà Nội\", no major, academic title \"TS.\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Thêm giáo viên thành công\".\n"
                    + "2. Lecturer ITCGV9013 belongs to no major and works at \"Trường Đại học Bách khoa Hà Nội\".",
            precondition = PRE_ADMIN + "; code ITCGV9013 and email itc.gv9013@gmail.com do not exist in the system")
    void ITC111_createExternal() throws Exception {
        JsonNode res = expect(postTeacher(payload("ITCGV9013", "Hoàng Văn", "Nam", "itc.gv9013@gmail.com", "0999000013",
                "Trường Đại học Bách khoa Hà Nội", null, "TS.")), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Thêm giáo viên thành công");
        Teacher t = teacher("ITCGV9013");
        assertThat(t.getMajor()).isNull();
        assertThat(t.getOrganization()).isEqualTo("Trường Đại học Bách khoa Hà Nội");
    }

    @Test
    @IntegrationTestCase(id = "ITC112", function = FN_CREATE,
            description = "Verify that creating a lecturer with another person's account email is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /teacher with code ITCGV9014, last name \"Hồ Văn\", first name \"Sơn\", email itc.gv9001@tlu.edu.vn, phone 0999000014, major \"Kỹ thuật phần mềm\", academic title \"ThS.\".",
            expected = "1. The API returns HTTP 409 with code = 3014 and message \"Email trùng với tài khoản đã tồn tại trong hệ thống\".\n"
                    + "2. There is no lecturer ITCGV9014; email itc.gv9001@tlu.edu.vn still belongs to \"Nguyễn Văn Kiểm\" (ITCGV9001).",
            precondition = PRE_T1)
    void ITC112_createTeacher_duplicateEmail() throws Exception {
        seedT1();
        JsonNode res = expect(postTeacher(payload("ITCGV9014", "Hồ Văn", "Sơn", "itc.gv9001@tlu.edu.vn", "0999000014",
                "Trường Đại học Thủy lợi", ktpmId, "ThS.")), 409, 3014);
        assertThat(res.path("message").asText()).isEqualTo("Email trùng với tài khoản đã tồn tại trong hệ thống");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9014")).isEmpty();
        Account acc = teacher("ITCGV9001").getAccount();
        assertThat(acc.getEmail()).isEqualTo("itc.gv9001@tlu.edu.vn");
        assertThat(acc.getFirstName() + " " + acc.getLastName()).isEqualTo("Nguyễn Văn Kiểm");
    }

    @Test
    @IntegrationTestCase(id = "ITC113", function = FN_CREATE,
            description = "Verify that creating a lecturer whose organization does not match the email domain is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /teacher with code ITCGV9015, last name \"Bùi Đức\", first name \"Long\", email itc.gv9015@tlu.edu.vn, phone 0999000015, organization \"Trường Đại học Bách khoa Hà Nội\", major \"Kỹ thuật phần mềm\", academic title \"ThS.\".",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Đơn vị công tác và Ngành không hợp lệ, vui lòng kiểm tra lại\" (the organization does not match the @tlu.edu.vn email; the organization is external so the major is dropped).\n"
                    + "2. There is no lecturer ITCGV9015.",
            precondition = PRE_ADMIN)
    void ITC113_createTeacher_organizationNotMatchEmail() throws Exception {
        JsonNode res = expect(postTeacher(payload("ITCGV9015", "Bùi Đức", "Long", "itc.gv9015@tlu.edu.vn", "0999000015",
                "Trường Đại học Bách khoa Hà Nội", ktpmId, "ThS.")), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Đơn vị công tác và Ngành không hợp lệ, vui lòng kiểm tra lại");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9015")).isEmpty();
    }

    // ================================================================ Cập nhật

    @Test
    @IntegrationTestCase(id = "ITC114", function = FN_UPDATE,
            description = "Verify that an Admin can update the phone number of a lecturer of any major",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /teacher/{public id of lecturer ITCGV9004} with phone 0999000094, keeping the major \"Công nghệ thông tin\" and the other information.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật thông tin giảng viên thành công\".\n"
                    + "2. Lecturer ITCGV9004 has phone 0999000094 and still belongs to the major \"Công nghệ thông tin\".",
            precondition = PRE_T4)
    void ITC114_updatePhone_otherMajor() throws Exception {
        seedT4();
        Teacher t4 = teacher("ITCGV9004");
        JsonNode res = expect(putTeacher(t4.getId(), updateT4("0999000094", cnttId)), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật thông tin giảng viên thành công");
        Teacher updated = teacher("ITCGV9004");
        assertThat(updated.getAccount().getPhone()).isEqualTo("0999000094");
        assertThat(updated.getMajor().getName()).isEqualTo(cnttName);
    }

    @Test
    @IntegrationTestCase(id = "ITC115", function = FN_UPDATE,
            description = "Verify that an Admin can move a lecturer to another major",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /teacher/{public id of lecturer ITCGV9004} with the major \"Kỹ thuật phần mềm\", keeping the other information.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Cập nhật thông tin giảng viên thành công\".\n"
                    + "2. Lecturer ITCGV9004 belongs to the major \"Kỹ thuật phần mềm\".",
            precondition = PRE_T4)
    void ITC115_updateMajor() throws Exception {
        seedT4();
        Teacher t4 = teacher("ITCGV9004");
        JsonNode res = expect(putTeacher(t4.getId(), updateT4("0999000004", ktpmId)), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Cập nhật thông tin giảng viên thành công");
        assertThat(teacher("ITCGV9004").getMajor().getName()).isEqualTo(ktpmName);
    }

    @Test
    @IntegrationTestCase(id = "ITC116", function = FN_UPDATE,
            description = "Verify that updating a phone number to another account's phone number is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call PUT /teacher/{public id of lecturer ITCGV9001} with phone 0999000003.",
            expected = "1. The API returns HTTP 409 with code = 3014 and message \"Số điện thoại đã tồn tại trong hệ thống\".\n"
                    + "2. The phone number of ITCGV9001 is still 0999000001.",
            precondition = PRE_T1 + "; lecturer \"Lê Minh Tuấn\" (ITCGV9003, phone 0999000003) exists in the system")
    void ITC116_updatePhone_duplicate() throws Exception {
        seedT1();
        seed("ITCGV9003", "Lê Minh", "Tuấn", "itc.gv9003@tlu.edu.vn", "0999000003", "Trường Đại học Thủy lợi", ktpmId, "ThS.");
        Teacher t1 = teacher("ITCGV9001");
        Map<String, Object> body = payload("ITCGV9001", "Nguyễn Văn", "Kiểm", "itc.gv9001@tlu.edu.vn", "0999000003",
                "Trường Đại học Thủy lợi", ktpmId, "TS.");
        JsonNode res = expect(putTeacher(t1.getId(), body), 409, 3014);
        assertThat(res.path("message").asText()).isEqualTo("Số điện thoại đã tồn tại trong hệ thống");
        assertThat(teacher("ITCGV9001").getAccount().getPhone()).isEqualTo("0999000001");
    }

    // ================================================================ Xóa

    @Test
    @IntegrationTestCase(id = "ITC117", function = FN_DELETE,
            description = "Verify that an Admin can delete a lecturer of any major",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call DELETE /teacher/{public id of lecturer ITCGV9004}.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Xóa giảng viên thành công\".\n"
                    + "2. The profile of lecturer ITCGV9004 and the account itc.gv9004@tlu.edu.vn are removed from the system.",
            precondition = PRE_T4 + "; the lecturer has no assignment, registration or thesis")
    void ITC117_deleteTeacher_otherMajor() throws Exception {
        seedT4();
        JsonNode res = expect(mockMvc.perform(delete("/teacher/" + teacher("ITCGV9004").getId()).cookie(admin)).andReturn(), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Xóa giảng viên thành công");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9004")).isEmpty();
        assertThat(accountRepository.findByEmail("itc.gv9004@tlu.edu.vn")).isEmpty();
    }

    // ================================================================ Import

    @Test
    @IntegrationTestCase(id = "ITC118", function = FN_IMPORT,
            description = "Verify that an Admin can import lecturers of several majors with 1 row referring to a major that does not exist",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /teacher/import with file giang_vien_admin.xlsx containing 3 rows: row 2 ITCGV9041 of \"Kỹ thuật phần mềm\"; row 3 ITCGV9042 of \"Công nghệ thông tin\"; row 4 ITCGV9043 of \"Ngành ABC\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Xử lý file import hoàn tất\"; 3 rows in total, 2 succeeded, 1 failed.\n"
                    + "2. Rows 2 and 3 \"Thêm giáo viên thành công\"; row 4 fails with \"Ngành học không tồn tại trong hệ thống\".\n"
                    + "3. ITCGV9041 belongs to \"Kỹ thuật phần mềm\" and ITCGV9042 to \"Công nghệ thông tin\"; there is no ITCGV9043.",
            precondition = PRE_ADMIN + "; codes ITCGV9041–ITCGV9043 do not exist in the system")
    void ITC118_import_multiMajor() throws Exception {
        byte[] xlsx = buildXlsx(List.of(
                List.of("Mã giảng viên", "Họ và tên đệm", "Tên", "Email", "Số điện thoại", "Đơn vị công tác", "Ngành", "Học hàm / Học vị"),
                List.of("ITCGV9041", "Đinh Công", "Mạnh", "itc.gv9041@tlu.edu.vn", "0999000041", "Trường Đại học Thủy lợi", ktpmName, "ThS."),
                List.of("ITCGV9042", "Ngô Thị", "Mai", "itc.gv9042@tlu.edu.vn", "0999000042", "Trường Đại học Thủy lợi", cnttName, "TS."),
                List.of("ITCGV9043", "Lý Văn", "Phúc", "itc.gv9043@tlu.edu.vn", "0999000043", "Trường Đại học Thủy lợi", "Ngành ABC", "ThS.")));
        JsonNode res = expect(importFile("giang_vien_admin.xlsx", xlsx), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Xử lý file import hoàn tất");
        JsonNode d = res.path("data");
        assertThat(d.path("totalRows").asInt()).isEqualTo(3);
        assertThat(d.path("successCount").asInt()).isEqualTo(2);
        assertThat(d.path("errorCount").asInt()).isEqualTo(1);
        Map<Integer, String> messages = new HashMap<>();
        for (JsonNode r : d.path("rowResults")) messages.put(r.path("rowNumber").asInt(), r.path("message").asText());
        assertThat(messages.get(2)).isEqualTo("Thêm giáo viên thành công");
        assertThat(messages.get(3)).isEqualTo("Thêm giáo viên thành công");
        assertThat(messages.get(4)).isEqualTo("Ngành học không tồn tại trong hệ thống");
        assertThat(teacher("ITCGV9041").getMajor().getName()).isEqualTo(ktpmName);
        assertThat(teacher("ITCGV9042").getMajor().getName()).isEqualTo(cnttName);
        assertThat(teacherRepository.findByTeacherCode("ITCGV9043")).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC119", function = FN_IMPORT,
            description = "Verify that importing an Excel file whose header row does not match the template is rejected",
            procedure = "1. Log in as the Admin.\n"
                    + "2. Call POST /teacher/import with file sai_tieu_de.xlsx with the header \"Họ tên | Địa chỉ\" and 1 data row.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Dòng tiêu đề không đúng với file mẫu\".\n"
                    + "2. No lecturer is created.",
            precondition = PRE_ADMIN)
    void ITC119_import_wrongHeader() throws Exception {
        long before = teacherRepository.count();
        byte[] xlsx = buildXlsx(List.of(List.of("Họ tên", "Địa chỉ"), List.of("Nguyễn Văn Test", "Hà Nội")));
        JsonNode res = expect(importFile("sai_tieu_de.xlsx", xlsx), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Dòng tiêu đề không đúng với file mẫu");
        assertThat(teacherRepository.count()).isEqualTo(before);
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-058", scenario = "A Head of Major accesses the Admin's system-wide lecturer list",
            roleSession = "Head of Major (HEAD_OF_MAJOR) of \"Kỹ thuật phần mềm\"", technique = Technique.EP,
            given = "Lecturers ITCGV9001 (\"Kỹ thuật phần mềm\") and ITCGV9004 (\"Công nghệ thông tin\") exist in the system",
            when = "GET /teacher with keyword = \"ITCGV900\", without a major filter, with the Head of Major session",
            then = "HTTP 200, code = 1000; only lecturers of the major in charge are returned (ITCGV9001), and lecturers of other majors are not exposed (ITCGV9004)")
    void TC_SEC_058_headOfMajor_cannotSeeOtherMajors() throws Exception {
        seedT1();
        seedT4();
        Cookie tbm = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN major m ON m.head_account_id = a.id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE ur.role_name = 'HEAD_OF_MAJOR' AND a.status = 1 "
                + "AND m.code = 'KTPM01' ORDER BY a.id LIMIT 1"));
        JsonNode content = expect(mockMvc.perform(get("/teacher").param("keyword", "ITCGV900")
                .param("page", "0").param("size", "10").cookie(tbm)).andReturn(), 200, 1000).path("data").path("content");
        assertThat(codes(content)).containsExactly("ITCGV9001");
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-059", scenario = "A student calls the create lecturer API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "POST /teacher (code ITCGV9051, itc.gv9051@tlu.edu.vn) with the Student session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; lecturer ITCGV9051 is not created")
    void TC_SEC_059_student_createTeacher() throws Exception {
        Cookie student = cookieOf(firstAccountId("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        MvcResult result = mockMvc.perform(post("/teacher").cookie(student).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload("ITCGV9051", "Trịnh Văn", "Hải", "itc.gv9051@tlu.edu.vn",
                        "0999000051", "Trường Đại học Thủy lợi", ktpmId, "ThS.")))).andReturn();
        JsonNode res = expect(result, 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(teacherRepository.findByTeacherCode("ITCGV9051")).isEmpty();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-060", scenario = "An unauthenticated user calls the delete lecturer API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent; lecturer ITCGV9001 exists in the system",
            when = "DELETE /teacher/{public id of lecturer ITCGV9001}",
            then = "HTTP 401, code = 2000; lecturer ITCGV9001 still exists in the system")
    void TC_SEC_060_anonymous_deleteTeacher() throws Exception {
        seedT1();
        expect(mockMvc.perform(delete("/teacher/" + teacher("ITCGV9001").getId())).andReturn(), 401, 2000);
        assertThat(teacherRepository.findByTeacherCode("ITCGV9001")).isPresent();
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

    private Map<String, Object> updateT4(String phone, String majorId) {
        return payload("ITCGV9004", "Phạm Quốc", "Bảo", "itc.gv9004@tlu.edu.vn", phone, "Trường Đại học Thủy lợi", majorId, "TS.");
    }

    private MvcResult postTeacher(Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/teacher").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private MvcResult putTeacher(Long id, Map<String, Object> body) throws Exception {
        return mockMvc.perform(put("/teacher/" + id).cookie(admin).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private MvcResult importFile(String name, byte[] bytes) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", name,
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);
        return mockMvc.perform(multipart("/teacher/import").file(file).cookie(admin)).andReturn();
    }

    private void seed(String code, String first, String last, String email, String phone, String org, String majorId, String title) throws Exception {
        expect(postTeacher(payload(code, first, last, email, phone, org, majorId, title)), 200, 1000);
    }

    private void seedT1() throws Exception {
        seed("ITCGV9001", "Nguyễn Văn", "Kiểm", "itc.gv9001@tlu.edu.vn", "0999000001", "Trường Đại học Thủy lợi", ktpmId, "TS.");
    }

    private void seedT4() throws Exception {
        seed("ITCGV9004", "Phạm Quốc", "Bảo", "itc.gv9004@tlu.edu.vn", "0999000004", "Trường Đại học Thủy lợi", cnttId, "TS.");
    }

    private Teacher teacher(String code) {
        return teacherRepository.findByTeacherCode(code).orElseThrow(() -> new AssertionError("Không có giảng viên " + code));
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

    private static List<String> codes(JsonNode list) {
        List<String> out = new ArrayList<>();
        for (JsonNode t : list) out.add(t.path("teacherCode").asText());
        return out;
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
