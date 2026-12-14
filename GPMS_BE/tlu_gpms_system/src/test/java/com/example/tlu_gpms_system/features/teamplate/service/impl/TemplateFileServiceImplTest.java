package com.example.tlu_gpms_system.features.teamplate.service.impl;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileCreationRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileUpdateRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.response.TemplateFileResponse;
import com.example.tlu_gpms_system.features.teamplate.entity.File;
import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import com.example.tlu_gpms_system.features.teamplate.mapper.TemplateFileMapping;
import com.example.tlu_gpms_system.features.teamplate.repository.FileRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TemplateFileServiceImplTest {

    private static final String FOLDER = "gpms/templates";
    private static final String EXTENSION_INVALID_MESSAGE =
            "Định dạng tài liệu không được hỗ trợ (chỉ nhận PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, ZIP, RAR)";
    private static final Set<FileType> SHARED_TYPES =
            Set.of(FileType.OUTLINE, FileType.FINAL_REPORT, FileType.DEFENSE_PRESENTATION);

    @Mock
    FileRepository fileRepository;
    @Mock
    TemplateFileMapping templateFileMapping;
    @Mock
    CloudinaryFunction cloudinaryFunction;
    @Mock
    AuthenticationService authenticationService;

    @InjectMocks
    TemplateFileServiceImpl templateFileService;

    private final Pageable pageable = PageRequest.of(0, 10);
    private final UUID templateId = UUID.randomUUID();

    // ===== Helper dựng dữ liệu =====

    private Account headOfMajor() {
        return Account.builder().id(1L).firstName("Nguyễn Văn").lastName("An").build();
    }

    private Account oldUploader() {
        return Account.builder().id(2L).firstName("Trần Thị").lastName("Bình").build();
    }

    private MockMultipartFile upload(String originalName) {
        return new MockMultipartFile("file", originalName, "application/octet-stream", "noi dung".getBytes());
    }

    private MockMultipartFile emptyUpload(String originalName) {
        return new MockMultipartFile("file", originalName, "application/octet-stream", new byte[0]);
    }

    private CloudinaryUploadResult uploaded() {
        return new CloudinaryUploadResult("https://res.cloudinary.com/gpms/raw/upload/gpms/templates/new_file",
                "gpms/templates/new_file", 20480L);
    }

    private File templateFile(String name, FileType type) {
        return File.builder()
                .id(5L)
                .publicId(templateId)
                .fileName(name)
                .fileUrl("https://res.cloudinary.com/gpms/raw/upload/gpms/templates/old_file")
                .publicValue("gpms/templates/old_file")
                .fileSize(1024L)
                .fileType(type)
                .uploadedBy(oldUploader())
                .build();
    }

    private TemplateFileResponse responseOf(File file) {
        return TemplateFileResponse.builder()
                .publicId(file.getPublicId())
                .fileName(file.getFileName())
                .fileType(file.getFileType())
                .build();
    }

    private TemplateFileCreationRequest creationRequest(String fileName, FileType type) {
        return TemplateFileCreationRequest.builder().fileName(fileName).fileType(type).build();
    }

    private TemplateFileUpdateRequest updateRequest(String fileName, FileType type) {
        return TemplateFileUpdateRequest.builder().fileName(fileName).fileType(type).build();
    }

    private void loginAsHead(Account account) {
        given(authenticationService.getAccountInfo()).willReturn(account);
    }

    private void sessionExpired() {
        given(authenticationService.getAccountInfo()).willThrow(new AppException(ErrorCode.UNAUTHORIZED));
    }

    private File capturedSaveAndFlush() {
        ArgumentCaptor<File> captor = ArgumentCaptor.forClass(File.class);
        verify(fileRepository).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    private File capturedSave() {
        ArgumentCaptor<File> captor = ArgumentCaptor.forClass(File.class);
        verify(fileRepository).save(captor.capture());
        return captor.getValue();
    }

    private void assertAppException(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }

    // ===== getAll =====

    // getAll(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAll", type = Type.NORMAL,
            precondition = "The system has 1 document \"Mẫu Đề cương tốt nghiệp\" of type Đề cương",
            input = "keyword = \"  Đề cương  \"\n" +
                    "fileType = OUTLINE\n" +
                    "pageable = page 0, size 10",
            returns = "Documents are searched by name \"Đề cương\" (surrounding spaces removed) and type Đề cương. The first page (10 records per page) contains 1 document \"Mẫu Đề cương tốt nghiệp\", total 1 document")
    void UTC001_getAll_keywordAndType_returnMatchedPage() {
        File file = templateFile("Mẫu Đề cương tốt nghiệp", FileType.OUTLINE);
        given(fileRepository.search("Đề cương", FileType.OUTLINE, pageable))
                .willReturn(new PageImpl<>(List.of(file), pageable, 1));
        given(templateFileMapping.toResponse(file)).willReturn(responseOf(file));

        PageResponse<TemplateFileResponse> result = templateFileService.getAll("  Đề cương  ", FileType.OUTLINE, pageable);

        verify(fileRepository).search(eq("Đề cương"), eq(FileType.OUTLINE), eq(pageable));
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getPage()).isEqualTo(0);
        assertThat(result.getSize()).isEqualTo(10);
        assertThat(result.getContent()).extracting(TemplateFileResponse::getFileName)
                .containsExactly("Mẫu Đề cương tốt nghiệp");
    }

    // getAll(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAll", type = Type.BOUNDARY,
            precondition = "The system has 1 document \"Mẫu Slide bảo vệ\" of type Slide bảo vệ",
            input = "keyword = \"   \"\n" +
                    "fileType = null\n" +
                    "pageable = page 0, size 10",
            returns = "No filtering by name (a search box containing only spaces is treated as empty) and no filtering by type. The first page contains 1 document \"Mẫu Slide bảo vệ\"")
    void UTC002_getAll_blankKeyword_noFilter() {
        File file = templateFile("Mẫu Slide bảo vệ", FileType.DEFENSE_PRESENTATION);
        given(fileRepository.search(null, null, pageable)).willReturn(new PageImpl<>(List.of(file), pageable, 1));
        given(templateFileMapping.toResponse(file)).willReturn(responseOf(file));

        PageResponse<TemplateFileResponse> result = templateFileService.getAll("   ", null, pageable);

        verify(fileRepository).search(isNull(), isNull(), eq(pageable));
        assertThat(result.getContent()).extracting(TemplateFileResponse::getFileName)
                .containsExactly("Mẫu Slide bảo vệ");
    }

    // getAll(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAll", type = Type.BOUNDARY,
            precondition = "The system has no documents",
            input = "keyword = null\n" +
                    "fileType = null\n" +
                    "pageable = page 0, size 10",
            returns = "The first page is empty, total 0 documents")
    void UTC003_getAll_noDocument_returnEmptyPage() {
        given(fileRepository.search(null, null, pageable)).willReturn(Page.empty(pageable));

        PageResponse<TemplateFileResponse> result = templateFileService.getAll(null, null, pageable);

        verify(fileRepository).search(isNull(), isNull(), eq(pageable));
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getContent()).isEmpty();
    }

    // ===== getVisibleTemplates =====

    // getVisibleTemplates(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC004", method = "getVisibleTemplates", type = Type.NORMAL,
            precondition = "The system has 1 document \"Mẫu đề cương 2026\" of type Đề cương",
            input = "keyword = \" mẫu đề cương \"\n" +
                    "fileType = null\n" +
                    "pageable = page 0, size 10",
            returns = "Documents are searched by name \"mẫu đề cương\" only among the 3 types visible to students (Đề cương, Báo cáo toàn văn, Slide bảo vệ). The first page contains 1 document \"Mẫu đề cương 2026\"")
    void UTC004_getVisibleTemplates_keyword_searchInSharedTypes() {
        File file = templateFile("Mẫu đề cương 2026", FileType.OUTLINE);
        given(fileRepository.searchInTypes(eq("mẫu đề cương"), isNull(), eq(SHARED_TYPES), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(file), pageable, 1));
        given(templateFileMapping.toResponse(file)).willReturn(responseOf(file));

        PageResponse<TemplateFileResponse> result = templateFileService.getVisibleTemplates(" mẫu đề cương ", null, pageable);

        verify(fileRepository).searchInTypes(eq("mẫu đề cương"), isNull(), eq(SHARED_TYPES), eq(pageable));
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(TemplateFileResponse::getFileName)
                .containsExactly("Mẫu đề cương 2026");
    }

    // getVisibleTemplates(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC005", method = "getVisibleTemplates", type = Type.NORMAL,
            precondition = "The system has 1 document \"Mẫu báo cáo toàn văn\" of type Báo cáo toàn văn",
            input = "keyword = null\n" +
                    "fileType = FINAL_REPORT\n" +
                    "pageable = page 0, size 10",
            returns = "Documents are filtered by type Báo cáo toàn văn, still limited to the 3 types visible to students. The first page contains 1 document \"Mẫu báo cáo toàn văn\"")
    void UTC005_getVisibleTemplates_sharedType_filterByType() {
        File file = templateFile("Mẫu báo cáo toàn văn", FileType.FINAL_REPORT);
        given(fileRepository.searchInTypes(isNull(), eq(FileType.FINAL_REPORT), eq(SHARED_TYPES), eq(pageable)))
                .willReturn(new PageImpl<>(List.of(file), pageable, 1));
        given(templateFileMapping.toResponse(file)).willReturn(responseOf(file));

        PageResponse<TemplateFileResponse> result = templateFileService.getVisibleTemplates(null, FileType.FINAL_REPORT, pageable);

        verify(fileRepository).searchInTypes(isNull(), eq(FileType.FINAL_REPORT), eq(SHARED_TYPES), eq(pageable));
        assertThat(result.getContent()).extracting(TemplateFileResponse::getFileName)
                .containsExactly("Mẫu báo cáo toàn văn");
    }

    // getVisibleTemplates(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC006", method = "getVisibleTemplates", type = Type.ABNORMAL,
            precondition = "Documents of type Phiếu nhận xét / Đánh giá are hidden from students",
            input = "keyword = null\n" +
                    "fileType = REVIEW_FORM\n" +
                    "pageable = page 0, size 10",
            returns = "The first page (10 records per page) is empty, total 0 documents; the document list is not searched at all")
    void UTC006_getVisibleTemplates_hiddenType_returnEmptyWithoutQuery() {
        PageResponse<TemplateFileResponse> result = templateFileService.getVisibleTemplates(null, FileType.REVIEW_FORM, pageable);

        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getPage()).isEqualTo(0);
        assertThat(result.getSize()).isEqualTo(10);
        verifyNoInteractions(fileRepository, templateFileMapping);
    }

    // getVisibleTemplates(String keyword, FileType fileType, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC007", method = "getVisibleTemplates", type = Type.BOUNDARY,
            precondition = "The system has no documents of the types visible to students",
            input = "keyword = \"\"\n" +
                    "fileType = null\n" +
                    "pageable = page 0, size 10",
            returns = "No filtering by name (an empty search box is treated as no keyword), limited to the 3 types visible to students. The first page is empty")
    void UTC007_getVisibleTemplates_emptyKeyword_noNameFilter() {
        given(fileRepository.searchInTypes(isNull(), isNull(), eq(SHARED_TYPES), eq(pageable)))
                .willReturn(Page.empty(pageable));

        PageResponse<TemplateFileResponse> result = templateFileService.getVisibleTemplates("", null, pageable);

        verify(fileRepository).searchInTypes(isNull(), isNull(), eq(SHARED_TYPES), eq(pageable));
        assertThat(result.getContent()).isEmpty();
    }

    // ===== create =====

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC008", method = "create", type = Type.NORMAL,
            precondition = "Head of major Nguyễn Văn An is logged in",
            input = "file = file \"De_cuong_mau.docx\" with content\n" +
                    "request = {fileName: \"  Mẫu đề cương K63  \", fileType: OUTLINE}",
            returns = "The file is uploaded to the cloud folder \"gpms/templates\". A document named \"Mẫu đề cương K63\" of type Đề cương is saved with the uploaded link, file identifier and size, uploaded by Nguyễn Văn An")
    void UTC008_create_validRequest_uploadAndSave() {
        Account head = headOfMajor();
        loginAsHead(head);
        MockMultipartFile file = upload("De_cuong_mau.docx");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());

        templateFileService.create(file, creationRequest("  Mẫu đề cương K63  ", FileType.OUTLINE));

        verify(cloudinaryFunction).uploadFile(eq(file), eq(FOLDER));
        File saved = capturedSaveAndFlush();
        assertThat(saved.getFileName()).isEqualTo("Mẫu đề cương K63");
        assertThat(saved.getFileType()).isEqualTo(FileType.OUTLINE);
        assertThat(saved.getFileUrl()).isEqualTo(uploaded().url());
        assertThat(saved.getPublicValue()).isEqualTo(uploaded().publicId());
        assertThat(saved.getFileSize()).isEqualTo(20480L);
        assertThat(saved.getUploadedBy()).isSameAs(head);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "create", type = Type.NORMAL,
            precondition = "Head of major Nguyễn Văn An is logged in",
            input = "file = file \"De_cuong_mau.docx\" with content\n" +
                    "request = {fileName: null, fileType: OUTLINE}",
            returns = "The document is saved with the original file name \"De_cuong_mau.docx\" as its display name")
    void UTC009_create_noFileName_useOriginalName() {
        loginAsHead(headOfMajor());
        MockMultipartFile file = upload("De_cuong_mau.docx");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());

        templateFileService.create(file, creationRequest(null, FileType.OUTLINE));

        assertThat(capturedSaveAndFlush().getFileName()).isEqualTo("De_cuong_mau.docx");
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "create", type = Type.BOUNDARY,
            precondition = "Head of major Nguyễn Văn An is logged in",
            input = "file = file \"BAOCAO.PDF\" with content (extension in upper case)\n" +
                    "request = {fileName: \"Mẫu báo cáo\", fileType: FINAL_REPORT}",
            returns = "The file is accepted; a document named \"Mẫu báo cáo\" of type Báo cáo toàn văn is saved")
    void UTC010_create_upperCaseExtension_accepted() {
        loginAsHead(headOfMajor());
        MockMultipartFile file = upload("BAOCAO.PDF");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());

        templateFileService.create(file, creationRequest("Mẫu báo cáo", FileType.FINAL_REPORT));

        File saved = capturedSaveAndFlush();
        assertThat(saved.getFileName()).isEqualTo("Mẫu báo cáo");
        assertThat(saved.getFileType()).isEqualTo(FileType.FINAL_REPORT);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "create", type = Type.BOUNDARY,
            precondition = "Head of major Nguyễn Văn An is logged in",
            input = "file = file whose original name is 256 characters long (252 letters \"a\" + \".pdf\")\n" +
                    "request = {fileName: \"   \", fileType: TEMPLATE}",
            returns = "The display name falls back to the original file name, cut to the first 255 characters")
    void UTC011_create_originalName256Chars_truncatedTo255() {
        loginAsHead(headOfMajor());
        String originalName = "a".repeat(252) + ".pdf";
        MockMultipartFile file = upload(originalName);
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());

        templateFileService.create(file, creationRequest("   ", FileType.TEMPLATE));

        String savedName = capturedSaveAndFlush().getFileName();
        assertThat(savedName).hasSize(255);
        assertThat(savedName).isEqualTo(originalName.substring(0, 255));
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "create", type = Type.BOUNDARY,
            precondition = "Head of major Nguyễn Văn An is logged in",
            input = "file = file whose original name is exactly 255 characters long (251 letters \"a\" + \".pdf\")\n" +
                    "request = {fileName: null, fileType: TEMPLATE}",
            returns = "The display name is the full original file name of 255 characters, not cut")
    void UTC012_create_originalName255Chars_keptAsIs() {
        loginAsHead(headOfMajor());
        String originalName = "a".repeat(251) + ".pdf";
        MockMultipartFile file = upload(originalName);
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());

        templateFileService.create(file, creationRequest(null, FileType.TEMPLATE));

        assertThat(capturedSaveAndFlush().getFileName()).hasSize(255).isEqualTo(originalName);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "create", type = Type.ABNORMAL,
            input = "file = file \"De_cuong_mau.docx\" with no content (0 bytes)\n" +
                    "request = {fileName: \"Mẫu đề cương\", fileType: OUTLINE}",
            exception = "Vui lòng chọn tài liệu cần tải lên")
    void UTC013_create_emptyFile_throwAppException() {
        MockMultipartFile file = emptyUpload("De_cuong_mau.docx");

        assertAppException(() -> templateFileService.create(file, creationRequest("Mẫu đề cương", FileType.OUTLINE)),
                ErrorCode.TEMPLATE_FILE_EMPTY);
        verifyNoInteractions(cloudinaryFunction, fileRepository);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "create", type = Type.ABNORMAL,
            input = "file = null (no file selected)\n" +
                    "request = {fileName: \"Mẫu đề cương\", fileType: OUTLINE}",
            exception = "Vui lòng chọn tài liệu cần tải lên")
    void UTC014_create_nullFile_throwAppException() {
        assertAppException(() -> templateFileService.create(null, creationRequest("Mẫu đề cương", FileType.OUTLINE)),
                ErrorCode.TEMPLATE_FILE_EMPTY);
        verifyNoInteractions(cloudinaryFunction, fileRepository);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "create", type = Type.ABNORMAL,
            input = "file = file with content but original name = \"   \"\n" +
                    "request = {fileName: \"Mẫu đề cương\", fileType: OUTLINE}",
            exception = "Vui lòng chọn tài liệu cần tải lên")
    void UTC015_create_blankOriginalName_throwAppException() {
        MockMultipartFile file = upload("   ");

        assertAppException(() -> templateFileService.create(file, creationRequest("Mẫu đề cương", FileType.OUTLINE)),
                ErrorCode.TEMPLATE_FILE_EMPTY);
        verifyNoInteractions(cloudinaryFunction, fileRepository);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "create", type = Type.ABNORMAL,
            input = "file = file \"virus.exe\" with content\n" +
                    "request = {fileName: \"Mẫu đề cương\", fileType: OUTLINE}",
            exception = EXTENSION_INVALID_MESSAGE)
    void UTC016_create_exeExtension_throwAppException() {
        MockMultipartFile file = upload("virus.exe");

        assertAppException(() -> templateFileService.create(file, creationRequest("Mẫu đề cương", FileType.OUTLINE)),
                ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);
        verifyNoInteractions(cloudinaryFunction, fileRepository);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "create", type = Type.ABNORMAL,
            input = "file = file \"readme\" with content (no extension)\n" +
                    "request = {fileName: \"Hướng dẫn\", fileType: TEMPLATE}",
            exception = EXTENSION_INVALID_MESSAGE)
    void UTC017_create_noExtension_throwAppException() {
        MockMultipartFile file = upload("readme");

        assertAppException(() -> templateFileService.create(file, creationRequest("Hướng dẫn", FileType.TEMPLATE)),
                ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);
        verifyNoInteractions(cloudinaryFunction, fileRepository);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "create", type = Type.ABNORMAL,
            input = "file = file \".pdf\" with content (only an extension, no name)\n" +
                    "request = {fileName: \"Mẫu báo cáo\", fileType: FINAL_REPORT}",
            exception = EXTENSION_INVALID_MESSAGE)
    void UTC018_create_onlyExtensionName_throwAppException() {
        MockMultipartFile file = upload(".pdf");

        assertAppException(() -> templateFileService.create(file, creationRequest("Mẫu báo cáo", FileType.FINAL_REPORT)),
                ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);
        verifyNoInteractions(cloudinaryFunction, fileRepository);
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "create", type = Type.ABNORMAL,
            precondition = "Head of major Nguyễn Văn An is logged in; the cloud storage service fails to receive the file",
            input = "file = file \"De_cuong_mau.docx\" with content\n" +
                    "request = {fileName: \"Mẫu đề cương\", fileType: OUTLINE}",
            exception = "Lưu thất bại")
    void UTC019_create_uploadFail_throwAppException() {
        loginAsHead(headOfMajor());
        MockMultipartFile file = upload("De_cuong_mau.docx");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willThrow(new AppException(ErrorCode.CLOUDINARY_SERVICE_FAIL));

        assertAppException(() -> templateFileService.create(file, creationRequest("Mẫu đề cương", FileType.OUTLINE)),
                ErrorCode.CLOUDINARY_SERVICE_FAIL);
        verify(fileRepository, never()).saveAndFlush(any());
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "create", type = Type.ABNORMAL,
            precondition = "Head of major Nguyễn Văn An is logged in; the file is uploaded successfully but saving the document to the database fails",
            input = "file = file \"De_cuong_mau.docx\" with content\n" +
                    "request = {fileName: \"Mẫu đề cương\", fileType: OUTLINE}",
            returns = "The file just uploaded is removed from cloud storage (no leftover file) and the database save error is passed on to the caller")
    void UTC020_create_saveFail_deleteUploadedAndRethrow() {
        loginAsHead(headOfMajor());
        MockMultipartFile file = upload("De_cuong_mau.docx");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());
        DataIntegrityViolationException dbError = new DataIntegrityViolationException("Lỗi lưu DB");
        given(fileRepository.saveAndFlush(any(File.class))).willThrow(dbError);

        assertThatThrownBy(() -> templateFileService.create(file, creationRequest("Mẫu đề cương", FileType.OUTLINE)))
                .isSameAs(dbError);
        verify(cloudinaryFunction).deleteFile(eq("gpms/templates/new_file"));
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "create", type = Type.ABNORMAL,
            precondition = "Head of major Nguyễn Văn An is logged in; saving the document to the database fails and removing the uploaded file from cloud storage also fails",
            input = "file = file \"De_cuong_mau.docx\" with content\n" +
                    "request = {fileName: \"Mẫu đề cương\", fileType: OUTLINE}",
            returns = "Removing the uploaded file is attempted; the original database save error (not the cleanup error) is passed on to the caller")
    void UTC021_create_saveAndCleanupFail_rethrowOriginalError() {
        loginAsHead(headOfMajor());
        MockMultipartFile file = upload("De_cuong_mau.docx");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());
        DataIntegrityViolationException dbError = new DataIntegrityViolationException("Lỗi lưu DB");
        given(fileRepository.saveAndFlush(any(File.class))).willThrow(dbError);
        given(cloudinaryFunction.deleteFile(anyString())).willThrow(new RuntimeException("Cloudinary lỗi"));

        assertThatThrownBy(() -> templateFileService.create(file, creationRequest("Mẫu đề cương", FileType.OUTLINE)))
                .isSameAs(dbError);
        verify(cloudinaryFunction).deleteFile(eq("gpms/templates/new_file"));
    }

    // create(MultipartFile file, TemplateFileCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "create", type = Type.ABNORMAL,
            precondition = "The user's login session has expired",
            input = "file = file \"De_cuong_mau.docx\" with content\n" +
                    "request = {fileName: \"Mẫu đề cương\", fileType: OUTLINE}",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC022_create_sessionExpired_throwAppException() {
        sessionExpired();
        MockMultipartFile file = upload("De_cuong_mau.docx");

        assertAppException(() -> templateFileService.create(file, creationRequest("Mẫu đề cương", FileType.OUTLINE)),
                ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(cloudinaryFunction, fileRepository);
    }

    // ===== update =====

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "update", type = Type.NORMAL,
            precondition = "Document \"Mẫu đề cương cũ\" of type Đề cương exists",
            input = "publicId = document \"Mẫu đề cương cũ\"\n" +
                    "file = null (no new file)\n" +
                    "request = {fileName: \"  Mẫu báo cáo 2026 \", fileType: FINAL_REPORT}",
            returns = "The document is renamed to \"Mẫu báo cáo 2026\" and its type changed to Báo cáo toàn văn; its link, file identifier, size and uploader stay unchanged; nothing is uploaded")
    void UTC023_update_renameAndRetype_saveWithoutUpload() {
        File entity = templateFile("Mẫu đề cương cũ", FileType.OUTLINE);
        Account uploader = entity.getUploadedBy();
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.of(entity));

        templateFileService.update(templateId, null, updateRequest("  Mẫu báo cáo 2026 ", FileType.FINAL_REPORT));

        File saved = capturedSave();
        assertThat(saved.getFileName()).isEqualTo("Mẫu báo cáo 2026");
        assertThat(saved.getFileType()).isEqualTo(FileType.FINAL_REPORT);
        assertThat(saved.getFileUrl()).isEqualTo("https://res.cloudinary.com/gpms/raw/upload/gpms/templates/old_file");
        assertThat(saved.getPublicValue()).isEqualTo("gpms/templates/old_file");
        assertThat(saved.getFileSize()).isEqualTo(1024L);
        assertThat(saved.getUploadedBy()).isSameAs(uploader);
        verifyNoInteractions(cloudinaryFunction, authenticationService);
        verify(fileRepository, never()).saveAndFlush(any());
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "update", type = Type.NORMAL,
            precondition = "Document \"Mẫu đề cương cũ\" of type Đề cương exists, uploaded by Trần Thị Bình; head of major Nguyễn Văn An is logged in",
            input = "publicId = document \"Mẫu đề cương cũ\"\n" +
                    "file = new file \"Bao_cao_moi.pdf\" with content\n" +
                    "request = {fileName: \"Báo cáo mẫu\", fileType: null}",
            returns = "The new file is uploaded to the cloud folder \"gpms/templates\". The document is renamed to \"Báo cáo mẫu\", keeps type Đề cương, gets the new link, file identifier and size, and the uploader becomes Nguyễn Văn An. The old file on cloud storage is not removed")
    void UTC024_update_replaceFileWithName_uploadAndSave() {
        File entity = templateFile("Mẫu đề cương cũ", FileType.OUTLINE);
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.of(entity));
        MockMultipartFile file = upload("Bao_cao_moi.pdf");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());
        Account head = headOfMajor();
        loginAsHead(head);

        templateFileService.update(templateId, file, updateRequest("Báo cáo mẫu", null));

        verify(cloudinaryFunction).uploadFile(eq(file), eq(FOLDER));
        File saved = capturedSaveAndFlush();
        assertThat(saved.getFileName()).isEqualTo("Báo cáo mẫu");
        assertThat(saved.getFileType()).isEqualTo(FileType.OUTLINE);
        assertThat(saved.getFileUrl()).isEqualTo(uploaded().url());
        assertThat(saved.getPublicValue()).isEqualTo("gpms/templates/new_file");
        assertThat(saved.getFileSize()).isEqualTo(20480L);
        assertThat(saved.getUploadedBy()).isSameAs(head);
        verify(cloudinaryFunction, never()).deleteFile(anyString());
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "update", type = Type.NORMAL,
            precondition = "Document \"Mẫu đề cương cũ\" exists; head of major Nguyễn Văn An is logged in",
            input = "publicId = document \"Mẫu đề cương cũ\"\n" +
                    "file = new file \"Bao_cao_moi.pdf\" with content\n" +
                    "request = null",
            returns = "The document's name becomes the new file's name \"Bao_cao_moi.pdf\" and it gets the new link")
    void UTC025_update_replaceFileWithoutName_useNewFileName() {
        File entity = templateFile("Mẫu đề cương cũ", FileType.OUTLINE);
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.of(entity));
        MockMultipartFile file = upload("Bao_cao_moi.pdf");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());
        loginAsHead(headOfMajor());

        templateFileService.update(templateId, file, null);

        File saved = capturedSaveAndFlush();
        assertThat(saved.getFileName()).isEqualTo("Bao_cao_moi.pdf");
        assertThat(saved.getFileUrl()).isEqualTo(uploaded().url());
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "update", type = Type.BOUNDARY,
            precondition = "Document \"Mẫu đề cương cũ\" of type Đề cương exists",
            input = "publicId = document \"Mẫu đề cương cũ\"\n" +
                    "file = null (no new file)\n" +
                    "request = null",
            returns = "The document is saved with all information unchanged (name \"Mẫu đề cương cũ\", type Đề cương, same link); nothing is uploaded")
    void UTC026_update_nothingChanged_saveUnchanged() {
        File entity = templateFile("Mẫu đề cương cũ", FileType.OUTLINE);
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.of(entity));

        templateFileService.update(templateId, null, null);

        File saved = capturedSave();
        assertThat(saved.getFileName()).isEqualTo("Mẫu đề cương cũ");
        assertThat(saved.getFileType()).isEqualTo(FileType.OUTLINE);
        assertThat(saved.getFileUrl()).isEqualTo("https://res.cloudinary.com/gpms/raw/upload/gpms/templates/old_file");
        verifyNoInteractions(cloudinaryFunction, authenticationService);
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "update", type = Type.BOUNDARY,
            precondition = "Document \"Mẫu đề cương cũ\" of type Đề cương exists",
            input = "publicId = document \"Mẫu đề cương cũ\"\n" +
                    "file = file \"Bao_cao_moi.pdf\" with no content (0 bytes)\n" +
                    "request = {fileName: \"   \", fileType: null}",
            returns = "The empty file is treated as no new file: the document keeps name \"Mẫu đề cương cũ\", type Đề cương and its old link; nothing is uploaded")
    void UTC027_update_emptyFileBlankName_keepOldInfo() {
        File entity = templateFile("Mẫu đề cương cũ", FileType.OUTLINE);
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.of(entity));

        templateFileService.update(templateId, emptyUpload("Bao_cao_moi.pdf"), updateRequest("   ", null));

        File saved = capturedSave();
        assertThat(saved.getFileName()).isEqualTo("Mẫu đề cương cũ");
        assertThat(saved.getFileType()).isEqualTo(FileType.OUTLINE);
        assertThat(saved.getFileUrl()).isEqualTo("https://res.cloudinary.com/gpms/raw/upload/gpms/templates/old_file");
        verifyNoInteractions(cloudinaryFunction);
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "update", type = Type.ABNORMAL,
            precondition = "No document matches the given identifier",
            input = "publicId = non-existent document identifier\n" +
                    "file = null (no new file)\n" +
                    "request = {fileName: \"Mẫu báo cáo 2026\", fileType: FINAL_REPORT}",
            exception = "Không tìm thấy tài liệu")
    void UTC028_update_notFound_throwAppException() {
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.empty());

        assertAppException(() -> templateFileService.update(templateId, null,
                updateRequest("Mẫu báo cáo 2026", FileType.FINAL_REPORT)), ErrorCode.TEMPLATE_FILE_NOT_FOUND);
        verify(fileRepository, never()).save(any());
        verifyNoInteractions(cloudinaryFunction);
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "update", type = Type.ABNORMAL,
            precondition = "Document \"Mẫu đề cương cũ\" exists",
            input = "publicId = document \"Mẫu đề cương cũ\"\n" +
                    "file = new file \"virus.exe\" with content\n" +
                    "request = {fileName: \"Mẫu mới\", fileType: null}",
            exception = EXTENSION_INVALID_MESSAGE)
    void UTC029_update_invalidExtension_throwAppException() {
        File entity = templateFile("Mẫu đề cương cũ", FileType.OUTLINE);
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.of(entity));

        assertAppException(() -> templateFileService.update(templateId, upload("virus.exe"),
                updateRequest("Mẫu mới", null)), ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);
        verify(fileRepository, never()).save(any());
        verify(fileRepository, never()).saveAndFlush(any());
        verifyNoInteractions(cloudinaryFunction);
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "update", type = Type.ABNORMAL,
            precondition = "Document \"Mẫu đề cương cũ\" exists; head of major Nguyễn Văn An is logged in; the new file is uploaded successfully but saving to the database fails",
            input = "publicId = document \"Mẫu đề cương cũ\"\n" +
                    "file = new file \"Bao_cao_moi.pdf\" with content\n" +
                    "request = {fileName: \"Báo cáo mẫu\", fileType: null}",
            returns = "The new file just uploaded is removed from cloud storage (no leftover file) and the database save error is passed on to the caller")
    void UTC030_update_saveFail_deleteNewUploadAndRethrow() {
        File entity = templateFile("Mẫu đề cương cũ", FileType.OUTLINE);
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.of(entity));
        MockMultipartFile file = upload("Bao_cao_moi.pdf");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());
        loginAsHead(headOfMajor());
        DataIntegrityViolationException dbError = new DataIntegrityViolationException("Lỗi lưu DB");
        given(fileRepository.saveAndFlush(any(File.class))).willThrow(dbError);

        assertThatThrownBy(() -> templateFileService.update(templateId, file, updateRequest("Báo cáo mẫu", null)))
                .isSameAs(dbError);
        verify(cloudinaryFunction).deleteFile(eq("gpms/templates/new_file"));
        verify(cloudinaryFunction, never()).deleteFile(eq("gpms/templates/old_file"));
    }

    // update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "update", type = Type.ABNORMAL,
            precondition = "Document \"Mẫu đề cương cũ\" exists; the user's login session has expired",
            input = "publicId = document \"Mẫu đề cương cũ\"\n" +
                    "file = new file \"Bao_cao_moi.pdf\" with content\n" +
                    "request = {fileName: \"Báo cáo mẫu\", fileType: null}",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC031_update_sessionExpired_throwAppException() {
        File entity = templateFile("Mẫu đề cương cũ", FileType.OUTLINE);
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.of(entity));
        MockMultipartFile file = upload("Bao_cao_moi.pdf");
        given(cloudinaryFunction.uploadFile(file, FOLDER)).willReturn(uploaded());
        sessionExpired();

        assertAppException(() -> templateFileService.update(templateId, file, updateRequest("Báo cáo mẫu", null)),
                ErrorCode.UNAUTHORIZED);
        verify(fileRepository, never()).saveAndFlush(any());
    }

    // ===== delete =====

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC032", method = "delete", type = Type.NORMAL,
            precondition = "Document \"Mẫu đề cương cũ\" exists",
            input = "publicId = document \"Mẫu đề cương cũ\"",
            returns = "The document \"Mẫu đề cương cũ\" is removed from the system; its file on cloud storage is kept")
    void UTC032_delete_existing_deleteRecordOnly() {
        File entity = templateFile("Mẫu đề cương cũ", FileType.OUTLINE);
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.of(entity));

        templateFileService.delete(templateId);

        verify(fileRepository).findByPublicId(eq(templateId));
        verify(fileRepository).delete(entity);
        verifyNoInteractions(cloudinaryFunction);
    }

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC033", method = "delete", type = Type.ABNORMAL,
            precondition = "No document matches the given identifier",
            input = "publicId = non-existent document identifier",
            exception = "Không tìm thấy tài liệu")
    void UTC033_delete_notFound_throwAppException() {
        given(fileRepository.findByPublicId(templateId)).willReturn(Optional.empty());

        assertAppException(() -> templateFileService.delete(templateId), ErrorCode.TEMPLATE_FILE_NOT_FOUND);
        verify(fileRepository, never()).delete(any(File.class));
    }
}
