package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseRevisionReviewRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilRevisionItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseRevisionResponse;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import com.example.tlu_gpms_system.features.defense.service.DefenseRevisionService;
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
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseRevisionControllerTest {

    // Yêu cầu chỉnh sửa sau bảo vệ của sinh viên Nguyễn Văn An, hội đồng HD01
    private static final UUID REVISION_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-999999999901");
    private static final UUID COUNCIL_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-999999999902");

    private static final String STUDENT_NAME = "Nguyễn Văn An";
    private static final String COUNCIL_CODE = "HD01";
    private static final String REQUIREMENT = "Bổ sung chương kiểm thử";
    private static final String STUDENT_NOTE = "Đã bổ sung chương 5";
    private static final String RETURN_NOTE = "Chương kiểm thử còn thiếu số liệu";

    private static final String REVISION_URL = "/defense-revision/" + REVISION_ID;
    private static final String SUBMIT_URL = REVISION_URL + "/submission";
    private static final String REVIEW_URL = REVISION_URL + "/review";

    private static final String MSG_SUBMIT = "Nộp báo cáo sau bảo vệ thành công";
    private static final String MSG_APPROVE = "Duyệt bản sửa báo cáo thành công";
    private static final String MSG_RETURN = "Trả lại bản sửa báo cáo thành công";

    private static final String DOCX_TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    @Mock
    DefenseRevisionService defenseRevisionService;

    @InjectMocks
    DefenseRevisionController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private MockMultipartFile reportFile() {
        return new MockMultipartFile("revisedReportFile", "bao_cao_sua.pdf", MediaType.APPLICATION_PDF_VALUE,
                "noi dung bao cao".getBytes(StandardCharsets.UTF_8));
    }

    private MockMultipartFile explanationFile() {
        return new MockMultipartFile("explanationFile", "giai_trinh.docx", DOCX_TYPE,
                "noi dung giai trinh".getBytes(StandardCharsets.UTF_8));
    }

    private DefenseRevisionResponse revision(RevisionStatus status) {
        return DefenseRevisionResponse.builder()
                .revisionPublicId(REVISION_ID).councilCode(COUNCIL_CODE).studentName(STUDENT_NAME)
                .requirement(REQUIREMENT).status(status).build();
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private ResultActions review(String body) throws Exception {
        return mockMvc.perform(patch(REVIEW_URL).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private DefenseRevisionReviewRequest capturedReview() {
        ArgumentCaptor<DefenseRevisionReviewRequest> captor = ArgumentCaptor.forClass(DefenseRevisionReviewRequest.class);
        verify(defenseRevisionService).reviewRevision(eq(REVISION_ID), captor.capture());
        return captor.getValue();
    }

    // ===== getMyRevision =====

    // getMyRevision(String semesterId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getMyRevision", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An must revise the report after the defense in semester 12",
            input = "semesterId = \"12\"",
            returns = "HTTP 200, code 1000, returns the revision request \"Bổ sung chương kiểm thử\" waiting for submission")
    void UTC001_getMyRevision_hasRequest_returnRevision() throws Exception {
        given(defenseRevisionService.getMyRevision("12")).willReturn(revision(RevisionStatus.REQUIRED));

        mockMvc.perform(get("/defense-revision/my").param("semesterId", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.requirement").value(REQUIREMENT))
                .andExpect(jsonPath("$.data.status").value("REQUIRED"));

        verify(defenseRevisionService).getMyRevision(eq("12"));
    }

    // getMyRevision(String semesterId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getMyRevision", type = Type.BOUNDARY,
            precondition = "Student Nguyễn Văn An has no revision request",
            input = "semesterId = null",
            returns = "HTTP 200, code 1000, no data is returned")
    void UTC002_getMyRevision_noRequest_returnNoData() throws Exception {
        given(defenseRevisionService.getMyRevision(isNull())).willReturn(null);

        mockMvc.perform(get("/defense-revision/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(defenseRevisionService).getMyRevision(isNull());
    }

    // getMyRevision(String semesterId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getMyRevision", type = Type.ABNORMAL,
            precondition = "No semester in the system has number 999",
            input = "semesterId = \"999\"",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC003_getMyRevision_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND)).given(defenseRevisionService).getMyRevision("999");

        expectError(mockMvc.perform(get("/defense-revision/my").param("semesterId", "999")), ErrorCode.SEMESTER_NOT_FOUND);

        verify(defenseRevisionService).getMyRevision(eq("999"));
    }

    // ===== submitRevision =====

    // submitRevision(UUID revisionPublicId, MultipartFile revisedReportFile, MultipartFile explanationFile, String studentNote)
    @Test
    @UnitTestCase(id = "UTC004", method = "submitRevision", type = Type.NORMAL,
            precondition = "The revision request of Nguyễn Văn An is waiting for submission and still within the deadline",
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "revisedReportFile = \"bao_cao_sua.pdf\"\n" +
                    "explanationFile = \"giai_trinh.docx\"\n" +
                    "studentNote = \"Đã bổ sung chương 5\"",
            returns = "HTTP 200, code 1000, message \"Nộp báo cáo sau bảo vệ thành công\"")
    void UTC004_submit_bothFiles_returnSuccess() throws Exception {
        mockMvc.perform(multipart(SUBMIT_URL)
                        .file(reportFile())
                        .file(explanationFile())
                        .param("studentNote", STUDENT_NOTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SUBMIT));

        ArgumentCaptor<MultipartFile> report = ArgumentCaptor.forClass(MultipartFile.class);
        ArgumentCaptor<MultipartFile> explanation = ArgumentCaptor.forClass(MultipartFile.class);
        verify(defenseRevisionService).submitRevision(eq(REVISION_ID), report.capture(), explanation.capture(), eq(STUDENT_NOTE));
        assertThat(report.getValue().getOriginalFilename()).isEqualTo("bao_cao_sua.pdf");
        assertThat(explanation.getValue().getOriginalFilename()).isEqualTo("giai_trinh.docx");
    }

    // submitRevision(UUID revisionPublicId, MultipartFile revisedReportFile, MultipartFile explanationFile, String studentNote)
    @Test
    @UnitTestCase(id = "UTC005", method = "submitRevision", type = Type.BOUNDARY,
            precondition = "The revision request of Nguyễn Văn An is waiting for submission and still within the deadline",
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "revisedReportFile = \"bao_cao_sua.pdf\"\n" +
                    "explanationFile = not sent\n" +
                    "studentNote = null",
            returns = "HTTP 200, code 1000, message \"Nộp báo cáo sau bảo vệ thành công\" with only the revised report")
    void UTC005_submit_onlyReport_returnSuccess() throws Exception {
        mockMvc.perform(multipart(SUBMIT_URL).file(reportFile()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SUBMIT));

        ArgumentCaptor<MultipartFile> report = ArgumentCaptor.forClass(MultipartFile.class);
        verify(defenseRevisionService).submitRevision(eq(REVISION_ID), report.capture(), isNull(), isNull());
        assertThat(report.getValue().getOriginalFilename()).isEqualTo("bao_cao_sua.pdf");
    }

    // submitRevision(UUID revisionPublicId, MultipartFile revisedReportFile, MultipartFile explanationFile, String studentNote)
    @Test
    @UnitTestCase(id = "UTC006", method = "submitRevision", type = Type.ABNORMAL,
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "revisedReportFile = not sent\n" +
                    "explanationFile = \"giai_trinh.docx\"\n" +
                    "studentNote = null",
            exception = "File import không được để trống")
    void UTC006_submit_reportMissing_returnFileEmpty() throws Exception {
        expectError(mockMvc.perform(multipart(SUBMIT_URL).file(explanationFile())), ErrorCode.FILE_EMPTY);

        verifyNoInteractions(defenseRevisionService);
    }

    // submitRevision(UUID revisionPublicId, MultipartFile revisedReportFile, MultipartFile explanationFile, String studentNote)
    @Test
    @UnitTestCase(id = "UTC007", method = "submitRevision", type = Type.ABNORMAL,
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "revisedReportFile = \"bao_cao_sua.txt\"\n" +
                    "explanationFile = not sent\n" +
                    "studentNote = null",
            exception = "File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf")
    void UTC007_submit_txtFile_returnInvalidFormat() throws Exception {
        MockMultipartFile txt = new MockMultipartFile("revisedReportFile", "bao_cao_sua.txt", MediaType.TEXT_PLAIN_VALUE,
                "noi dung".getBytes(StandardCharsets.UTF_8));
        willThrow(new AppException(ErrorCode.REPORT_FILE_INVALID_FORMAT))
                .given(defenseRevisionService).submitRevision(eq(REVISION_ID), any(MultipartFile.class), isNull(), isNull());

        expectError(mockMvc.perform(multipart(SUBMIT_URL).file(txt)), ErrorCode.REPORT_FILE_INVALID_FORMAT);

        ArgumentCaptor<MultipartFile> report = ArgumentCaptor.forClass(MultipartFile.class);
        verify(defenseRevisionService).submitRevision(eq(REVISION_ID), report.capture(), isNull(), isNull());
        assertThat(report.getValue().getOriginalFilename()).isEqualTo("bao_cao_sua.txt");
    }

    // submitRevision(UUID revisionPublicId, MultipartFile revisedReportFile, MultipartFile explanationFile, String studentNote)
    @Test
    @UnitTestCase(id = "UTC008", method = "submitRevision", type = Type.ABNORMAL,
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "revisedReportFile = \"bao_cao_sua.pdf\" of 10MB\n" +
                    "explanationFile = not sent\n" +
                    "studentNote = null",
            exception = "File tải lên phải nhỏ hơn 10MB")
    void UTC008_submit_fileTooLarge_returnError() throws Exception {
        MockMultipartFile large = new MockMultipartFile("revisedReportFile", "bao_cao_sua.pdf", MediaType.APPLICATION_PDF_VALUE,
                new byte[10 * 1024 * 1024]);
        willThrow(new AppException(ErrorCode.REPORT_FILE_TOO_LARGE))
                .given(defenseRevisionService).submitRevision(eq(REVISION_ID), any(MultipartFile.class), isNull(), isNull());

        expectError(mockMvc.perform(multipart(SUBMIT_URL).file(large)), ErrorCode.REPORT_FILE_TOO_LARGE);

        ArgumentCaptor<MultipartFile> report = ArgumentCaptor.forClass(MultipartFile.class);
        verify(defenseRevisionService).submitRevision(eq(REVISION_ID), report.capture(), isNull(), isNull());
        assertThat(report.getValue().getSize()).isEqualTo(10L * 1024 * 1024);
    }

    // submitRevision(UUID revisionPublicId, MultipartFile revisedReportFile, MultipartFile explanationFile, String studentNote)
    @Test
    @UnitTestCase(id = "UTC009", method = "submitRevision", type = Type.ABNORMAL,
            precondition = "The revision of Nguyễn Văn An has already been approved",
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "revisedReportFile = \"bao_cao_sua.pdf\"\n" +
                    "explanationFile = not sent\n" +
                    "studentNote = null",
            exception = "Chỉ được nộp bản sửa khi yêu cầu đang ở trạng thái Chờ nộp hoặc Bị trả lại")
    void UTC009_submit_alreadyApproved_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_REVISION_SUBMIT_NOT_ALLOWED))
                .given(defenseRevisionService).submitRevision(eq(REVISION_ID), any(MultipartFile.class), isNull(), isNull());

        expectError(mockMvc.perform(multipart(SUBMIT_URL).file(reportFile())), ErrorCode.DEFENSE_REVISION_SUBMIT_NOT_ALLOWED);

        ArgumentCaptor<MultipartFile> report = ArgumentCaptor.forClass(MultipartFile.class);
        verify(defenseRevisionService).submitRevision(eq(REVISION_ID), report.capture(), isNull(), isNull());
        assertThat(report.getValue().getOriginalFilename()).isEqualTo("bao_cao_sua.pdf");
    }

    // submitRevision(UUID revisionPublicId, MultipartFile revisedReportFile, MultipartFile explanationFile, String studentNote)
    @Test
    @UnitTestCase(id = "UTC010", method = "submitRevision", type = Type.ABNORMAL,
            input = "revisionPublicId = \"abc\"\n" +
                    "revisedReportFile = \"bao_cao_sua.pdf\"\n" +
                    "explanationFile = not sent\n" +
                    "studentNote = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC010_submit_idNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(multipart("/defense-revision/abc/submission").file(reportFile())),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseRevisionService);
    }

    // ===== getCouncilRevisions =====

    // getCouncilRevisions(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "getCouncilRevisions", type = Type.NORMAL,
            precondition = "Council HD01 has 2 students, including Nguyễn Văn An",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, returns the revision rows of 2 students")
    void UTC011_getCouncilRevisions_twoStudents_returnList() throws Exception {
        given(defenseRevisionService.getCouncilRevisions(COUNCIL_ID)).willReturn(List.of(
                CouncilRevisionItemResponse.builder().studentName(STUDENT_NAME).revisionStatus(RevisionStatus.SUBMITTED).build(),
                CouncilRevisionItemResponse.builder().studentName("Lê Thị Bình").revisionRequired(false).build()));

        mockMvc.perform(get("/defense-council/" + COUNCIL_ID + "/defense-revision"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME));

        verify(defenseRevisionService).getCouncilRevisions(eq(COUNCIL_ID));
    }

    // getCouncilRevisions(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC012", method = "getCouncilRevisions", type = Type.BOUNDARY,
            precondition = "Council HD01 has no student yet",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC012_getCouncilRevisions_noStudent_returnEmptyList() throws Exception {
        given(defenseRevisionService.getCouncilRevisions(COUNCIL_ID)).willReturn(List.of());

        mockMvc.perform(get("/defense-council/" + COUNCIL_ID + "/defense-revision"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(defenseRevisionService).getCouncilRevisions(eq(COUNCIL_ID));
    }

    // getCouncilRevisions(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC013", method = "getCouncilRevisions", type = Type.ABNORMAL,
            precondition = "No council in the system has the requested identifier",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC013_getCouncilRevisions_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_FOUND)).given(defenseRevisionService).getCouncilRevisions(COUNCIL_ID);

        expectError(mockMvc.perform(get("/defense-council/" + COUNCIL_ID + "/defense-revision")), ErrorCode.COUNCIL_NOT_FOUND);

        verify(defenseRevisionService).getCouncilRevisions(eq(COUNCIL_ID));
    }

    // ===== getRevisionDetail =====

    // getRevisionDetail(UUID revisionPublicId)
    @Test
    @UnitTestCase(id = "UTC014", method = "getRevisionDetail", type = Type.NORMAL,
            precondition = "Nguyễn Văn An has submitted the revised report",
            input = "revisionPublicId = revision request of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, returns the revision of \"Nguyễn Văn An\" waiting for review")
    void UTC014_getRevisionDetail_submitted_returnDetail() throws Exception {
        given(defenseRevisionService.getRevisionDetail(REVISION_ID)).willReturn(revision(RevisionStatus.SUBMITTED));

        mockMvc.perform(get(REVISION_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"));

        verify(defenseRevisionService).getRevisionDetail(eq(REVISION_ID));
    }

    // getRevisionDetail(UUID revisionPublicId)
    @Test
    @UnitTestCase(id = "UTC015", method = "getRevisionDetail", type = Type.ABNORMAL,
            precondition = "No revision request in the system has the requested identifier",
            input = "revisionPublicId = non-existent revision identifier",
            exception = "Không tìm thấy yêu cầu chỉnh sửa báo cáo sau bảo vệ")
    void UTC015_getRevisionDetail_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_REVISION_NOT_FOUND)).given(defenseRevisionService).getRevisionDetail(REVISION_ID);

        expectError(mockMvc.perform(get(REVISION_URL)), ErrorCode.DEFENSE_REVISION_NOT_FOUND);

        verify(defenseRevisionService).getRevisionDetail(eq(REVISION_ID));
    }

    // getRevisionDetail(UUID revisionPublicId)
    @Test
    @UnitTestCase(id = "UTC016", method = "getRevisionDetail", type = Type.ABNORMAL,
            precondition = "The current user is neither the student nor a member of council HD01",
            input = "revisionPublicId = revision request of Nguyễn Văn An",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC016_getRevisionDetail_noPermission_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.FORBIDDEN)).given(defenseRevisionService).getRevisionDetail(REVISION_ID);

        expectError(mockMvc.perform(get(REVISION_URL)), ErrorCode.FORBIDDEN);

        verify(defenseRevisionService).getRevisionDetail(eq(REVISION_ID));
    }

    // ===== reviewRevision =====

    // reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "reviewRevision", type = Type.NORMAL,
            precondition = "The revision of Nguyễn Văn An is waiting for review",
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "request = {decision: APPROVED, reviewNote: null}",
            returns = "HTTP 200, code 1000, message \"Duyệt bản sửa báo cáo thành công\"")
    void UTC017_review_approved_returnApproveMessage() throws Exception {
        review("{\"decision\": \"APPROVED\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_APPROVE));

        DefenseRevisionReviewRequest request = capturedReview();
        assertThat(request.getDecision()).isEqualTo(RevisionStatus.APPROVED);
        assertThat(request.getReviewNote()).isNull();
    }

    // reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "reviewRevision", type = Type.NORMAL,
            precondition = "The revision of Nguyễn Văn An is waiting for review",
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "request = {decision: RETURNED, reviewNote: \"Chương kiểm thử còn thiếu số liệu\"}",
            returns = "HTTP 200, code 1000, message \"Trả lại bản sửa báo cáo thành công\"")
    void UTC018_review_returned_returnReturnMessage() throws Exception {
        review("{\"decision\": \"RETURNED\", \"reviewNote\": \"" + RETURN_NOTE + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_RETURN));

        DefenseRevisionReviewRequest request = capturedReview();
        assertThat(request.getDecision()).isEqualTo(RevisionStatus.RETURNED);
        assertThat(request.getReviewNote()).isEqualTo(RETURN_NOTE);
    }

    // reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "reviewRevision", type = Type.ABNORMAL,
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "request = {decision: null, reviewNote: null}",
            exception = "Kết quả duyệt chỉ được là Duyệt (APPROVED) hoặc Trả lại (RETURNED)")
    void UTC019_review_decisionMissing_returnValidationError() throws Exception {
        expectError(review("{}"), ErrorCode.DEFENSE_REVISION_DECISION_INVALID);

        verifyNoInteractions(defenseRevisionService);
    }

    // reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "reviewRevision", type = Type.ABNORMAL,
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "request = {decision: \"ABC\", reviewNote: null}",
            exception = "Yêu cầu không hợp lệ")
    void UTC020_review_unknownDecision_returnInvalidRequest() throws Exception {
        expectError(review("{\"decision\": \"ABC\"}"), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseRevisionService);
    }

    // reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "reviewRevision", type = Type.ABNORMAL,
            precondition = "The revision of Nguyễn Văn An is waiting for review",
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "request = {decision: SUBMITTED, reviewNote: null}",
            exception = "Kết quả duyệt chỉ được là Duyệt (APPROVED) hoặc Trả lại (RETURNED)")
    void UTC021_review_decisionSubmitted_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_REVISION_DECISION_INVALID))
                .given(defenseRevisionService).reviewRevision(eq(REVISION_ID), any(DefenseRevisionReviewRequest.class));

        expectError(review("{\"decision\": \"SUBMITTED\"}"), ErrorCode.DEFENSE_REVISION_DECISION_INVALID);

        assertThat(capturedReview().getDecision()).isEqualTo(RevisionStatus.SUBMITTED);
    }

    // reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "reviewRevision", type = Type.ABNORMAL,
            precondition = "The revision of Nguyễn Văn An is waiting for review",
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "request = {decision: RETURNED, reviewNote: null}",
            exception = "Phải nhập lý do khi trả lại bản sửa")
    void UTC022_review_returnedWithoutNote_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_REVISION_REVIEW_NOTE_REQUIRED))
                .given(defenseRevisionService).reviewRevision(eq(REVISION_ID), any(DefenseRevisionReviewRequest.class));

        expectError(review("{\"decision\": \"RETURNED\"}"), ErrorCode.DEFENSE_REVISION_REVIEW_NOTE_REQUIRED);

        DefenseRevisionReviewRequest request = capturedReview();
        assertThat(request.getDecision()).isEqualTo(RevisionStatus.RETURNED);
        assertThat(request.getReviewNote()).isNull();
    }

    // reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "reviewRevision", type = Type.BOUNDARY,
            precondition = "The revision of Nguyễn Văn An is waiting for review",
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "request = {decision: RETURNED, reviewNote: 10000 characters}",
            returns = "HTTP 200, code 1000, message \"Trả lại bản sửa báo cáo thành công\"")
    void UTC023_review_note10000_returnReturnMessage() throws Exception {
        review("{\"decision\": \"RETURNED\", \"reviewNote\": \"" + "A".repeat(10000) + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_RETURN));

        DefenseRevisionReviewRequest request = capturedReview();
        assertThat(request.getDecision()).isEqualTo(RevisionStatus.RETURNED);
        assertThat(request.getReviewNote()).hasSize(10000);
    }

    // reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "reviewRevision", type = Type.ABNORMAL,
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "request = {decision: RETURNED, reviewNote: 10001 characters}",
            exception = "Ghi chú tối đa 10000 ký tự")
    void UTC024_review_note10001_returnValidationError() throws Exception {
        expectError(review("{\"decision\": \"RETURNED\", \"reviewNote\": \"" + "A".repeat(10001) + "\"}"),
                ErrorCode.DEFENSE_REVIEW_NOTE_TOO_LONG);

        verifyNoInteractions(defenseRevisionService);
    }

    // reviewRevision(UUID revisionPublicId, DefenseRevisionReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "reviewRevision", type = Type.ABNORMAL,
            precondition = "The revision of Nguyễn Văn An is still waiting for the student's submission",
            input = "revisionPublicId = revision request of Nguyễn Văn An\n" +
                    "request = {decision: APPROVED, reviewNote: null}",
            exception = "Chỉ được duyệt bản sửa đang ở trạng thái Đã nộp – chờ duyệt")
    void UTC025_review_notSubmitted_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_REVISION_REVIEW_NOT_ALLOWED))
                .given(defenseRevisionService).reviewRevision(eq(REVISION_ID), any(DefenseRevisionReviewRequest.class));

        expectError(review("{\"decision\": \"APPROVED\"}"), ErrorCode.DEFENSE_REVISION_REVIEW_NOT_ALLOWED);

        assertThat(capturedReview().getDecision()).isEqualTo(RevisionStatus.APPROVED);
    }
}
