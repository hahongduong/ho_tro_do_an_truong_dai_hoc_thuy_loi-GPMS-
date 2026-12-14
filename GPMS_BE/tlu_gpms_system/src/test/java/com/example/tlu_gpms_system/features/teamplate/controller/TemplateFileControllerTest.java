package com.example.tlu_gpms_system.features.teamplate.controller;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileCreationRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileUpdateRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.response.TemplateFileResponse;
import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import com.example.tlu_gpms_system.features.teamplate.service.TemplateFileService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TemplateFileControllerTest {

    // Tài liệu "Mẫu đề cương 2025" do Trưởng bộ môn tải lên
    private static final UUID FILE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID MISSING_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final String FILE_NAME = "Mẫu đề cương 2025";

    @Mock
    TemplateFileService templateFileService;

    @InjectMocks
    TemplateFileController templateFileController;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        // Standalone không tự có resolver cho Pageable nên phải đăng ký thủ công
        mockMvc = MockMvcBuilders.standaloneSetup(templateFileController)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private void expectError(ResultActions actions, ErrorCode error) throws Exception {
        actions.andExpect(status().is(error.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(error.getCode()))
                .andExpect(jsonPath("$.message").value(error.getMessage()));
    }

    private MockMultipartFile docx(String originalName) {
        return new MockMultipartFile("file", originalName,
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", new byte[]{1, 2, 3});
    }

    private TemplateFileResponse document(String name, FileType type) {
        return TemplateFileResponse.builder()
                .publicId(UUID.randomUUID()).fileName(name)
                .fileUrl("https://res.cloudinary.com/demo/raw/upload/" + name)
                .fileType(type).fileTypeName(type.getDescription())
                .fileSize(1024L).fileSizeText("1 KB").uploadedByName("Nguyễn Văn An")
                .build();
    }

    private PageResponse<TemplateFileResponse> page(List<TemplateFileResponse> content, int page, int size) {
        return PageResponse.<TemplateFileResponse>builder()
                .content(content).totalElements(content.size())
                .totalPages(content.isEmpty() ? 0 : 1).page(page).size(size)
                .build();
    }

    // ===== getAll =====

    // getAll(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAll", type = Type.NORMAL,
            precondition = "The system has 2 documents",
            input = "keyword = not provided\n" +
                    "fileType = not provided\n" +
                    "pageable = not provided (default page 0, size 10, newest first)",
            returns = "HTTP 200, code 1000, returns 2 documents sorted by update time")
    void UTC001_getAll_noFilter_returnDefaultPage() throws Exception {
        given(templateFileService.getAll(isNull(), isNull(), any(Pageable.class)))
                .willReturn(page(List.of(document(FILE_NAME, FileType.OUTLINE),
                        document("Mẫu slide bảo vệ", FileType.DEFENSE_PRESENTATION)), 0, 10));

        mockMvc.perform(get("/template"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].fileName").value(FILE_NAME))
                .andExpect(jsonPath("$.data.content[0].fileTypeName").value("Đề cương"));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(templateFileService).getAll(isNull(), isNull(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
        assertThat(captor.getValue().getSort().getOrderFor("updatedAt").getDirection())
                .isEqualTo(Sort.Direction.DESC);
    }

    // getAll(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAll", type = Type.NORMAL,
            precondition = "The system has an outline document named \"Mẫu đề cương 2025\"",
            input = "keyword = \"Mẫu đề cương\"\n" +
                    "fileType = OUTLINE\n" +
                    "pageable = {page: 1, size: 5}",
            returns = "HTTP 200, code 1000, filter and paging are passed to the service")
    void UTC002_getAll_keywordTypeAndPage_passFilters() throws Exception {
        given(templateFileService.getAll(eq("Mẫu đề cương"), eq(FileType.OUTLINE), any(Pageable.class)))
                .willReturn(page(List.of(document(FILE_NAME, FileType.OUTLINE)), 1, 5));

        mockMvc.perform(get("/template")
                        .param("keyword", "Mẫu đề cương")
                        .param("fileType", "OUTLINE")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(5))
                .andExpect(jsonPath("$.data.content[0].fileType").value("OUTLINE"));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(templateFileService).getAll(eq("Mẫu đề cương"), eq(FileType.OUTLINE), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(captor.getValue().getPageSize()).isEqualTo(5);
    }

    // getAll(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAll", type = Type.BOUNDARY,
            precondition = "The system has no documents",
            input = "keyword = not provided\n" +
                    "fileType = not provided\n" +
                    "pageable = not provided",
            returns = "HTTP 200, code 1000, empty document list")
    void UTC003_getAll_noDocuments_returnEmptyPage() throws Exception {
        given(templateFileService.getAll(isNull(), isNull(), any(Pageable.class))).willReturn(page(List.of(), 0, 10));

        mockMvc.perform(get("/template"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.content.length()").value(0));

        verify(templateFileService).getAll(isNull(), isNull(), any(Pageable.class));
    }

    // getAll(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAll", type = Type.ABNORMAL,
            input = "keyword = not provided\n" +
                    "fileType = \"abc\"\n" +
                    "pageable = not provided",
            returns = "HTTP 400, code 1006, the document list is not loaded",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_getAll_fileTypeInvalid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/template").param("fileType", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(templateFileService);
    }

    // ===== getVisibleTemplates =====

    // getVisibleTemplates(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC005", method = "getVisibleTemplates", type = Type.NORMAL,
            precondition = "The system has 1 outline and 1 defense slide document shared with students",
            input = "keyword = not provided\n" +
                    "fileType = not provided\n" +
                    "pageable = not provided (default page 0, size 10, newest first)",
            returns = "HTTP 200, code 1000, returns 2 shared documents")
    void UTC005_getVisibleTemplates_noFilter_returnSharedDocuments() throws Exception {
        given(templateFileService.getVisibleTemplates(isNull(), isNull(), any(Pageable.class)))
                .willReturn(page(List.of(document(FILE_NAME, FileType.OUTLINE),
                        document("Mẫu slide bảo vệ", FileType.DEFENSE_PRESENTATION)), 0, 10));

        mockMvc.perform(get("/template/shared"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.content[1].fileType").value("DEFENSE_PRESENTATION"));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(templateFileService).getVisibleTemplates(isNull(), isNull(), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
        assertThat(captor.getValue().getSort().getOrderFor("updatedAt").getDirection())
                .isEqualTo(Sort.Direction.DESC);
    }

    // getVisibleTemplates(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC006", method = "getVisibleTemplates", type = Type.NORMAL,
            precondition = "The system has a final report document named \"Mẫu báo cáo toàn văn\"",
            input = "keyword = \"báo cáo\"\n" +
                    "fileType = FINAL_REPORT\n" +
                    "pageable = not provided",
            returns = "HTTP 200, code 1000, returns the matching final report document")
    void UTC006_getVisibleTemplates_keywordAndType_passFilters() throws Exception {
        given(templateFileService.getVisibleTemplates(eq("báo cáo"), eq(FileType.FINAL_REPORT), any(Pageable.class)))
                .willReturn(page(List.of(document("Mẫu báo cáo toàn văn", FileType.FINAL_REPORT)), 0, 10));

        mockMvc.perform(get("/template/shared")
                        .param("keyword", "báo cáo")
                        .param("fileType", "FINAL_REPORT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content[0].fileName").value("Mẫu báo cáo toàn văn"));

        verify(templateFileService).getVisibleTemplates(eq("báo cáo"), eq(FileType.FINAL_REPORT), any(Pageable.class));
    }

    // getVisibleTemplates(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC007", method = "getVisibleTemplates", type = Type.BOUNDARY,
            precondition = "Documents of type TEMPLATE are hidden from students",
            input = "keyword = not provided\n" +
                    "fileType = TEMPLATE\n" +
                    "pageable = not provided",
            returns = "HTTP 200, code 1000, empty document list")
    void UTC007_getVisibleTemplates_hiddenType_returnEmptyPage() throws Exception {
        given(templateFileService.getVisibleTemplates(isNull(), eq(FileType.TEMPLATE), any(Pageable.class)))
                .willReturn(page(List.of(), 0, 10));

        mockMvc.perform(get("/template/shared").param("fileType", "TEMPLATE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(0));

        verify(templateFileService).getVisibleTemplates(isNull(), eq(FileType.TEMPLATE), any(Pageable.class));
    }

    // getVisibleTemplates(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC008", method = "getVisibleTemplates", type = Type.ABNORMAL,
            input = "keyword = not provided\n" +
                    "fileType = \"abc\"\n" +
                    "pageable = not provided",
            returns = "HTTP 400, code 1006, the document list is not loaded",
            exception = "Yêu cầu không hợp lệ")
    void UTC008_getVisibleTemplates_fileTypeInvalid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/template/shared").param("fileType", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(templateFileService);
    }

    // ===== create =====

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "create", type = Type.NORMAL,
            precondition = "Logged in as head of major",
            input = "file = \"de-cuong-mau.docx\"\n" +
                    "request = {fileName: \"Mẫu đề cương 2025\", fileType: OUTLINE}",
            returns = "HTTP 200, code 1000, message \"Thêm mới tài liệu thành công\"")
    void UTC009_create_validDocument_returnCreated() throws Exception {
        mockMvc.perform(multipart("/template")
                        .file(docx("de-cuong-mau.docx"))
                        .param("fileName", FILE_NAME)
                        .param("fileType", "OUTLINE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm mới tài liệu thành công"));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        ArgumentCaptor<TemplateFileCreationRequest> requestCaptor =
                ArgumentCaptor.forClass(TemplateFileCreationRequest.class);
        verify(templateFileService).create(fileCaptor.capture(), requestCaptor.capture());
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo("de-cuong-mau.docx");
        assertThat(requestCaptor.getValue().getFileName()).isEqualTo(FILE_NAME);
        assertThat(requestCaptor.getValue().getFileType()).isEqualTo(FileType.OUTLINE);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "create", type = Type.BOUNDARY,
            precondition = "Logged in as head of major",
            input = "file = \"de-cuong-mau.docx\"\n" +
                    "request = {fileName: not provided, fileType: OUTLINE}",
            returns = "HTTP 200, code 1000, message \"Thêm mới tài liệu thành công\"")
    void UTC010_create_noFileName_returnCreated() throws Exception {
        mockMvc.perform(multipart("/template")
                        .file(docx("de-cuong-mau.docx"))
                        .param("fileType", "OUTLINE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm mới tài liệu thành công"));

        ArgumentCaptor<TemplateFileCreationRequest> captor = ArgumentCaptor.forClass(TemplateFileCreationRequest.class);
        verify(templateFileService).create(any(MultipartFile.class), captor.capture());
        assertThat(captor.getValue().getFileName()).isNull();
        assertThat(captor.getValue().getFileType()).isEqualTo(FileType.OUTLINE);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "create", type = Type.ABNORMAL,
            input = "file = \"de-cuong-mau.docx\"\n" +
                    "request = {fileName: \"Mẫu đề cương 2025\", fileType: not provided}",
            returns = "HTTP 400, code 4000, no document is uploaded",
            exception = "Loại tài liệu không được để trống")
    void UTC011_create_fileTypeMissing_returnTypeEmpty() throws Exception {
        expectError(mockMvc.perform(multipart("/template")
                        .file(docx("de-cuong-mau.docx"))
                        .param("fileName", FILE_NAME)),
                ErrorCode.TEMPLATE_FILE_TYPE_EMPTY);

        verifyNoInteractions(templateFileService);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "create", type = Type.BOUNDARY,
            precondition = "Logged in as head of major",
            input = "file = \"de-cuong-mau.docx\"\n" +
                    "request = {fileName: a name of exactly 255 characters, fileType: OUTLINE}",
            returns = "HTTP 200, code 1000, message \"Thêm mới tài liệu thành công\"")
    void UTC012_create_fileName255Chars_returnCreated() throws Exception {
        mockMvc.perform(multipart("/template")
                        .file(docx("de-cuong-mau.docx"))
                        .param("fileName", "a".repeat(255))
                        .param("fileType", "OUTLINE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm mới tài liệu thành công"));

        ArgumentCaptor<TemplateFileCreationRequest> captor = ArgumentCaptor.forClass(TemplateFileCreationRequest.class);
        verify(templateFileService).create(any(MultipartFile.class), captor.capture());
        assertThat(captor.getValue().getFileName()).hasSize(255);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "create", type = Type.BOUNDARY,
            input = "file = \"de-cuong-mau.docx\"\n" +
                    "request = {fileName: a name of 256 characters, fileType: OUTLINE}",
            returns = "HTTP 400, code 4000, no document is uploaded",
            exception = "Tên tài liệu không được vượt quá 255 ký tự")
    void UTC013_create_fileName256Chars_returnNameTooLong() throws Exception {
        expectError(mockMvc.perform(multipart("/template")
                        .file(docx("de-cuong-mau.docx"))
                        .param("fileName", "a".repeat(256))
                        .param("fileType", "OUTLINE")),
                ErrorCode.TEMPLATE_FILE_NAME_TOO_LONG);

        verifyNoInteractions(templateFileService);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "create", type = Type.ABNORMAL,
            input = "file = not provided\n" +
                    "request = {fileName: \"Mẫu đề cương 2025\", fileType: OUTLINE}",
            returns = "HTTP 400, code 4000, no document is uploaded",
            exception = "File import không được để trống")
    void UTC014_create_filePartMissing_returnFileEmpty() throws Exception {
        expectError(mockMvc.perform(multipart("/template")
                        .param("fileName", FILE_NAME)
                        .param("fileType", "OUTLINE")),
                ErrorCode.FILE_EMPTY);

        verifyNoInteractions(templateFileService);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "create", type = Type.ABNORMAL,
            input = "file = \"de-cuong-mau.docx\"\n" +
                    "request = {fileName: \"Mẫu đề cương 2025\", fileType: \"abc\"}",
            returns = "HTTP 422, code 1003, no document is uploaded",
            exception = "Xác thực thất bại")
    void UTC015_create_fileTypeUnknown_returnValidationFail() throws Exception {
        expectError(mockMvc.perform(multipart("/template")
                        .file(docx("de-cuong-mau.docx"))
                        .param("fileName", FILE_NAME)
                        .param("fileType", "abc")),
                ErrorCode.VALIDATION_FAIL);

        verifyNoInteractions(templateFileService);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "create", type = Type.ABNORMAL,
            precondition = "Only PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, ZIP, RAR files are accepted",
            input = "file = \"virus.exe\"\n" +
                    "request = {fileName: \"Mẫu đề cương 2025\", fileType: OUTLINE}",
            returns = "HTTP 400, code 4000",
            exception = "Định dạng tài liệu không được hỗ trợ (chỉ nhận PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, " +
                    "TXT, ZIP, RAR)")
    void UTC016_create_extensionNotAllowed_returnExtensionInvalid() throws Exception {
        willThrow(new AppException(ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID))
                .given(templateFileService).create(any(MultipartFile.class), any(TemplateFileCreationRequest.class));

        expectError(mockMvc.perform(multipart("/template")
                        .file(new MockMultipartFile("file", "virus.exe", "application/octet-stream", new byte[]{1}))
                        .param("fileName", FILE_NAME)
                        .param("fileType", "OUTLINE")),
                ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(templateFileService).create(captor.capture(), any(TemplateFileCreationRequest.class));
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("virus.exe");
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "create", type = Type.BOUNDARY,
            input = "file = \"de-cuong-mau.docx\" (0 bytes)\n" +
                    "request = {fileName: \"Mẫu đề cương 2025\", fileType: OUTLINE}",
            returns = "HTTP 400, code 4000",
            exception = "Vui lòng chọn tài liệu cần tải lên")
    void UTC017_create_emptyFile_returnTemplateFileEmpty() throws Exception {
        willThrow(new AppException(ErrorCode.TEMPLATE_FILE_EMPTY))
                .given(templateFileService).create(any(MultipartFile.class), any(TemplateFileCreationRequest.class));

        expectError(mockMvc.perform(multipart("/template")
                        .file(new MockMultipartFile("file", "de-cuong-mau.docx", "application/octet-stream", new byte[0]))
                        .param("fileName", FILE_NAME)
                        .param("fileType", "OUTLINE")),
                ErrorCode.TEMPLATE_FILE_EMPTY);

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(templateFileService).create(captor.capture(), any(TemplateFileCreationRequest.class));
        assertThat(captor.getValue().isEmpty()).isTrue();
    }

    // ===== update =====

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "update", type = Type.NORMAL,
            precondition = "Document \"Mẫu đề cương 2025\" exists",
            input = "publicId = document \"Mẫu đề cương 2025\"\n" +
                    "file = not provided\n" +
                    "request = {fileName: \"Mẫu đề cương 2026\", fileType: TEMPLATE}",
            returns = "HTTP 200, code 1000, message \"Cập nhật tài liệu thành công\"")
    void UTC018_update_renameWithoutFile_returnUpdated() throws Exception {
        mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", FILE_ID)
                        .param("fileName", "Mẫu đề cương 2026")
                        .param("fileType", "TEMPLATE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật tài liệu thành công"));

        ArgumentCaptor<TemplateFileUpdateRequest> captor = ArgumentCaptor.forClass(TemplateFileUpdateRequest.class);
        verify(templateFileService).update(eq(FILE_ID), isNull(), captor.capture());
        assertThat(captor.getValue().getFileName()).isEqualTo("Mẫu đề cương 2026");
        assertThat(captor.getValue().getFileType()).isEqualTo(FileType.TEMPLATE);
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "update", type = Type.NORMAL,
            precondition = "Document \"Mẫu đề cương 2025\" exists",
            input = "publicId = document \"Mẫu đề cương 2025\"\n" +
                    "file = \"huong-dan-v2.pdf\"\n" +
                    "request = {fileName: not provided, fileType: not provided}",
            returns = "HTTP 200, code 1000, message \"Cập nhật tài liệu thành công\"")
    void UTC019_update_replaceFile_returnUpdated() throws Exception {
        mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", FILE_ID)
                        .file(new MockMultipartFile("file", "huong-dan-v2.pdf", "application/pdf", new byte[]{1, 2})))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật tài liệu thành công"));

        ArgumentCaptor<MultipartFile> fileCaptor = ArgumentCaptor.forClass(MultipartFile.class);
        ArgumentCaptor<TemplateFileUpdateRequest> requestCaptor = ArgumentCaptor.forClass(TemplateFileUpdateRequest.class);
        verify(templateFileService).update(eq(FILE_ID), fileCaptor.capture(), requestCaptor.capture());
        assertThat(fileCaptor.getValue().getOriginalFilename()).isEqualTo("huong-dan-v2.pdf");
        assertThat(requestCaptor.getValue().getFileName()).isNull();
        assertThat(requestCaptor.getValue().getFileType()).isNull();
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "update", type = Type.BOUNDARY,
            input = "publicId = document \"Mẫu đề cương 2025\"\n" +
                    "file = not provided\n" +
                    "request = {fileName: a name of 256 characters, fileType: not provided}",
            returns = "HTTP 400, code 4000, the document is not changed",
            exception = "Tên tài liệu không được vượt quá 255 ký tự")
    void UTC020_update_fileName256Chars_returnNameTooLong() throws Exception {
        expectError(mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", FILE_ID)
                        .param("fileName", "a".repeat(256))),
                ErrorCode.TEMPLATE_FILE_NAME_TOO_LONG);

        verifyNoInteractions(templateFileService);
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "update", type = Type.ABNORMAL,
            precondition = "The requested document does not exist",
            input = "publicId = non-existent document identifier\n" +
                    "file = not provided\n" +
                    "request = {fileName: \"Mẫu đề cương 2026\", fileType: not provided}",
            returns = "HTTP 404, code 3071",
            exception = "Không tìm thấy tài liệu")
    void UTC021_update_documentNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.TEMPLATE_FILE_NOT_FOUND))
                .given(templateFileService).update(eq(MISSING_ID), isNull(), any(TemplateFileUpdateRequest.class));

        expectError(mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", MISSING_ID)
                        .param("fileName", "Mẫu đề cương 2026")),
                ErrorCode.TEMPLATE_FILE_NOT_FOUND);

        ArgumentCaptor<TemplateFileUpdateRequest> captor = ArgumentCaptor.forClass(TemplateFileUpdateRequest.class);
        verify(templateFileService).update(eq(MISSING_ID), isNull(), captor.capture());
        assertThat(captor.getValue().getFileName()).isEqualTo("Mẫu đề cương 2026");
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "update", type = Type.ABNORMAL,
            input = "publicId = \"abc\"\n" +
                    "file = not provided\n" +
                    "request = {fileName: \"Mẫu đề cương 2026\", fileType: not provided}",
            returns = "HTTP 400, code 1006, the document is not changed",
            exception = "Yêu cầu không hợp lệ")
    void UTC022_update_publicIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", "abc")
                        .param("fileName", "Mẫu đề cương 2026")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(templateFileService);
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "update", type = Type.ABNORMAL,
            precondition = "Document \"Mẫu đề cương 2025\" exists",
            input = "publicId = document \"Mẫu đề cương 2025\"\n" +
                    "file = \"anh.png\"\n" +
                    "request = {fileName: not provided, fileType: not provided}",
            returns = "HTTP 400, code 4000",
            exception = "Định dạng tài liệu không được hỗ trợ (chỉ nhận PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, " +
                    "TXT, ZIP, RAR)")
    void UTC023_update_newFileExtensionNotAllowed_returnExtensionInvalid() throws Exception {
        willThrow(new AppException(ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID))
                .given(templateFileService)
                .update(eq(FILE_ID), any(MultipartFile.class), any(TemplateFileUpdateRequest.class));

        expectError(mockMvc.perform(multipart(HttpMethod.PUT, "/template/{publicId}", FILE_ID)
                        .file(new MockMultipartFile("file", "anh.png", "image/png", new byte[]{1}))),
                ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(templateFileService).update(eq(FILE_ID), captor.capture(), any(TemplateFileUpdateRequest.class));
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("anh.png");
    }

    // ===== delete =====

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC024", method = "delete", type = Type.NORMAL,
            precondition = "Document \"Mẫu đề cương 2025\" exists",
            input = "publicId = document \"Mẫu đề cương 2025\"",
            returns = "HTTP 200, code 1000, message \"Xóa tài liệu thành công\"")
    void UTC024_delete_existingDocument_returnDeleted() throws Exception {
        mockMvc.perform(delete("/template/{publicId}", FILE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xóa tài liệu thành công"));

        verify(templateFileService).delete(eq(FILE_ID));
    }

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC025", method = "delete", type = Type.ABNORMAL,
            precondition = "The requested document does not exist",
            input = "publicId = non-existent document identifier",
            returns = "HTTP 404, code 3071",
            exception = "Không tìm thấy tài liệu")
    void UTC025_delete_documentNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.TEMPLATE_FILE_NOT_FOUND)).given(templateFileService).delete(MISSING_ID);

        expectError(mockMvc.perform(delete("/template/{publicId}", MISSING_ID)), ErrorCode.TEMPLATE_FILE_NOT_FOUND);

        verify(templateFileService).delete(eq(MISSING_ID));
    }

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC026", method = "delete", type = Type.ABNORMAL,
            input = "publicId = \"abc\"",
            returns = "HTTP 400, code 1006, no document is deleted",
            exception = "Yêu cầu không hợp lệ")
    void UTC026_delete_publicIdNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(delete("/template/{publicId}", "abc")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(templateFileService);
    }
}
