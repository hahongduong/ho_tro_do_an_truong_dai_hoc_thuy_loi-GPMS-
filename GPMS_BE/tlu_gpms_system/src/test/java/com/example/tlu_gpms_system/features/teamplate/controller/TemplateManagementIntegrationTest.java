package com.example.tlu_gpms_system.features.teamplate.controller;

import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.InvalidateTokenRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.teamplate.entity.File;
import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import com.example.tlu_gpms_system.features.teamplate.repository.FileRepository;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.nimbusds.jwt.SignedJWT;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Template File Management for Head of Major and Viewing for Student & Supervisor",
        sheet = "TemplateManagement",
        requirement = "Verify Head of Major CRUD operations (GET/POST/PUT/DELETE /template) with validation, Supervisor read-only viewing (GET /template), Student shared-only viewing (GET /template/shared), and RBAC enforcement",
        description = "Integration tests covering /template and /template/shared endpoints, Cloudinary metadata persistence, file extension/name validation, 404 handling (3071), shared-type filtering, and 401/403 security controls",
        precondition = "Active accounts exist for Head of Major, Supervisor, and Student along with template records in table file"
)
class TemplateManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private FileRepository fileRepository;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private InvalidateTokenRepository invalidateTokenRepository;

    @MockBean
    private CloudinaryFunction cloudinaryFunction;

    @PersistenceContext
    private EntityManager entityManager;

    private Account headAccount;
    private Account supervisorAccount;
    private Account studentAccount;

    private File sharedOutlineFile;
    private File internalTemplateFile;

    private String headToken;
    private Cookie headCookie;
    private Cookie supervisorCookie;
    private Cookie studentCookie;

    @BeforeEach
    void setUp() {
        Role headRole = getOrCreateRole("HEAD_OF_MAJOR", "Trưởng ngành");
        Role supervisorRole = getOrCreateRole("SUPERVISOR", "Giảng viên hướng dẫn");
        Role studentRole = getOrCreateRole("STUDENT", "Sinh viên");

        headAccount = saveAccount("itc.tpl.tbm@tlu.edu.vn", "Nguyễn Văn", "Trưởng", "0994000001", Set.of(headRole, supervisorRole));
        supervisorAccount = saveAccount("itc.tpl.gvhd@tlu.edu.vn", "Trần Minh", "An", "0994000002", Set.of(supervisorRole));
        studentAccount = saveAccount("itc.tpl.sv@gmail.com", "Lê Thị", "Hoa", "0994000003", Set.of(studentRole));

        sharedOutlineFile = fileRepository.saveAndFlush(File.builder()
                .fileName("ITC Đề cương mẫu K65")
                .fileUrl("https://res.cloudinary.com/demo/raw/upload/gpms/templates/itc_outline.pdf")
                .publicValue("gpms/templates/itc_outline")
                .fileSize(10240L)
                .fileType(FileType.OUTLINE)
                .uploadedBy(headAccount)
                .build());

        internalTemplateFile = fileRepository.saveAndFlush(File.builder()
                .fileName("ITC Biểu mẫu chấm điểm nội bộ")
                .fileUrl("https://res.cloudinary.com/demo/raw/upload/gpms/templates/itc_internal.docx")
                .publicValue("gpms/templates/itc_internal")
                .fileSize(20480L)
                .fileType(FileType.TEMPLATE)
                .uploadedBy(headAccount)
                .build());

        headToken = authenticationService.createToken(headAccount);
        headCookie = new Cookie("access_token", headToken);
        supervisorCookie = new Cookie("access_token", authenticationService.createToken(supervisorAccount));
        studentCookie = new Cookie("access_token", authenticationService.createToken(studentAccount));

        given(cloudinaryFunction.uploadFile(any(), anyString())).willAnswer(invocation -> {
            String uniqueId = UUID.randomUUID().toString();
            return new CloudinaryUploadResult(
                    "https://res.cloudinary.com/demo/raw/upload/gpms/templates/" + uniqueId + ".pdf",
                    "gpms/templates/" + uniqueId,
                    12345L
            );
        });
    }

    private Role getOrCreateRole(String name, String description) {
        return roleRepository.findById(name).orElseGet(() -> {
            Role role = new Role();
            role.setName(name);
            role.setDescription(description);
            return roleRepository.save(role);
        });
    }

    private Account saveAccount(String email, String firstName, String lastName, String phone, Set<Role> roles) {
        return accountRepository.saveAndFlush(Account.builder()
                .email(email)
                .firstName(firstName)
                .lastName(lastName)
                .phone(phone)
                .status(true)
                .roles(new HashSet<>(roles))
                .build());
    }

    // =========================================================================
    // FUNCTIONAL TEST CASES (ITC001 .. ITC012)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "Head of Major View And Filter Templates",
            description = "Verify that a Head of Major opens the Document Management page, loads all templates via GET /template matching the database total, and sees management controls",
            procedure = "1. Log in as a Head of Major.\n"
                    + "2. Navigate to \"/department/documents-management\".",
            expected = "1. The API GET /template returns HTTP 200 with code = 1000.\n"
                    + "2. Response totalElements matches SELECT COUNT(*) FROM file in the database.\n"
                    + "3. The page displays the search box, type filter dropdown, \"Tải lên tài liệu\" button, and template table.",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC001_headOfMajorLoadsAllTemplates_matchesDbTotal() throws Exception {
        long dbTotal = fileRepository.count();

        mockMvc.perform(get("/template")
                        .param("size", "100")
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.totalElements").value(dbTotal))
                .andExpect(jsonPath("$.data.content[*].fileName", hasItem(sharedOutlineFile.getFileName())))
                .andExpect(jsonPath("$.data.content[*].fileName", hasItem(internalTemplateFile.getFileName())));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "Head of Major View And Filter Templates",
            description = "Verify that a Head of Major searches templates by keyword and filters by fileType accurately matching the database",
            procedure = "1. Seed templates of different types (e.g., OUTLINE and TEMPLATE).\n"
                    + "2. On \"/department/documents-management\", enter keyword in \"Tìm theo tên tài liệu\" and select a type in \"Lọc theo loại tài liệu\".",
            expected = "1. Both search and filter trigger GET /template with keyword/fileType params and return HTTP 200.\n"
                    + "2. The rendered rows match the matching rows in the database.",
            precondition = "1. An active Head of Major account and sample template records exist."
    )
    void ITC002_headOfMajorSearchesAndFiltersTemplates() throws Exception {
        mockMvc.perform(get("/template")
                        .param("keyword", "ITC Đề cương")
                        .param("fileType", "OUTLINE")
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].fileName").value(sharedOutlineFile.getFileName()))
                .andExpect(jsonPath("$.data.content[0].fileType").value("OUTLINE"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "Upload Template File",
            description = "Verify that a Head of Major uploads a valid template file with custom fileName and fileType via UI and persists it in the database",
            procedure = "1. On \"/department/documents-management\", click \"Tải lên tài liệu\".\n"
                    + "2. Select a valid \".pdf\" file, enter \"Tên tài liệu\", choose \"Đề cương\" (OUTLINE), and click \"Tải lên\".",
            expected = "1. The API POST /template returns HTTP 200 with code = 1000 and message \"Thêm mới tài liệu thành công\".\n"
                    + "2. The toast \"Thêm mới tài liệu thành công\" appears, the dialog closes, and the new document appears in the table.\n"
                    + "3. The database contains the new row in table \"file\" with matching file_name, file_type = OUTLINE, file_size > 0, non-empty file_url, and uploaded_by.",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC003_uploadTemplateWithCustomName_persistsToDb() throws Exception {
        String customName = "ITC Tài liệu mới " + UUID.randomUUID();
        MockMultipartFile filePart = new MockMultipartFile(
                "file", "outline.pdf", MediaType.APPLICATION_PDF_VALUE, "%PDF-1.4\n%%EOF".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/template")
                        .file(filePart)
                        .param("fileName", customName)
                        .param("fileType", "OUTLINE")
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm mới tài liệu thành công"));

        entityManager.flush();
        entityManager.clear();
        File saved = fileRepository.findAll().stream()
                .filter(f -> customName.equals(f.getFileName()))
                .findFirst()
                .orElseThrow();
        assertThat(saved.getFileType()).isEqualTo(FileType.OUTLINE);
        assertThat(saved.getFileSize()).isGreaterThan(0L);
        assertThat(saved.getFileUrl()).isNotBlank();
        assertThat(saved.getUploadedBy().getId()).isEqualTo(headAccount.getId());
    }

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "Upload Template File",
            description = "Verify uploading a valid file without a custom fileName falls back to the original filename and stores the selected fileType",
            procedure = "1. Open \"Tải lên tài liệu\", attach a valid \".txt\" file, clear \"Tên tài liệu\", choose \"Tài liệu mẫu\" (TEMPLATE), and click \"Tải lên\".",
            expected = "1. The API POST /template returns HTTP 200 with code = 1000 and message \"Thêm mới tài liệu thành công\".\n"
                    + "2. The database stores file_name equal to the original uploaded filename and file_type = TEMPLATE.",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC004_uploadTemplateWithoutCustomName_usesOriginalFileName() throws Exception {
        String origName = "itc_auto_" + UUID.randomUUID() + ".txt";
        MockMultipartFile filePart = new MockMultipartFile(
                "file", origName, MediaType.TEXT_PLAIN_VALUE, "Template content".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/template")
                        .file(filePart)
                        .param("fileName", "")
                        .param("fileType", "TEMPLATE")
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm mới tài liệu thành công"));

        entityManager.flush();
        entityManager.clear();
        File saved = fileRepository.findAll().stream()
                .filter(f -> origName.equals(f.getFileName()))
                .findFirst()
                .orElseThrow();
        assertThat(saved.getFileType()).isEqualTo(FileType.TEMPLATE);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "Upload Template File",
            description = "Verify upload validation rejects empty file, missing fileType, unsupported file extension, and fileName over 255 characters without saving to the database",
            procedure = "1. Submit \"Tải lên tài liệu\" with empty file/fileType and with an unsupported extension (e.g., \".exe\").\n"
                    + "2. Send POST /template with an unsupported extension and with fileName exceeding 255 characters.",
            expected = "1. Validation displays Vietnamese error messages (e.g., \"Vui lòng chọn tài liệu cần tải lên\", \"Định dạng tài liệu không được hỗ trợ...\") and API returns HTTP 400 with code = 4000.\n"
                    + "2. Total records in table \"file\" do not change.",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC005_uploadValidation_rejectsEmptyInvalidExtAndLongName() throws Exception {
        long countBefore = fileRepository.count();

        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.pdf", MediaType.APPLICATION_PDF_VALUE, new byte[0]);
        mockMvc.perform(multipart("/template")
                        .file(emptyFile)
                        .param("fileName", "Empty")
                        .param("fileType", "OUTLINE")
                        .cookie(headCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Vui lòng chọn tài liệu cần tải lên"));

        MockMultipartFile badExt = new MockMultipartFile("file", "malware.exe", MediaType.APPLICATION_OCTET_STREAM_VALUE, "MZ".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/template")
                        .file(badExt)
                        .param("fileName", "Bad Ext")
                        .param("fileType", "TEMPLATE")
                        .cookie(headCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Định dạng tài liệu không được hỗ trợ (chỉ nhận PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, ZIP, RAR)"));

        MockMultipartFile validFile = new MockMultipartFile("file", "ok.txt", MediaType.TEXT_PLAIN_VALUE, "ok".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/template")
                        .file(validFile)
                        .param("fileName", "A".repeat(256))
                        .param("fileType", "TEMPLATE")
                        .cookie(headCookie))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Tên tài liệu không được vượt quá 255 ký tự"));

        assertThat(fileRepository.count()).isEqualTo(countBefore);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "Update Template File",
            description = "Verify updating template metadata (fileName and fileType) without replacing the file updates the database and keeps fileUrl unchanged",
            procedure = "1. On \"/department/documents-management\", click \"Sửa <fileName>\" on a template.\n"
                    + "2. Change \"Tên tài liệu\" and \"Loại tài liệu\", leave replacement file empty, and click \"Lưu thay đổi\".",
            expected = "1. The API PUT /template/{publicId} returns HTTP 200 with code = 1000 and message \"Cập nhật tài liệu thành công\".\n"
                    + "2. A green toast appears, the table updates, and the database updates file_name and file_type while keeping the original file_url and public_value.",
            precondition = "1. An active Head of Major account and an existing template file exist."
    )
    void ITC006_updateTemplateMetadataOnly_preservesFileUrl() throws Exception {
        String origUrl = sharedOutlineFile.getFileUrl();
        String origPublicVal = sharedOutlineFile.getPublicValue();

        mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", sharedOutlineFile.getPublicId())
                        .param("fileName", "ITC Báo cáo toàn văn đã sửa")
                        .param("fileType", "FINAL_REPORT")
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật tài liệu thành công"));

        entityManager.flush();
        entityManager.clear();
        File updated = fileRepository.findById(sharedOutlineFile.getId()).orElseThrow();
        assertThat(updated.getFileName()).isEqualTo("ITC Báo cáo toàn văn đã sửa");
        assertThat(updated.getFileType()).isEqualTo(FileType.FINAL_REPORT);
        assertThat(updated.getFileUrl()).isEqualTo(origUrl);
        assertThat(updated.getPublicValue()).isEqualTo(origPublicVal);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "Update Template File",
            description = "Verify replacing the uploaded file via PUT /template/{publicId} updates fileUrl/fileSize in the database, and missing publicId returns HTTP 404 code 3071",
            procedure = "1. Click \"Sửa <fileName>\", attach a new valid file, and click \"Lưu thay đổi\".\n"
                    + "2. Call PUT /template/{publicId} for a random non-existent UUID.",
            expected = "1. Updating with a new file returns HTTP 200 with code = 1000 and message \"Cập nhật tài liệu thành công\", updating file_url and file_size in the database.\n"
                    + "2. Updating a non-existent publicId returns HTTP 404 with code = 3071 and message \"Không tìm thấy tài liệu\".",
            precondition = "1. An active Head of Major account and an existing template file exist."
    )
    void ITC007_updateTemplateReplaceFileAndNotFound() throws Exception {
        String origUrl = internalTemplateFile.getFileUrl();
        MockMultipartFile newFile = new MockMultipartFile(
                "file", "new_template.pdf", MediaType.APPLICATION_PDF_VALUE, "%PDF-1.4\n%%EOF".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", internalTemplateFile.getPublicId())
                        .file(newFile)
                        .param("fileName", "ITC Tài liệu đã thay file")
                        .param("fileType", "TEMPLATE")
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật tài liệu thành công"));

        entityManager.flush();
        entityManager.clear();
        File updated = fileRepository.findById(internalTemplateFile.getId()).orElseThrow();
        assertThat(updated.getFileName()).isEqualTo("ITC Tài liệu đã thay file");
        assertThat(updated.getFileUrl()).isNotEqualTo(origUrl);
        assertThat(updated.getFileSize()).isEqualTo(12345L);

        mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", UUID.randomUUID())
                        .param("fileName", "Missing")
                        .param("fileType", "OUTLINE")
                        .cookie(headCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3071))
                .andExpect(jsonPath("$.message").value("Không tìm thấy tài liệu"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Delete Template File",
            description = "Verify deleting a template via UI removes the record from the database, and deleting a non-existent ID returns HTTP 404 code 3071",
            procedure = "1. On \"/department/documents-management\", click \"Xóa <fileName>\" and confirm \"Xác nhận xóa\".\n"
                    + "2. Call DELETE /template/{publicId} with a non-existent UUID.",
            expected = "1. The API DELETE /template/{publicId} returns HTTP 200 with code = 1000 and message \"Xóa tài liệu thành công\".\n"
                    + "2. The toast appears, the row disappears from the table, and the record is deleted from table \"file\".\n"
                    + "3. Deleting a non-existent UUID returns HTTP 404 with code = 3071 and message \"Không tìm thấy tài liệu\".",
            precondition = "1. An active Head of Major account and a target template record exist."
    )
    void ITC008_deleteTemplate_removesDbRecordAndMissingReturns404() throws Exception {
        UUID publicId = internalTemplateFile.getPublicId();

        mockMvc.perform(delete("/template/{publicId}", publicId).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xóa tài liệu thành công"));

        entityManager.flush();
        entityManager.clear();
        assertThat(fileRepository.findByPublicId(publicId)).isEmpty();

        mockMvc.perform(delete("/template/{publicId}", publicId).cookie(headCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3071))
                .andExpect(jsonPath("$.message").value("Không tìm thấy tài liệu"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Supervisor View Templates",
            description = "Verify that a Supervisor views all template categories via GET /template on \"/lecturer/templates\" without edit/delete/upload controls",
            procedure = "1. Log in as a Supervisor.\n"
                    + "2. Open \"/lecturer/templates\".",
            expected = "1. The API GET /template returns HTTP 200 with code = 1000 matching the total count in table \"file\".\n"
                    + "2. Templates of all types (including OUTLINE and TEMPLATE) are visible.\n"
                    + "3. The page does not render \"Tải lên tài liệu\", Edit, or Delete buttons.",
            precondition = "1. An active Supervisor account and sample templates exist in the system."
    )
    void ITC009_supervisorViewsAllTemplates() throws Exception {
        long dbTotal = fileRepository.count();

        mockMvc.perform(get("/template")
                        .param("size", "100")
                        .cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.totalElements").value(dbTotal))
                .andExpect(jsonPath("$.data.content[*].fileName", hasItem(sharedOutlineFile.getFileName())))
                .andExpect(jsonPath("$.data.content[*].fileName", hasItem(internalTemplateFile.getFileName())));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Supervisor View Templates",
            description = "Verify that a Supervisor searches by keyword, filters by fileType, and can access template download links on \"/lecturer/templates\"",
            procedure = "1. On \"/lecturer/templates\" as a Supervisor, enter a keyword in \"Tìm theo tên tài liệu\" and filter by \"Tài liệu mẫu\" (TEMPLATE).\n"
                    + "2. Inspect the clickable template download button.",
            expected = "1. Search and filter call GET /template with keyword and fileType parameters and display rows matching the database.\n"
                    + "2. Clicking or inspecting the template entry shows a valid downloadable title/link backed by fileUrl.",
            precondition = "1. An active Supervisor account and sample templates exist in the system."
    )
    void ITC010_supervisorFiltersAndGetsDownloadUrl() throws Exception {
        mockMvc.perform(get("/template")
                        .param("keyword", "ITC Biểu mẫu")
                        .param("fileType", "TEMPLATE")
                        .cookie(supervisorCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].fileName").value(internalTemplateFile.getFileName()))
                .andExpect(jsonPath("$.data.content[0].fileUrl").value(internalTemplateFile.getFileUrl()));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC011",
            function = "Student View Shared Templates",
            description = "Verify that a Student loads only shared template types via GET /template/shared on \"/student/documents\" matching the database without management controls",
            procedure = "1. Log in as a Student.\n"
                    + "2. Open \"/student/documents\" on the Student portal.",
            expected = "1. The API GET /template/shared returns HTTP 200 with code = 1000.\n"
                    + "2. Response totalElements matches SELECT COUNT(*) FROM file WHERE file_type IN ('OUTLINE', 'FINAL_REPORT', 'DEFENSE_PRESENTATION').\n"
                    + "3. Shared templates (e.g., OUTLINE) are visible while internal types (e.g., TEMPLATE) are excluded, and no upload/edit/delete buttons are rendered.",
            precondition = "1. An active Student account exists and templates of both shared (OUTLINE) and hidden (TEMPLATE) types exist."
    )
    void ITC011_studentViewsOnlySharedTemplates() throws Exception {
        long dbSharedCount = fileRepository.findAll().stream()
                .filter(f -> Set.of(FileType.OUTLINE, FileType.FINAL_REPORT, FileType.DEFENSE_PRESENTATION).contains(f.getFileType()))
                .count();

        mockMvc.perform(get("/template/shared")
                        .param("size", "100")
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.totalElements").value(dbSharedCount))
                .andExpect(jsonPath("$.data.content[*].fileName", hasItem(sharedOutlineFile.getFileName())))
                .andExpect(jsonPath("$.data.content[*].fileName", not(hasItem(internalTemplateFile.getFileName()))));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC012",
            function = "Student View Shared Templates",
            description = "Verify Student template search and filtering only exposes shared categories (OUTLINE, FINAL_REPORT, DEFENSE_PRESENTATION) and returns empty for hidden fileType",
            procedure = "1. On \"/student/documents\", search by keyword and filter by \"Đề cương\" (OUTLINE) in \"Lọc theo loại tài liệu\".\n"
                    + "2. Request GET /template/shared?fileType=TEMPLATE as a Student.",
            expected = "1. Searching and filtering call GET /template/shared and return matching shared records consistent with the database.\n"
                    + "2. The dropdown contains only \"Đề cương\", \"Báo cáo toàn văn\", and \"Slide bảo vệ\".\n"
                    + "3. GET /template/shared?fileType=TEMPLATE returns HTTP 200 with totalElements = 0 and empty content.",
            precondition = "1. An active Student account and templates of shared and hidden types exist."
    )
    void ITC012_studentFiltersSharedAndHiddenTypeReturnsEmpty() throws Exception {
        mockMvc.perform(get("/template/shared")
                        .param("keyword", "ITC Đề cương")
                        .param("fileType", "OUTLINE")
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].fileName").value(sharedOutlineFile.getFileName()));

        mockMvc.perform(get("/template/shared")
                        .param("fileType", "TEMPLATE")
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.content", hasSize(0)));
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-081 .. TC-SEC-085)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-081",
            scenario = "An unauthenticated user opens template pages and calls template management APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/department/documents-management\", \"/lecturer/templates\", and \"/student/documents\", and call GET /template, GET /template/shared, POST /template, PUT /template/{publicId}, and DELETE /template/{publicId}",
            then = "All API endpoints return HTTP 401 with code = 2000; browsers redirect to \"/login\" and display no template data"
    )
    void TC_SEC_081_unauthenticatedRequests_return401() throws Exception {
        mockMvc.perform(get("/template"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(get("/template/shared"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());

        MockMultipartFile file = new MockMultipartFile("file", "a.txt", MediaType.TEXT_PLAIN_VALUE, "a".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/template").file(file).param("fileType", "TEMPLATE"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", sharedOutlineFile.getPublicId())
                        .param("fileName", "x").param("fileType", "OUTLINE"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(delete("/template/{publicId}", sharedOutlineFile.getPublicId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-082",
            scenario = "A logged-out Head of Major token is reused to access template management endpoints",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The Head of Major has logged out via POST /log-out so the access_token jti is stored in invalidate_token",
            when = "Call GET /template, POST /template, and DELETE /template/{publicId} with the logged-out access_token cookie",
            then = "All three endpoints return HTTP 401 with code = 2000 and neither return nor modify template data"
    )
    void TC_SEC_082_loggedOutToken_returns401() throws Exception {
        String jti = SignedJWT.parse(headToken).getJWTClaimsSet().getJWTID();

        mockMvc.perform(post("/log-out").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));
        assertThat(invalidateTokenRepository.existsById(jti)).isTrue();

        mockMvc.perform(get("/template").cookie(headCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        MockMultipartFile file = new MockMultipartFile("file", "a.txt", MediaType.TEXT_PLAIN_VALUE, "a".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/template").file(file).param("fileType", "TEMPLATE").cookie(headCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(delete("/template/{publicId}", sharedOutlineFile.getPublicId()).cookie(headCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-083",
            scenario = "A forged or tampered access_token cookie is sent to template endpoints",
            roleSession = "Tampered token (Invalid JWT signature)",
            technique = Technique.ERROR_GUESSING,
            given = "The client holds a malformed access_token cookie with an invalid JWT signature",
            when = "Call GET /template, GET /template/shared, POST /template, PUT /template/{publicId}, and DELETE /template/{publicId} with the tampered token",
            then = "All endpoints return HTTP 401 with code = 2000 and return no template data"
    )
    void TC_SEC_083_tamperedToken_returns401() throws Exception {
        Cookie tampered = new Cookie("access_token", "invalid.tampered.jwt.token");

        mockMvc.perform(get("/template").cookie(tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/template/shared").cookie(tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        MockMultipartFile file = new MockMultipartFile("file", "a.txt", MediaType.TEXT_PLAIN_VALUE, "a".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/template").file(file).param("fileType", "TEMPLATE").cookie(tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", sharedOutlineFile.getPublicId())
                        .param("fileName", "x").param("fileType", "OUTLINE").cookie(tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(delete("/template/{publicId}", sharedOutlineFile.getPublicId()).cookie(tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-084",
            scenario = "A Student attempts to call Head of Major write APIs or access \"/department/documents-management\"",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in as an active Student without role HEAD_OF_MAJOR",
            when = "Call POST /template, PUT /template/{publicId}, and DELETE /template/{publicId} as Student, and open \"/department/documents-management\"",
            then = "All write endpoints return HTTP 403 with code = 2001 (\"Bạn không có quyền truy cập (access denied)\"), database remains unchanged, and UI grants no management actions"
    )
    void TC_SEC_084_studentWriteEndpointsForbidden_returns403() throws Exception {
        long countBefore = fileRepository.count();

        MockMultipartFile file = new MockMultipartFile("file", "s.txt", MediaType.TEXT_PLAIN_VALUE, "s".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/template").file(file).param("fileType", "OUTLINE").cookie(studentCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", sharedOutlineFile.getPublicId())
                        .param("fileName", "Hack").param("fileType", "OUTLINE").cookie(studentCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(delete("/template/{publicId}", sharedOutlineFile.getPublicId()).cookie(studentCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        assertThat(fileRepository.count()).isEqualTo(countBefore);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-085",
            scenario = "A Supervisor attempts to call Head of Major write APIs or access \"/department/documents-management\"",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in as an active Supervisor without role HEAD_OF_MAJOR",
            when = "Call POST /template, PUT /template/{publicId}, and DELETE /template/{publicId} as Supervisor, and open \"/department/documents-management\"",
            then = "All write endpoints return HTTP 403 with code = 2001 (\"Bạn không có quyền truy cập (access denied)\"), database remains unchanged, and UI shows no Head of Major management actions"
    )
    void TC_SEC_085_supervisorWriteEndpointsForbidden_returns403() throws Exception {
        long countBefore = fileRepository.count();

        MockMultipartFile file = new MockMultipartFile("file", "g.txt", MediaType.TEXT_PLAIN_VALUE, "g".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/template").file(file).param("fileType", "TEMPLATE").cookie(supervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", internalTemplateFile.getPublicId())
                        .param("fileName", "Hack").param("fileType", "TEMPLATE").cookie(supervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        mockMvc.perform(delete("/template/{publicId}", internalTemplateFile.getPublicId()).cookie(supervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        assertThat(fileRepository.count()).isEqualTo(countBefore);
    }
}
