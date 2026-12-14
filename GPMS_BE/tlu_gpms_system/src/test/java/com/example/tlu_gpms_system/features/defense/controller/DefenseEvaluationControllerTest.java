package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.defense.dto.request.CouncilEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseMinutesRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseScoreTrialRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilGradingBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilScoreSummaryItemResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseGraderSheetResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseMinutesResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseScoreTrialResponse;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.service.DefenseEvaluationService;
import com.example.tlu_gpms_system.features.defense.service.DefenseScoreBoardService;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
import com.example.tlu_gpms_system.features.score_config.dto.request.CriteriaScoreRequest;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseEvaluationControllerTest {

    // Hội đồng HD01, phân công bảo vệ của sinh viên Nguyễn Văn An và giảng viên chấm Trần Quốc Bảo
    private static final UUID COUNCIL_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-777777777701");
    private static final UUID ASSIGNMENT_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-777777777702");
    private static final UUID GRADER_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-777777777703");
    private static final UUID CRITERIA_1 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-888888888801");
    private static final UUID CRITERIA_2 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-888888888802");

    private static final String COUNCIL_CODE = "HD01";
    private static final String STUDENT_NAME = "Nguyễn Văn An";
    private static final String LECTURER_NAME = "Trần Quốc Bảo";
    private static final String FILE_NAME = "Phiếu chấm Hội đồng - Nguyễn Văn An.docx";

    private static final String COUNCIL_URL = "/defense-council/" + COUNCIL_ID;
    private static final String ASSIGNMENT_URL = "/defense-assignment/" + ASSIGNMENT_ID;

    private static final String MSG_SUBMIT = "Nộp phiếu chấm Hội đồng thành công";
    private static final String MSG_DRAFT = "Lưu nháp phiếu chấm Hội đồng thành công";
    private static final String MSG_SAVE_MINUTES = "Lưu nháp biên bản bảo vệ thành công";
    private static final String MSG_FINALIZE = "Chốt biên bản bảo vệ thành công";
    private static final String MSG_REOPEN = "Mở lại biên bản bảo vệ thành công";
    private static final String MSG_COMPLETE = "Hoàn tất bảo vệ thành công";

    private static final String SUBMIT_BODY = "{\"criteriaScores\": [{\"criteriaPublicId\": \"" + CRITERIA_1 + "\", \"score\": 8.5}, "
            + "{\"criteriaPublicId\": \"" + CRITERIA_2 + "\", \"score\": 9}], \"generalComment\": \"Trình bày tốt\", \"submit\": true}";
    private static final String TRIAL_BODY = "{\"advisorScores\": [8.5], \"examinerScores\": [7, 8], \"councilScores\": [8, 8.5, 9]}";
    private static final String MINUTES_BODY = "{\"presentationSummary\": \"Sinh viên trình bày đầy đủ\", "
            + "\"qaContent\": \"Hỏi về kiến trúc hệ thống\", \"councilConclusion\": \"Đạt\", "
            + "\"revisionRequired\": true, \"revisionRequirement\": \"Bổ sung chương kiểm thử\"}";

    @Mock
    DefenseEvaluationService defenseEvaluationService;

    @Mock
    DefenseScoreBoardService defenseScoreBoardService;

    @InjectMocks
    DefenseEvaluationController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private ResultActions send(MockHttpServletRequestBuilder builder, String body) throws Exception {
        return mockMvc.perform(builder.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private CouncilEvaluationRequest capturedEvaluation() {
        ArgumentCaptor<CouncilEvaluationRequest> captor = ArgumentCaptor.forClass(CouncilEvaluationRequest.class);
        verify(defenseEvaluationService).saveCouncilEvaluation(eq(ASSIGNMENT_ID), captor.capture());
        return captor.getValue();
    }

    private DefenseScoreTrialRequest capturedTrial() {
        ArgumentCaptor<DefenseScoreTrialRequest> captor = ArgumentCaptor.forClass(DefenseScoreTrialRequest.class);
        verify(defenseEvaluationService).trialScore(eq(ASSIGNMENT_ID), captor.capture());
        return captor.getValue();
    }

    private DefenseMinutesRequest capturedMinutes() {
        ArgumentCaptor<DefenseMinutesRequest> captor = ArgumentCaptor.forClass(DefenseMinutesRequest.class);
        verify(defenseEvaluationService).saveDefenseMinutes(eq(ASSIGNMENT_ID), captor.capture());
        return captor.getValue();
    }

    // ===== getCouncilGradingBoard =====

    // getCouncilGradingBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getCouncilGradingBoard", type = Type.NORMAL,
            precondition = "The current lecturer is the chairperson of council HD01",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, returns the grading screen of council HD01 with role CHAIRPERSON")
    void UTC001_getGradingBoard_chairperson_returnBoard() throws Exception {
        given(defenseEvaluationService.getCouncilGradingBoard(COUNCIL_ID)).willReturn(CouncilGradingBoardResponse.builder()
                .councilPublicId(COUNCIL_ID).councilCode(COUNCIL_CODE).myRole(CouncilMemberRole.CHAIRPERSON).build());

        mockMvc.perform(get(COUNCIL_URL + "/council-evaluation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.councilCode").value(COUNCIL_CODE))
                .andExpect(jsonPath("$.data.myRole").value("CHAIRPERSON"));

        verify(defenseEvaluationService).getCouncilGradingBoard(eq(COUNCIL_ID));
    }

    // getCouncilGradingBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getCouncilGradingBoard", type = Type.ABNORMAL,
            precondition = "No council in the system has the requested identifier",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC002_getGradingBoard_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_FOUND)).given(defenseEvaluationService).getCouncilGradingBoard(COUNCIL_ID);

        expectError(mockMvc.perform(get(COUNCIL_URL + "/council-evaluation")), ErrorCode.COUNCIL_NOT_FOUND);

        verify(defenseEvaluationService).getCouncilGradingBoard(eq(COUNCIL_ID));
    }

    // getCouncilGradingBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getCouncilGradingBoard", type = Type.ABNORMAL,
            precondition = "The current lecturer is not a member of council HD01",
            input = "councilPublicId = council HD01",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC003_getGradingBoard_notMember_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.FORBIDDEN)).given(defenseEvaluationService).getCouncilGradingBoard(COUNCIL_ID);

        expectError(mockMvc.perform(get(COUNCIL_URL + "/council-evaluation")), ErrorCode.FORBIDDEN);

        verify(defenseEvaluationService).getCouncilGradingBoard(eq(COUNCIL_ID));
    }

    // getCouncilGradingBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getCouncilGradingBoard", type = Type.ABNORMAL,
            input = "councilPublicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_getGradingBoard_idNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/defense-council/abc/council-evaluation")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseEvaluationService, defenseScoreBoardService);
    }

    // ===== getCouncilScoreBoards =====

    // getCouncilScoreBoards(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getCouncilScoreBoards", type = Type.NORMAL,
            precondition = "Council HD01 has 2 students, including Nguyễn Văn An",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, returns the score rows of 2 students")
    void UTC005_getCouncilScoreBoards_twoStudents_returnList() throws Exception {
        given(defenseScoreBoardService.getCouncilScoreBoards(COUNCIL_ID)).willReturn(List.of(
                CouncilScoreSummaryItemResponse.builder().defenseAssignmentPublicId(ASSIGNMENT_ID).studentName(STUDENT_NAME).build(),
                CouncilScoreSummaryItemResponse.builder().studentName("Lê Thị Bình").build()));

        mockMvc.perform(get(COUNCIL_URL + "/defense-score"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME));

        verify(defenseScoreBoardService).getCouncilScoreBoards(eq(COUNCIL_ID));
    }

    // getCouncilScoreBoards(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getCouncilScoreBoards", type = Type.BOUNDARY,
            precondition = "Council HD01 has no student yet",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC006_getCouncilScoreBoards_noStudent_returnEmptyList() throws Exception {
        given(defenseScoreBoardService.getCouncilScoreBoards(COUNCIL_ID)).willReturn(List.of());

        mockMvc.perform(get(COUNCIL_URL + "/defense-score"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(defenseScoreBoardService).getCouncilScoreBoards(eq(COUNCIL_ID));
    }

    // getCouncilScoreBoards(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getCouncilScoreBoards", type = Type.ABNORMAL,
            precondition = "No council in the system has the requested identifier",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC007_getCouncilScoreBoards_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_FOUND)).given(defenseScoreBoardService).getCouncilScoreBoards(COUNCIL_ID);

        expectError(mockMvc.perform(get(COUNCIL_URL + "/defense-score")), ErrorCode.COUNCIL_NOT_FOUND);

        verify(defenseScoreBoardService).getCouncilScoreBoards(eq(COUNCIL_ID));
    }

    // ===== getCouncilEvaluation =====

    // getCouncilEvaluation(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getCouncilEvaluation", type = Type.NORMAL,
            precondition = "The current lecturer is a member of council HD01, which has student Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, returns the score form of student \"Nguyễn Văn An\"")
    void UTC008_getCouncilEvaluation_member_returnForm() throws Exception {
        given(defenseEvaluationService.getCouncilEvaluation(ASSIGNMENT_ID)).willReturn(CouncilEvaluationResponse.builder()
                .defenseAssignmentPublicId(ASSIGNMENT_ID).councilCode(COUNCIL_CODE).studentName(STUDENT_NAME).build());

        mockMvc.perform(get(ASSIGNMENT_URL + "/council-evaluation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.councilCode").value(COUNCIL_CODE));

        verify(defenseEvaluationService).getCouncilEvaluation(eq(ASSIGNMENT_ID));
    }

    // getCouncilEvaluation(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "No council assignment in the system has the requested identifier",
            input = "defenseAssignmentPublicId = non-existent assignment identifier",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC009_getCouncilEvaluation_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND))
                .given(defenseEvaluationService).getCouncilEvaluation(ASSIGNMENT_ID);

        expectError(mockMvc.perform(get(ASSIGNMENT_URL + "/council-evaluation")), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);

        verify(defenseEvaluationService).getCouncilEvaluation(eq(ASSIGNMENT_ID));
    }

    // getCouncilEvaluation(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "getCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "The semester has no rubric configured for the council form",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            exception = "Học kỳ chưa được cấu hình Rubric phiếu Hội đồng")
    void UTC010_getCouncilEvaluation_noRubric_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_TEMPLATE_NOT_CONFIGURED))
                .given(defenseEvaluationService).getCouncilEvaluation(ASSIGNMENT_ID);

        expectError(mockMvc.perform(get(ASSIGNMENT_URL + "/council-evaluation")), ErrorCode.COUNCIL_TEMPLATE_NOT_CONFIGURED);

        verify(defenseEvaluationService).getCouncilEvaluation(eq(ASSIGNMENT_ID));
    }

    // ===== exportCouncilEvaluation =====

    // exportCouncilEvaluation(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "exportCouncilEvaluation", type = Type.NORMAL,
            precondition = "The current lecturer has a council score form for Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            returns = "HTTP 200, a Word file \"Phiếu chấm Hội đồng - Nguyễn Văn An.docx\" is downloaded as an attachment with the generated content")
    void UTC011_export_valid_returnDocxFile() throws Exception {
        byte[] fileContent = "docx-content".getBytes(StandardCharsets.UTF_8);
        given(defenseEvaluationService.exportCouncilEvaluation(ASSIGNMENT_ID)).willReturn(new RubricSheetFile(FILE_NAME, fileContent));

        mockMvc.perform(get(ASSIGNMENT_URL + "/council-evaluation/export"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, RubricSheetFile.DOCX_CONTENT_TYPE))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, startsWith("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("filename*=UTF-8''")))
                .andExpect(content().bytes(fileContent));

        verify(defenseEvaluationService).exportCouncilEvaluation(eq(ASSIGNMENT_ID));
    }

    // exportCouncilEvaluation(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC012", method = "exportCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "No council assignment in the system has the requested identifier",
            input = "defenseAssignmentPublicId = non-existent assignment identifier",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC012_export_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND))
                .given(defenseEvaluationService).exportCouncilEvaluation(ASSIGNMENT_ID);

        expectError(mockMvc.perform(get(ASSIGNMENT_URL + "/council-evaluation/export")), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);

        verify(defenseEvaluationService).exportCouncilEvaluation(eq(ASSIGNMENT_ID));
    }

    // ===== saveCouncilEvaluation =====

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "saveCouncilEvaluation", type = Type.NORMAL,
            precondition = "The defense slot of Nguyễn Văn An has started",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [{criteria 1, score 8.5}, {criteria 2, score 9}], generalComment: \"Trình bày tốt\", submit: true}",
            returns = "HTTP 200, code 1000, message \"Nộp phiếu chấm Hội đồng thành công\"")
    void UTC013_saveEvaluation_submit_returnSubmitMessage() throws Exception {
        send(put(ASSIGNMENT_URL + "/council-evaluation"), SUBMIT_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SUBMIT));

        CouncilEvaluationRequest request = capturedEvaluation();
        assertThat(request.isSubmit()).isTrue();
        assertThat(request.getGeneralComment()).isEqualTo("Trình bày tốt");
        assertThat(request.getCriteriaScores()).extracting(CriteriaScoreRequest::getCriteriaPublicId)
                .containsExactly(CRITERIA_1, CRITERIA_2);
        assertThat(request.getCriteriaScores()).extracting(CriteriaScoreRequest::getScore)
                .containsExactly(new BigDecimal("8.5"), new BigDecimal("9"));
    }

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "saveCouncilEvaluation", type = Type.NORMAL,
            precondition = "The defense slot of Nguyễn Văn An has started",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [{criteria 1, score 8.5}, {criteria 2, score null}], generalComment: null, submit: false}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp phiếu chấm Hội đồng thành công\"")
    void UTC014_saveEvaluation_draftWithBlank_returnDraftMessage() throws Exception {
        send(put(ASSIGNMENT_URL + "/council-evaluation"), "{\"criteriaScores\": [{\"criteriaPublicId\": \"" + CRITERIA_1
                + "\", \"score\": 8.5}, {\"criteriaPublicId\": \"" + CRITERIA_2 + "\", \"score\": null}], \"submit\": false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DRAFT));

        CouncilEvaluationRequest request = capturedEvaluation();
        assertThat(request.isSubmit()).isFalse();
        assertThat(request.getGeneralComment()).isNull();
        assertThat(request.getCriteriaScores()).extracting(CriteriaScoreRequest::getScore)
                .containsExactly(new BigDecimal("8.5"), null);
    }

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "saveCouncilEvaluation", type = Type.BOUNDARY,
            precondition = "The defense slot of Nguyễn Văn An has started",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: not sent, generalComment: null, submit: not sent}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp phiếu chấm Hội đồng thành công\" with an empty score list")
    void UTC015_saveEvaluation_emptyBody_returnDraftMessage() throws Exception {
        send(put(ASSIGNMENT_URL + "/council-evaluation"), "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DRAFT));

        CouncilEvaluationRequest request = capturedEvaluation();
        assertThat(request.isSubmit()).isFalse();
        assertThat(request.getGeneralComment()).isNull();
        assertThat(request.getCriteriaScores()).isEmpty();
    }

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "saveCouncilEvaluation", type = Type.BOUNDARY,
            precondition = "The defense slot of Nguyễn Văn An has started",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [], generalComment: 10000 characters, submit: false}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp phiếu chấm Hội đồng thành công\"")
    void UTC016_saveEvaluation_comment10000_returnDraftMessage() throws Exception {
        send(put(ASSIGNMENT_URL + "/council-evaluation"),
                "{\"criteriaScores\": [], \"generalComment\": \"" + "A".repeat(10000) + "\", \"submit\": false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DRAFT));

        CouncilEvaluationRequest request = capturedEvaluation();
        assertThat(request.getGeneralComment()).hasSize(10000);
        assertThat(request.getCriteriaScores()).isEmpty();
        assertThat(request.isSubmit()).isFalse();
    }

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {generalComment: 10001 characters, submit: false}",
            exception = "Nhận xét / câu hỏi tối đa 10000 ký tự")
    void UTC017_saveEvaluation_comment10001_returnValidationError() throws Exception {
        expectError(send(put(ASSIGNMENT_URL + "/council-evaluation"),
                        "{\"generalComment\": \"" + "A".repeat(10001) + "\", \"submit\": false}"),
                ErrorCode.EVALUATION_TEXT_TOO_LONG);

        verifyNoInteractions(defenseEvaluationService);
    }

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [{criteriaPublicId: null, score: 8}], submit: true}",
            exception = "Mã tiêu chí chấm không được để trống")
    void UTC018_saveEvaluation_criteriaIdMissing_returnValidationError() throws Exception {
        expectError(send(put(ASSIGNMENT_URL + "/council-evaluation"), "{\"criteriaScores\": [{\"score\": 8}], \"submit\": true}"),
                ErrorCode.EVALUATION_CRITERIA_ID_NULL);

        verifyNoInteractions(defenseEvaluationService);
    }

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [null], submit: true}",
            exception = "Danh sách điểm tiêu chí không được chứa phần tử rỗng")
    void UTC019_saveEvaluation_nullItem_returnValidationError() throws Exception {
        expectError(send(put(ASSIGNMENT_URL + "/council-evaluation"), "{\"criteriaScores\": [null], \"submit\": true}"),
                ErrorCode.EVALUATION_CRITERIA_ITEM_NULL);

        verifyNoInteractions(defenseEvaluationService);
    }

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "The defense slot of Nguyễn Văn An has not started yet",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [{criteria 1, score 8.5}, {criteria 2, score 9}], generalComment: \"Trình bày tốt\", submit: true}",
            exception = "Chưa đến giờ bắt đầu ca bảo vệ của sinh viên, chưa thể chấm điểm Hội đồng")
    void UTC020_saveEvaluation_slotNotStarted_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_GRADING_NOT_STARTED))
                .given(defenseEvaluationService).saveCouncilEvaluation(eq(ASSIGNMENT_ID), any(CouncilEvaluationRequest.class));

        expectError(send(put(ASSIGNMENT_URL + "/council-evaluation"), SUBMIT_BODY), ErrorCode.DEFENSE_GRADING_NOT_STARTED);

        CouncilEvaluationRequest request = capturedEvaluation();
        assertThat(request.isSubmit()).isTrue();
        assertThat(request.getCriteriaScores()).hasSize(2);
    }

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            precondition = "Nguyễn Văn An has already completed the defense",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [{criteria 1, score 8.5}, {criteria 2, score 9}], generalComment: \"Trình bày tốt\", submit: true}",
            exception = "Sinh viên chưa đạt phản biện, đã hoàn tất bảo vệ hoặc không còn thực hiện đồ án, không thể thao tác chấm điểm / biên bản bảo vệ")
    void UTC021_saveEvaluation_defenseCompleted_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_EVALUATION_NOT_ALLOWED))
                .given(defenseEvaluationService).saveCouncilEvaluation(eq(ASSIGNMENT_ID), any(CouncilEvaluationRequest.class));

        expectError(send(put(ASSIGNMENT_URL + "/council-evaluation"), SUBMIT_BODY), ErrorCode.DEFENSE_EVALUATION_NOT_ALLOWED);

        CouncilEvaluationRequest request = capturedEvaluation();
        assertThat(request.isSubmit()).isTrue();
        assertThat(request.getCriteriaScores()).hasSize(2);
    }

    // saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "saveCouncilEvaluation", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [{criteria 1, score \"abc\"}], submit: true}",
            exception = "Yêu cầu không hợp lệ")
    void UTC022_saveEvaluation_scoreNotNumber_returnInvalidRequest() throws Exception {
        expectError(send(put(ASSIGNMENT_URL + "/council-evaluation"), "{\"criteriaScores\": [{\"criteriaPublicId\": \""
                        + CRITERIA_1 + "\", \"score\": \"abc\"}], \"submit\": true}"),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseEvaluationService);
    }

    // ===== getScoreBoard =====

    // getScoreBoard(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC023", method = "getScoreBoard", type = Type.NORMAL,
            precondition = "3 council members have submitted their forms for Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, returns the score board with 3 submitted council forms")
    void UTC023_getScoreBoard_valid_returnBoard() throws Exception {
        given(defenseScoreBoardService.getScoreBoard(ASSIGNMENT_ID)).willReturn(DefenseScoreBoardResponse.builder()
                .defenseAssignmentPublicId(ASSIGNMENT_ID).submittedCouncilCount(3).build());

        mockMvc.perform(get("/defense-score/" + ASSIGNMENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.submittedCouncilCount").value(3));

        verify(defenseScoreBoardService).getScoreBoard(eq(ASSIGNMENT_ID));
    }

    // getScoreBoard(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC024", method = "getScoreBoard", type = Type.ABNORMAL,
            precondition = "The current user may not view the score board of Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC024_getScoreBoard_noPermission_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.FORBIDDEN)).given(defenseScoreBoardService).getScoreBoard(ASSIGNMENT_ID);

        expectError(mockMvc.perform(get("/defense-score/" + ASSIGNMENT_ID)), ErrorCode.FORBIDDEN);

        verify(defenseScoreBoardService).getScoreBoard(eq(ASSIGNMENT_ID));
    }

    // getScoreBoard(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC025", method = "getScoreBoard", type = Type.ABNORMAL,
            precondition = "No council assignment in the system has the requested identifier",
            input = "defenseAssignmentPublicId = non-existent assignment identifier",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC025_getScoreBoard_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND)).given(defenseScoreBoardService).getScoreBoard(ASSIGNMENT_ID);

        expectError(mockMvc.perform(get("/defense-score/" + ASSIGNMENT_ID)), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);

        verify(defenseScoreBoardService).getScoreBoard(eq(ASSIGNMENT_ID));
    }

    // ===== trialScore =====

    // trialScore(UUID defenseAssignmentPublicId, DefenseScoreTrialRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "trialScore", type = Type.NORMAL,
            precondition = "The current lecturer is the chairperson of council HD01",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {advisorScores: [8.5], examinerScores: [7, 8], councilScores: [8, 8.5, 9]}",
            returns = "HTTP 200, code 1000, returns the trial final score 8.2")
    void UTC026_trialScore_valid_returnResult() throws Exception {
        given(defenseEvaluationService.trialScore(eq(ASSIGNMENT_ID), any(DefenseScoreTrialRequest.class)))
                .willReturn(DefenseScoreTrialResponse.builder().finalScore(new BigDecimal("8.2")).build());

        send(post(ASSIGNMENT_URL + "/defense-score/trial"), TRIAL_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.finalScore").value(8.2));

        DefenseScoreTrialRequest request = capturedTrial();
        assertThat(request.getAdvisorScores()).containsExactly(new BigDecimal("8.5"));
        assertThat(request.getExaminerScores()).containsExactly(new BigDecimal("7"), new BigDecimal("8"));
        assertThat(request.getCouncilScores()).containsExactly(new BigDecimal("8"), new BigDecimal("8.5"), new BigDecimal("9"));
    }

    // trialScore(UUID defenseAssignmentPublicId, DefenseScoreTrialRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "trialScore", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {advisorScores: [8.5], examinerScores: [7, 8], councilScores: null}",
            exception = "Vui lòng nhập đủ điểm trong bảng thử điểm")
    void UTC027_trialScore_councilMissing_returnValidationError() throws Exception {
        expectError(send(post(ASSIGNMENT_URL + "/defense-score/trial"), "{\"advisorScores\": [8.5], \"examinerScores\": [7, 8]}"),
                ErrorCode.DEFENSE_TRIAL_SCORES_REQUIRED);

        verifyNoInteractions(defenseEvaluationService);
    }

    // trialScore(UUID defenseAssignmentPublicId, DefenseScoreTrialRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "trialScore", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {advisorScores: [11], examinerScores: [7, 8], councilScores: [8, 8.5, 9]}",
            exception = "Bảng thử điểm phải đủ điểm từng GVHD, 2 GVPB, từ 3 đến 5 thành viên Hội đồng và mỗi điểm trong khoảng 0 - 10")
    void UTC028_trialScore_scoreAbove10_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_TRIAL_SCORE_INVALID))
                .given(defenseEvaluationService).trialScore(eq(ASSIGNMENT_ID), any(DefenseScoreTrialRequest.class));

        expectError(send(post(ASSIGNMENT_URL + "/defense-score/trial"),
                        "{\"advisorScores\": [11], \"examinerScores\": [7, 8], \"councilScores\": [8, 8.5, 9]}"),
                ErrorCode.DEFENSE_TRIAL_SCORE_INVALID);

        assertThat(capturedTrial().getAdvisorScores()).containsExactly(new BigDecimal("11"));
    }

    // ===== getGraderSheet =====

    // getGraderSheet(UUID defenseAssignmentPublicId, DefenseScoreGroup group, UUID graderPublicId)
    @Test
    @UnitTestCase(id = "UTC029", method = "getGraderSheet", type = Type.NORMAL,
            precondition = "Council member Trần Quốc Bảo has submitted a form for Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "group = COUNCIL\n" +
                    "graderPublicId = Trần Quốc Bảo",
            returns = "HTTP 200, code 1000, returns the submitted form of \"Trần Quốc Bảo\"")
    void UTC029_getGraderSheet_valid_returnSheet() throws Exception {
        given(defenseEvaluationService.getGraderSheet(ASSIGNMENT_ID, DefenseScoreGroup.COUNCIL, GRADER_ID))
                .willReturn(DefenseGraderSheetResponse.builder().teacherName(LECTURER_NAME).studentName(STUDENT_NAME).build());

        mockMvc.perform(get(ASSIGNMENT_URL + "/defense-score/sheet")
                        .param("group", "COUNCIL")
                        .param("graderPublicId", GRADER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.teacherName").value(LECTURER_NAME));

        verify(defenseEvaluationService).getGraderSheet(eq(ASSIGNMENT_ID), eq(DefenseScoreGroup.COUNCIL), eq(GRADER_ID));
    }

    // getGraderSheet(UUID defenseAssignmentPublicId, DefenseScoreGroup group, UUID graderPublicId)
    @Test
    @UnitTestCase(id = "UTC030", method = "getGraderSheet", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "group = \"PRESIDENT\"\n" +
                    "graderPublicId = Trần Quốc Bảo",
            exception = "Yêu cầu không hợp lệ")
    void UTC030_getGraderSheet_unknownGroup_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get(ASSIGNMENT_URL + "/defense-score/sheet")
                        .param("group", "PRESIDENT")
                        .param("graderPublicId", GRADER_ID.toString())),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseEvaluationService);
    }

    // getGraderSheet(UUID defenseAssignmentPublicId, DefenseScoreGroup group, UUID graderPublicId)
    @Test
    @UnitTestCase(id = "UTC031", method = "getGraderSheet", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "group = COUNCIL\n" +
                    "graderPublicId = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC031_getGraderSheet_graderMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get(ASSIGNMENT_URL + "/defense-score/sheet").param("group", "COUNCIL")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseEvaluationService);
    }

    // getGraderSheet(UUID defenseAssignmentPublicId, DefenseScoreGroup group, UUID graderPublicId)
    @Test
    @UnitTestCase(id = "UTC032", method = "getGraderSheet", type = Type.ABNORMAL,
            precondition = "Trần Quốc Bảo has not submitted a council form for Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "group = COUNCIL\n" +
                    "graderPublicId = Trần Quốc Bảo",
            exception = "Người chấm này chưa nộp phiếu hoặc không có trong bảng điểm của sinh viên")
    void UTC032_getGraderSheet_notSubmitted_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_GRADER_SHEET_NOT_FOUND))
                .given(defenseEvaluationService).getGraderSheet(ASSIGNMENT_ID, DefenseScoreGroup.COUNCIL, GRADER_ID);

        expectError(mockMvc.perform(get(ASSIGNMENT_URL + "/defense-score/sheet")
                        .param("group", "COUNCIL")
                        .param("graderPublicId", GRADER_ID.toString())),
                ErrorCode.DEFENSE_GRADER_SHEET_NOT_FOUND);

        verify(defenseEvaluationService).getGraderSheet(eq(ASSIGNMENT_ID), eq(DefenseScoreGroup.COUNCIL), eq(GRADER_ID));
    }

    // ===== getDefenseMinutes =====

    // getDefenseMinutes(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC033", method = "getDefenseMinutes", type = Type.NORMAL,
            precondition = "The secretary has drafted the defense minutes of Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, returns the defense minutes of \"Nguyễn Văn An\"")
    void UTC033_getMinutes_exists_returnMinutes() throws Exception {
        given(defenseEvaluationService.getDefenseMinutes(ASSIGNMENT_ID)).willReturn(DefenseMinutesResponse.builder()
                .defenseAssignmentPublicId(ASSIGNMENT_ID).studentName(STUDENT_NAME)
                .presentationSummary("Sinh viên trình bày đầy đủ").build());

        mockMvc.perform(get(ASSIGNMENT_URL + "/defense-minutes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.presentationSummary").value("Sinh viên trình bày đầy đủ"));

        verify(defenseEvaluationService).getDefenseMinutes(eq(ASSIGNMENT_ID));
    }

    // getDefenseMinutes(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC034", method = "getDefenseMinutes", type = Type.ABNORMAL,
            precondition = "The secretary has not drafted the defense minutes of Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            exception = "Thư ký chưa lập biên bản bảo vệ cho sinh viên này")
    void UTC034_getMinutes_notCreated_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_MINUTES_NOT_FOUND)).given(defenseEvaluationService).getDefenseMinutes(ASSIGNMENT_ID);

        expectError(mockMvc.perform(get(ASSIGNMENT_URL + "/defense-minutes")), ErrorCode.DEFENSE_MINUTES_NOT_FOUND);

        verify(defenseEvaluationService).getDefenseMinutes(eq(ASSIGNMENT_ID));
    }

    // ===== saveDefenseMinutes =====

    // saveDefenseMinutes(UUID defenseAssignmentPublicId, DefenseMinutesRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "saveDefenseMinutes", type = Type.NORMAL,
            precondition = "The current lecturer is the secretary of council HD01 and the minutes are not finalized",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {presentationSummary: \"Sinh viên trình bày đầy đủ\", qaContent: \"Hỏi về kiến trúc hệ thống\", councilConclusion: \"Đạt\", revisionRequired: true, revisionRequirement: \"Bổ sung chương kiểm thử\"}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp biên bản bảo vệ thành công\"")
    void UTC035_saveMinutes_full_returnSuccess() throws Exception {
        send(put(ASSIGNMENT_URL + "/defense-minutes"), MINUTES_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SAVE_MINUTES));

        DefenseMinutesRequest request = capturedMinutes();
        assertThat(request.getPresentationSummary()).isEqualTo("Sinh viên trình bày đầy đủ");
        assertThat(request.getQaContent()).isEqualTo("Hỏi về kiến trúc hệ thống");
        assertThat(request.getCouncilConclusion()).isEqualTo("Đạt");
        assertThat(request.getRevisionRequired()).isTrue();
        assertThat(request.getRevisionRequirement()).isEqualTo("Bổ sung chương kiểm thử");
    }

    // saveDefenseMinutes(UUID defenseAssignmentPublicId, DefenseMinutesRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "saveDefenseMinutes", type = Type.BOUNDARY,
            precondition = "The current lecturer is the secretary of council HD01 and the minutes are not finalized",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {all fields null}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp biên bản bảo vệ thành công\" with an empty draft")
    void UTC036_saveMinutes_emptyBody_returnSuccess() throws Exception {
        send(put(ASSIGNMENT_URL + "/defense-minutes"), "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SAVE_MINUTES));

        DefenseMinutesRequest request = capturedMinutes();
        assertThat(request.getPresentationSummary()).isNull();
        assertThat(request.getQaContent()).isNull();
        assertThat(request.getCouncilConclusion()).isNull();
        assertThat(request.getRevisionRequired()).isNull();
        assertThat(request.getRevisionRequirement()).isNull();
    }

    // saveDefenseMinutes(UUID defenseAssignmentPublicId, DefenseMinutesRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "saveDefenseMinutes", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {presentationSummary: 10001 characters}",
            exception = "Mỗi mục của biên bản tối đa 10000 ký tự")
    void UTC037_saveMinutes_textTooLong_returnValidationError() throws Exception {
        expectError(send(put(ASSIGNMENT_URL + "/defense-minutes"), "{\"presentationSummary\": \"" + "A".repeat(10001) + "\"}"),
                ErrorCode.DEFENSE_MINUTES_TEXT_TOO_LONG);

        verifyNoInteractions(defenseEvaluationService);
    }

    // saveDefenseMinutes(UUID defenseAssignmentPublicId, DefenseMinutesRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "saveDefenseMinutes", type = Type.ABNORMAL,
            precondition = "The defense minutes of Nguyễn Văn An have been finalized",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {presentationSummary: \"Sinh viên trình bày đầy đủ\", other fields valid}",
            exception = "Biên bản bảo vệ đã được chốt, không thể chỉnh sửa")
    void UTC038_saveMinutes_finalized_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_MINUTES_FINALIZED))
                .given(defenseEvaluationService).saveDefenseMinutes(eq(ASSIGNMENT_ID), any(DefenseMinutesRequest.class));

        expectError(send(put(ASSIGNMENT_URL + "/defense-minutes"), MINUTES_BODY), ErrorCode.DEFENSE_MINUTES_FINALIZED);

        assertThat(capturedMinutes().getPresentationSummary()).isEqualTo("Sinh viên trình bày đầy đủ");
    }

    // ===== finalizeDefenseMinutes =====

    // finalizeDefenseMinutes(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC039", method = "finalizeDefenseMinutes", type = Type.NORMAL,
            precondition = "The defense minutes of Nguyễn Văn An are complete and not finalized",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, message \"Chốt biên bản bảo vệ thành công\"")
    void UTC039_finalizeMinutes_complete_returnSuccess() throws Exception {
        mockMvc.perform(patch(ASSIGNMENT_URL + "/defense-minutes/finalize"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_FINALIZE));

        verify(defenseEvaluationService).finalizeDefenseMinutes(eq(ASSIGNMENT_ID));
    }

    // finalizeDefenseMinutes(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC040", method = "finalizeDefenseMinutes", type = Type.ABNORMAL,
            precondition = "The defense minutes of Nguyễn Văn An have no council conclusion",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            exception = "Biên bản phải có đủ tóm tắt trình bày, nội dung hỏi đáp và kết luận của Hội đồng trước khi chốt")
    void UTC040_finalizeMinutes_incomplete_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_MINUTES_INCOMPLETE))
                .given(defenseEvaluationService).finalizeDefenseMinutes(ASSIGNMENT_ID);

        expectError(mockMvc.perform(patch(ASSIGNMENT_URL + "/defense-minutes/finalize")), ErrorCode.DEFENSE_MINUTES_INCOMPLETE);

        verify(defenseEvaluationService).finalizeDefenseMinutes(eq(ASSIGNMENT_ID));
    }

    // finalizeDefenseMinutes(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC041", method = "finalizeDefenseMinutes", type = Type.ABNORMAL,
            precondition = "The defense minutes of Nguyễn Văn An do not say whether a revision is required",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            exception = "Phải chọn sinh viên có phải chỉnh sửa và nộp lại báo cáo sau bảo vệ hay không trước khi chốt biên bản")
    void UTC041_finalizeMinutes_revisionFlagMissing_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_REVISION_FLAG_REQUIRED))
                .given(defenseEvaluationService).finalizeDefenseMinutes(ASSIGNMENT_ID);

        expectError(mockMvc.perform(patch(ASSIGNMENT_URL + "/defense-minutes/finalize")), ErrorCode.DEFENSE_REVISION_FLAG_REQUIRED);

        verify(defenseEvaluationService).finalizeDefenseMinutes(eq(ASSIGNMENT_ID));
    }

    // ===== reopenDefenseMinutes =====

    // reopenDefenseMinutes(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC042", method = "reopenDefenseMinutes", type = Type.NORMAL,
            precondition = "The defense minutes of Nguyễn Văn An are finalized and the defense is not completed",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, message \"Mở lại biên bản bảo vệ thành công\"")
    void UTC042_reopenMinutes_finalized_returnSuccess() throws Exception {
        mockMvc.perform(patch(ASSIGNMENT_URL + "/defense-minutes/reopen"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_REOPEN));

        verify(defenseEvaluationService).reopenDefenseMinutes(eq(ASSIGNMENT_ID));
    }

    // reopenDefenseMinutes(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC043", method = "reopenDefenseMinutes", type = Type.ABNORMAL,
            precondition = "The defense minutes of Nguyễn Văn An are still a draft",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            exception = "Chỉ mở lại được biên bản đã chốt")
    void UTC043_reopenMinutes_draft_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_MINUTES_NOT_REOPENABLE))
                .given(defenseEvaluationService).reopenDefenseMinutes(ASSIGNMENT_ID);

        expectError(mockMvc.perform(patch(ASSIGNMENT_URL + "/defense-minutes/reopen")), ErrorCode.DEFENSE_MINUTES_NOT_REOPENABLE);

        verify(defenseEvaluationService).reopenDefenseMinutes(eq(ASSIGNMENT_ID));
    }

    // ===== completeDefense =====

    // completeDefense(UUID defenseAssignmentPublicId, boolean confirmAbsent)
    @Test
    @UnitTestCase(id = "UTC044", method = "completeDefense", type = Type.NORMAL,
            precondition = "The minutes of Nguyễn Văn An are finalized and all scores are complete",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "confirmAbsent = not sent",
            returns = "HTTP 200, code 1000, message \"Hoàn tất bảo vệ thành công\" without confirming absent members")
    void UTC044_complete_default_returnSuccess() throws Exception {
        mockMvc.perform(post(ASSIGNMENT_URL + "/completion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_COMPLETE));

        verify(defenseEvaluationService).completeDefense(eq(ASSIGNMENT_ID), eq(false));
    }

    // completeDefense(UUID defenseAssignmentPublicId, boolean confirmAbsent)
    @Test
    @UnitTestCase(id = "UTC045", method = "completeDefense", type = Type.BOUNDARY,
            precondition = "The minutes of Nguyễn Văn An are finalized; 2 council members are absent but 3 have submitted",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "confirmAbsent = true",
            returns = "HTTP 200, code 1000, message \"Hoàn tất bảo vệ thành công\" with the absent members confirmed")
    void UTC045_complete_confirmAbsent_returnSuccess() throws Exception {
        mockMvc.perform(post(ASSIGNMENT_URL + "/completion").param("confirmAbsent", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_COMPLETE));

        verify(defenseEvaluationService).completeDefense(eq(ASSIGNMENT_ID), eq(true));
    }

    // completeDefense(UUID defenseAssignmentPublicId, boolean confirmAbsent)
    @Test
    @UnitTestCase(id = "UTC046", method = "completeDefense", type = Type.ABNORMAL,
            precondition = "The secretary has not finalized the minutes of Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "confirmAbsent = not sent",
            exception = "Thư ký chưa chốt biên bản bảo vệ")
    void UTC046_complete_minutesNotFinalized_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_MINUTES_NOT_FINALIZED))
                .given(defenseEvaluationService).completeDefense(ASSIGNMENT_ID, false);

        expectError(mockMvc.perform(post(ASSIGNMENT_URL + "/completion")), ErrorCode.DEFENSE_MINUTES_NOT_FINALIZED);

        verify(defenseEvaluationService).completeDefense(eq(ASSIGNMENT_ID), eq(false));
    }

    // completeDefense(UUID defenseAssignmentPublicId, boolean confirmAbsent)
    @Test
    @UnitTestCase(id = "UTC047", method = "completeDefense", type = Type.ABNORMAL,
            precondition = "Only 2 council members have submitted their forms for Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "confirmAbsent = true",
            exception = "Chưa đủ tối thiểu 3 thành viên Hội đồng nộp phiếu chấm bảo vệ")
    void UTC047_complete_notEnoughCouncilScores_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_COUNCIL_SCORE_INCOMPLETE))
                .given(defenseEvaluationService).completeDefense(ASSIGNMENT_ID, true);

        expectError(mockMvc.perform(post(ASSIGNMENT_URL + "/completion").param("confirmAbsent", "true")),
                ErrorCode.DEFENSE_COUNCIL_SCORE_INCOMPLETE);

        verify(defenseEvaluationService).completeDefense(eq(ASSIGNMENT_ID), eq(true));
    }

    // completeDefense(UUID defenseAssignmentPublicId, boolean confirmAbsent)
    @Test
    @UnitTestCase(id = "UTC048", method = "completeDefense", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "confirmAbsent = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC048_complete_confirmAbsentNotBoolean_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post(ASSIGNMENT_URL + "/completion").param("confirmAbsent", "abc")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseEvaluationService);
    }
}
