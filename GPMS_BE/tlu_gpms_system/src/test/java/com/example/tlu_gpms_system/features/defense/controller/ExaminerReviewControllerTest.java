package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchAssignExaminersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ExaminerEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleExaminerReviewBatchRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilExaminerBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.ExaminerEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.ExaminerReviewViewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.MyCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.MyExaminerAssignmentResponse;
import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import com.example.tlu_gpms_system.features.defense.service.ExaminerReviewService;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class ExaminerReviewControllerTest {

    // Hội đồng HD01, sinh viên Nguyễn Văn An, GVPB Trần Văn Bình và Phạm Thị Cúc
    private static final UUID COUNCIL_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-bbbbbbbbbb01");
    private static final UUID ASSIGNMENT_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-bbbbbbbbbb02");
    private static final UUID ASSIGNMENT_ID_2 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-bbbbbbbbbb03");
    private static final UUID MEMBER_1 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-bbbbbbbbbb04");
    private static final UUID MEMBER_2 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-bbbbbbbbbb05");
    private static final UUID EXAMINER_ASSIGNMENT_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-bbbbbbbbbb06");
    private static final UUID EXAMINER_ASSIGNMENT_ID_2 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-bbbbbbbbbb07");
    private static final UUID CRITERIA_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-bbbbbbbbbb08");

    private static final String STUDENT_NAME = "Nguyễn Văn An";
    private static final String COUNCIL_CODE = "HD01";
    private static final String LOCATION = "P.201";
    private static final String FILE_NAME = "Phieu_phan_bien_Nguyen_Van_An.docx";

    private static final String BOARD_URL = "/defense-council/" + COUNCIL_ID + "/examiner";
    private static final String REVIEWS_URL = "/defense-assignment/" + ASSIGNMENT_ID + "/examiner-review";
    private static final String ASSIGN_URL = "/defense-assignment/" + ASSIGNMENT_ID + "/examiner";
    private static final String MY_OF_COUNCIL_URL = "/defense-council/" + COUNCIL_ID + "/examiner-assignment/my";
    private static final String SCHEDULE_URL = "/defense-council/" + COUNCIL_ID + "/examiner-schedule";
    private static final String EVALUATION_URL = "/examiner-assignment/" + EXAMINER_ASSIGNMENT_ID + "/evaluation";
    private static final String UPLOAD_URL = "/examiner-assignment/" + EXAMINER_ASSIGNMENT_ID + "/review-file";

    private static final String MSG_ASSIGN = "Phân công Giảng viên phản biện thành công";
    private static final String MSG_DRAFT = "Lưu nháp phiếu chấm phản biện thành công";
    private static final String MSG_SUBMIT = "Nộp phiếu chấm phản biện thành công";
    private static final String MSG_UPLOAD = "Tải lên file nhận xét phản biện thành công";

    @Mock
    ExaminerReviewService examinerReviewService;

    @InjectMocks
    ExaminerReviewController controller;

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

    private void expectSuccess(ResultActions actions, String message) throws Exception {
        actions.andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(message));
    }

    private String batchItem(UUID assignmentId) {
        return "{\"defenseAssignmentPublicId\": \"" + assignmentId + "\", \"councilMemberPublicId1\": \"" + MEMBER_1
                + "\", \"councilMemberPublicId2\": \"" + MEMBER_2 + "\"}";
    }

    private String batchBody(int size) {
        StringBuilder sb = new StringBuilder("{\"items\": [");
        for (int i = 1; i <= size; i++) {
            sb.append(batchItem(new UUID(0L, i)));
            if (i < size) {
                sb.append(",");
            }
        }
        return sb.append("]}").toString();
    }

    private String scheduleBody(String startTime, String endTime, String location) {
        return "{\"examinerAssignmentPublicIds\": [\"" + EXAMINER_ASSIGNMENT_ID + "\", \"" + EXAMINER_ASSIGNMENT_ID_2 + "\"], "
                + "\"reviewDate\": \"2026-12-10\", \"reviewStartTime\": \"" + startTime + "\", \"reviewEndTime\": \"" + endTime
                + "\", \"reviewLocation\": \"" + location + "\"}";
    }

    private BatchAssignExaminersRequest capturedBatch() {
        ArgumentCaptor<BatchAssignExaminersRequest> captor = ArgumentCaptor.forClass(BatchAssignExaminersRequest.class);
        verify(examinerReviewService).batchAssignExaminers(eq(COUNCIL_ID), captor.capture());
        return captor.getValue();
    }

    private AssignExaminersRequest capturedAssign() {
        ArgumentCaptor<AssignExaminersRequest> captor = ArgumentCaptor.forClass(AssignExaminersRequest.class);
        verify(examinerReviewService).assignExaminers(eq(ASSIGNMENT_ID), captor.capture());
        return captor.getValue();
    }

    private ScheduleExaminerReviewBatchRequest capturedSchedule() {
        ArgumentCaptor<ScheduleExaminerReviewBatchRequest> captor = ArgumentCaptor.forClass(ScheduleExaminerReviewBatchRequest.class);
        verify(examinerReviewService).scheduleExaminerReviewBatch(eq(COUNCIL_ID), captor.capture());
        return captor.getValue();
    }

    private ExaminerEvaluationRequest capturedEvaluation() {
        ArgumentCaptor<ExaminerEvaluationRequest> captor = ArgumentCaptor.forClass(ExaminerEvaluationRequest.class);
        verify(examinerReviewService).saveEvaluation(eq(EXAMINER_ASSIGNMENT_ID), captor.capture());
        return captor.getValue();
    }

    private void assertBatchItem(BatchAssignExaminersRequest.Item item, UUID assignmentId) {
        assertThat(item.getDefenseAssignmentPublicId()).isEqualTo(assignmentId);
        assertThat(item.getCouncilMemberPublicId1()).isEqualTo(MEMBER_1);
        assertThat(item.getCouncilMemberPublicId2()).isEqualTo(MEMBER_2);
    }

    private void assertSchedule(ScheduleExaminerReviewBatchRequest request, LocalTime start, LocalTime end) {
        assertThat(request.getExaminerAssignmentPublicIds()).containsExactly(EXAMINER_ASSIGNMENT_ID, EXAMINER_ASSIGNMENT_ID_2);
        assertThat(request.getReviewDate()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(request.getReviewStartTime()).isEqualTo(start);
        assertThat(request.getReviewEndTime()).isEqualTo(end);
        assertThat(request.getReviewLocation()).isEqualTo(LOCATION);
    }

    private MyExaminerAssignmentResponse myAssignment(String studentName, int order) {
        return MyExaminerAssignmentResponse.builder().studentName(studentName).examinerOrder(order).councilCode(COUNCIL_CODE).build();
    }

    // ===== getMyCouncils =====

    // getMyCouncils(String semesterId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getMyCouncils", type = Type.NORMAL,
            precondition = "The current lecturer is a member of councils HD01 and HD02 in semester 12",
            input = "semesterId = \"12\"",
            returns = "HTTP 200, code 1000, returns 2 councils HD01 and HD02")
    void UTC001_getMyCouncils_twoCouncils_returnList() throws Exception {
        given(examinerReviewService.getMyCouncils("12")).willReturn(List.of(
                MyCouncilResponse.builder().code(COUNCIL_CODE).build(),
                MyCouncilResponse.builder().code("HD02").build()));

        mockMvc.perform(get("/defense-council/my").param("semesterId", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].code").value(COUNCIL_CODE))
                .andExpect(jsonPath("$.data[1].code").value("HD02"));

        verify(examinerReviewService).getMyCouncils(eq("12"));
    }

    // getMyCouncils(String semesterId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getMyCouncils", type = Type.BOUNDARY,
            precondition = "The current lecturer is not a member of any council",
            input = "semesterId = null",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC002_getMyCouncils_noSemester_returnEmptyList() throws Exception {
        given(examinerReviewService.getMyCouncils(isNull())).willReturn(List.of());

        mockMvc.perform(get("/defense-council/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(examinerReviewService).getMyCouncils(isNull());
    }

    // getMyCouncils(String semesterId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getMyCouncils", type = Type.ABNORMAL,
            precondition = "The current account is not a lecturer",
            input = "semesterId = \"12\"",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC003_getMyCouncils_notTeacher_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.TEACHER_NOT_FOUND)).given(examinerReviewService).getMyCouncils("12");

        expectError(mockMvc.perform(get("/defense-council/my").param("semesterId", "12")), ErrorCode.TEACHER_NOT_FOUND);

        verify(examinerReviewService).getMyCouncils(eq("12"));
    }

    // ===== getCouncilExaminerBoard =====

    // getCouncilExaminerBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getCouncilExaminerBoard", type = Type.NORMAL,
            precondition = "The current lecturer is the chairperson of council HD01",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, returns the examiner board of council \"HD01\" with assignment allowed")
    void UTC004_getBoard_member_returnBoard() throws Exception {
        given(examinerReviewService.getCouncilExaminerBoard(COUNCIL_ID)).willReturn(CouncilExaminerBoardResponse.builder()
                .councilPublicId(COUNCIL_ID).code(COUNCIL_CODE).canAssignExaminers(true).build());

        mockMvc.perform(get(BOARD_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.code").value(COUNCIL_CODE))
                .andExpect(jsonPath("$.data.canAssignExaminers").value(true));

        verify(examinerReviewService).getCouncilExaminerBoard(eq(COUNCIL_ID));
    }

    // getCouncilExaminerBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getCouncilExaminerBoard", type = Type.ABNORMAL,
            precondition = "No council in the system has the requested identifier",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC005_getBoard_councilNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_FOUND)).given(examinerReviewService).getCouncilExaminerBoard(COUNCIL_ID);

        expectError(mockMvc.perform(get(BOARD_URL)), ErrorCode.COUNCIL_NOT_FOUND);

        verify(examinerReviewService).getCouncilExaminerBoard(eq(COUNCIL_ID));
    }

    // getCouncilExaminerBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getCouncilExaminerBoard", type = Type.ABNORMAL,
            precondition = "The current lecturer is not a member of council HD01",
            input = "councilPublicId = council HD01",
            exception = "Bạn không phải là thành viên của Hội đồng này")
    void UTC006_getBoard_notMember_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.NOT_COUNCIL_MEMBER)).given(examinerReviewService).getCouncilExaminerBoard(COUNCIL_ID);

        expectError(mockMvc.perform(get(BOARD_URL)), ErrorCode.NOT_COUNCIL_MEMBER);

        verify(examinerReviewService).getCouncilExaminerBoard(eq(COUNCIL_ID));
    }

    // getCouncilExaminerBoard(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getCouncilExaminerBoard", type = Type.ABNORMAL,
            input = "councilPublicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC007_getBoard_idNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/defense-council/abc/examiner")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(examinerReviewService);
    }

    // ===== getExaminerReviews =====

    // getExaminerReviews(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getExaminerReviews", type = Type.NORMAL,
            precondition = "The current lecturer is the chairperson of council HD01 which has student Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, returns the examiner reviews of \"Nguyễn Văn An\"")
    void UTC008_getReviews_chairperson_returnReviews() throws Exception {
        given(examinerReviewService.getExaminerReviews(ASSIGNMENT_ID)).willReturn(ExaminerReviewViewResponse.builder()
                .defenseAssignmentPublicId(ASSIGNMENT_ID).studentName(STUDENT_NAME).reviews(List.of()).build());

        mockMvc.perform(get(REVIEWS_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME));

        verify(examinerReviewService).getExaminerReviews(eq(ASSIGNMENT_ID));
    }

    // getExaminerReviews(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getExaminerReviews", type = Type.ABNORMAL,
            precondition = "The current lecturer is only a council member of council HD01",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            exception = "Chỉ Chủ tịch hoặc Thư ký của Hội đồng mới được thực hiện thao tác này")
    void UTC009_getReviews_councilMember_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_ROLE_FORBIDDEN)).given(examinerReviewService).getExaminerReviews(ASSIGNMENT_ID);

        expectError(mockMvc.perform(get(REVIEWS_URL)), ErrorCode.COUNCIL_ROLE_FORBIDDEN);

        verify(examinerReviewService).getExaminerReviews(eq(ASSIGNMENT_ID));
    }

    // getExaminerReviews(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "getExaminerReviews", type = Type.ABNORMAL,
            precondition = "No student assignment in the system has the requested identifier",
            input = "defenseAssignmentPublicId = non-existent assignment identifier",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC010_getReviews_assignmentNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND)).given(examinerReviewService).getExaminerReviews(ASSIGNMENT_ID);

        expectError(mockMvc.perform(get(REVIEWS_URL)), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);

        verify(examinerReviewService).getExaminerReviews(eq(ASSIGNMENT_ID));
    }

    // ===== batchAssignExaminers =====

    // batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "batchAssignExaminers", type = Type.NORMAL,
            precondition = "Council HD01 is published and has 2 students waiting for examiner assignment",
            input = "councilPublicId = council HD01\n" +
                    "request = {items: [2 students, each with examiners Trần Văn Bình and Phạm Thị Cúc]}",
            returns = "HTTP 200, code 1000, message \"Đã lưu phân công phản biện cho 2 sinh viên\"")
    void UTC011_batchAssign_twoChanged_returnCountMessage() throws Exception {
        given(examinerReviewService.batchAssignExaminers(eq(COUNCIL_ID), any(BatchAssignExaminersRequest.class))).willReturn(2);

        expectSuccess(send(put(BOARD_URL), "{\"items\": [" + batchItem(ASSIGNMENT_ID) + ", " + batchItem(ASSIGNMENT_ID_2) + "]}"),
                "Đã lưu phân công phản biện cho 2 sinh viên");

        BatchAssignExaminersRequest request = capturedBatch();
        assertThat(request.getItems()).hasSize(2);
        assertBatchItem(request.getItems().get(0), ASSIGNMENT_ID);
        assertBatchItem(request.getItems().get(1), ASSIGNMENT_ID_2);
    }

    // batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "batchAssignExaminers", type = Type.BOUNDARY,
            precondition = "Nguyễn Văn An already has examiners Trần Văn Bình and Phạm Thị Cúc",
            input = "councilPublicId = council HD01\n" +
                    "request = {items: [Nguyễn Văn An with the same examiners Trần Văn Bình and Phạm Thị Cúc]}",
            returns = "HTTP 200, code 1000, message \"Phân công phản biện không có thay đổi\"")
    void UTC012_batchAssign_noChange_returnNoChangeMessage() throws Exception {
        given(examinerReviewService.batchAssignExaminers(eq(COUNCIL_ID), any(BatchAssignExaminersRequest.class))).willReturn(0);

        expectSuccess(send(put(BOARD_URL), "{\"items\": [" + batchItem(ASSIGNMENT_ID) + "]}"),
                "Phân công phản biện không có thay đổi");

        BatchAssignExaminersRequest request = capturedBatch();
        assertThat(request.getItems()).hasSize(1);
        assertBatchItem(request.getItems().get(0), ASSIGNMENT_ID);
    }

    // batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "batchAssignExaminers", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {items: []}",
            exception = "Chưa có sinh viên nào để lưu phân công phản biện")
    void UTC013_batchAssign_emptyItems_returnValidationError() throws Exception {
        expectError(send(put(BOARD_URL), "{\"items\": []}"), ErrorCode.EXAMINER_BATCH_EMPTY);

        verifyNoInteractions(examinerReviewService);
    }

    // batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "batchAssignExaminers", type = Type.BOUNDARY,
            precondition = "Council HD01 is published and has 500 students waiting for examiner assignment",
            input = "councilPublicId = council HD01\n" +
                    "request = {items: [500 students]}",
            returns = "HTTP 200, code 1000, message \"Đã lưu phân công phản biện cho 500 sinh viên\"")
    void UTC014_batchAssign_500Items_returnCountMessage() throws Exception {
        given(examinerReviewService.batchAssignExaminers(eq(COUNCIL_ID), any(BatchAssignExaminersRequest.class))).willReturn(500);

        expectSuccess(send(put(BOARD_URL), batchBody(500)), "Đã lưu phân công phản biện cho 500 sinh viên");

        BatchAssignExaminersRequest request = capturedBatch();
        assertThat(request.getItems()).hasSize(500);
        assertBatchItem(request.getItems().get(0), new UUID(0L, 1));
        assertBatchItem(request.getItems().get(499), new UUID(0L, 500));
    }

    // batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "batchAssignExaminers", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {items: [501 students]}",
            exception = "Mỗi lần lưu phân công tối đa 500 sinh viên")
    void UTC015_batchAssign_501Items_returnValidationError() throws Exception {
        expectError(send(put(BOARD_URL), batchBody(501)), ErrorCode.EXAMINER_BATCH_TOO_LARGE);

        verifyNoInteractions(examinerReviewService);
    }

    // batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "batchAssignExaminers", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {items: [null]}",
            exception = "Danh sách phân công phản biện không được chứa phần tử rỗng")
    void UTC016_batchAssign_nullItem_returnValidationError() throws Exception {
        expectError(send(put(BOARD_URL), "{\"items\": [null]}"), ErrorCode.EXAMINER_BATCH_ITEM_NULL);

        verifyNoInteractions(examinerReviewService);
    }

    // batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "batchAssignExaminers", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {items: [{defenseAssignmentPublicId: null, examiners Trần Văn Bình and Phạm Thị Cúc}]}",
            exception = "Thiếu mã phân công sinh viên trong Hội đồng")
    void UTC017_batchAssign_assignmentIdMissing_returnValidationError() throws Exception {
        String item = "{\"councilMemberPublicId1\": \"" + MEMBER_1 + "\", \"councilMemberPublicId2\": \"" + MEMBER_2 + "\"}";
        expectError(send(put(BOARD_URL), "{\"items\": [" + item + "]}"), ErrorCode.DEFENSE_ASSIGNMENT_ID_NULL);

        verifyNoInteractions(examinerReviewService);
    }

    // batchAssignExaminers(UUID councilPublicId, BatchAssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "batchAssignExaminers", type = Type.ABNORMAL,
            precondition = "Council HD01 is published",
            input = "councilPublicId = council HD01\n" +
                    "request = {items: [Nguyễn Văn An, Nguyễn Văn An]}",
            exception = "Một sinh viên xuất hiện nhiều lần trong danh sách phân công phản biện")
    void UTC018_batchAssign_duplicateStudent_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.EXAMINER_BATCH_DUPLICATE_STUDENT))
                .given(examinerReviewService).batchAssignExaminers(eq(COUNCIL_ID), any(BatchAssignExaminersRequest.class));

        expectError(send(put(BOARD_URL), "{\"items\": [" + batchItem(ASSIGNMENT_ID) + ", " + batchItem(ASSIGNMENT_ID) + "]}"),
                ErrorCode.EXAMINER_BATCH_DUPLICATE_STUDENT);

        BatchAssignExaminersRequest request = capturedBatch();
        assertThat(request.getItems()).hasSize(2);
        assertBatchItem(request.getItems().get(0), ASSIGNMENT_ID);
        assertBatchItem(request.getItems().get(1), ASSIGNMENT_ID);
    }

    // ===== assignExaminers =====

    // assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "assignExaminers", type = Type.NORMAL,
            precondition = "Nguyễn Văn An has been assigned to published council HD01",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {councilMemberPublicId1: Trần Văn Bình, councilMemberPublicId2: Phạm Thị Cúc}",
            returns = "HTTP 200, code 1000, message \"Phân công Giảng viên phản biện thành công\"")
    void UTC019_assign_twoMembers_returnSuccess() throws Exception {
        expectSuccess(send(put(ASSIGN_URL),
                "{\"councilMemberPublicId1\": \"" + MEMBER_1 + "\", \"councilMemberPublicId2\": \"" + MEMBER_2 + "\"}"), MSG_ASSIGN);

        AssignExaminersRequest request = capturedAssign();
        assertThat(request.getCouncilMemberPublicId1()).isEqualTo(MEMBER_1);
        assertThat(request.getCouncilMemberPublicId2()).isEqualTo(MEMBER_2);
    }

    // assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "assignExaminers", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {councilMemberPublicId1: null, councilMemberPublicId2: Phạm Thị Cúc}",
            exception = "Chưa chọn Giảng viên phản biện 1")
    void UTC020_assign_member1Null_returnValidationError() throws Exception {
        expectError(send(put(ASSIGN_URL), "{\"councilMemberPublicId2\": \"" + MEMBER_2 + "\"}"), ErrorCode.EXAMINER_MEMBER_1_NULL);

        verifyNoInteractions(examinerReviewService);
    }

    // assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "assignExaminers", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {councilMemberPublicId1: Trần Văn Bình, councilMemberPublicId2: null}",
            exception = "Chưa chọn Giảng viên phản biện 2")
    void UTC021_assign_member2Null_returnValidationError() throws Exception {
        expectError(send(put(ASSIGN_URL), "{\"councilMemberPublicId1\": \"" + MEMBER_1 + "\"}"), ErrorCode.EXAMINER_MEMBER_2_NULL);

        verifyNoInteractions(examinerReviewService);
    }

    // assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Nguyễn Văn An has been assigned to published council HD01",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {councilMemberPublicId1: Trần Văn Bình, councilMemberPublicId2: Trần Văn Bình}",
            exception = "Hai Giảng viên phản biện phải là hai người khác nhau")
    void UTC022_assign_sameMember_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.EXAMINER_DUPLICATE))
                .given(examinerReviewService).assignExaminers(eq(ASSIGNMENT_ID), any(AssignExaminersRequest.class));

        expectError(send(put(ASSIGN_URL),
                        "{\"councilMemberPublicId1\": \"" + MEMBER_1 + "\", \"councilMemberPublicId2\": \"" + MEMBER_1 + "\"}"),
                ErrorCode.EXAMINER_DUPLICATE);

        AssignExaminersRequest request = capturedAssign();
        assertThat(request.getCouncilMemberPublicId1()).isEqualTo(MEMBER_1);
        assertThat(request.getCouncilMemberPublicId2()).isEqualTo(MEMBER_1);
    }

    // assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "Trần Văn Bình is the supervisor of the topic of Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {councilMemberPublicId1: Trần Văn Bình, councilMemberPublicId2: Phạm Thị Cúc}",
            exception = "Giảng viên phản biện không được là Giảng viên hướng dẫn (chính hoặc đồng hướng dẫn) của đề tài")
    void UTC023_assign_examinerIsSupervisor_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.EXAMINER_IS_SUPERVISOR))
                .given(examinerReviewService).assignExaminers(eq(ASSIGNMENT_ID), any(AssignExaminersRequest.class));

        expectError(send(put(ASSIGN_URL),
                        "{\"councilMemberPublicId1\": \"" + MEMBER_1 + "\", \"councilMemberPublicId2\": \"" + MEMBER_2 + "\"}"),
                ErrorCode.EXAMINER_IS_SUPERVISOR);

        AssignExaminersRequest request = capturedAssign();
        assertThat(request.getCouncilMemberPublicId1()).isEqualTo(MEMBER_1);
        assertThat(request.getCouncilMemberPublicId2()).isEqualTo(MEMBER_2);
    }

    // assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "assignExaminers", type = Type.ABNORMAL,
            precondition = "The current examiner of Nguyễn Văn An has already submitted the review sheet",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {councilMemberPublicId1: Trần Văn Bình, councilMemberPublicId2: Phạm Thị Cúc}",
            exception = "Không thể thay Giảng viên phản biện đã nộp phiếu chấm hoặc đã đưa ra quyết định")
    void UTC024_assign_examinerAlreadySubmitted_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.EXAMINER_CANNOT_BE_REPLACED))
                .given(examinerReviewService).assignExaminers(eq(ASSIGNMENT_ID), any(AssignExaminersRequest.class));

        expectError(send(put(ASSIGN_URL),
                        "{\"councilMemberPublicId1\": \"" + MEMBER_1 + "\", \"councilMemberPublicId2\": \"" + MEMBER_2 + "\"}"),
                ErrorCode.EXAMINER_CANNOT_BE_REPLACED);

        AssignExaminersRequest request = capturedAssign();
        assertThat(request.getCouncilMemberPublicId1()).isEqualTo(MEMBER_1);
        assertThat(request.getCouncilMemberPublicId2()).isEqualTo(MEMBER_2);
    }

    // ===== getMyExaminerAssignmentsOfCouncil =====

    // getMyExaminerAssignmentsOfCouncil(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC025", method = "getMyExaminerAssignmentsOfCouncil", type = Type.NORMAL,
            precondition = "The current lecturer reviews 2 students in council HD01",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, returns 2 review assignments")
    void UTC025_getMyOfCouncil_twoAssignments_returnList() throws Exception {
        given(examinerReviewService.getMyExaminerAssignmentsOfCouncil(COUNCIL_ID))
                .willReturn(List.of(myAssignment(STUDENT_NAME, 1), myAssignment("Lê Thị Dung", 2)));

        mockMvc.perform(get(MY_OF_COUNCIL_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME));

        verify(examinerReviewService).getMyExaminerAssignmentsOfCouncil(eq(COUNCIL_ID));
    }

    // getMyExaminerAssignmentsOfCouncil(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC026", method = "getMyExaminerAssignmentsOfCouncil", type = Type.BOUNDARY,
            precondition = "The current lecturer reviews no student in council HD01",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC026_getMyOfCouncil_noAssignment_returnEmptyList() throws Exception {
        given(examinerReviewService.getMyExaminerAssignmentsOfCouncil(COUNCIL_ID)).willReturn(List.of());

        mockMvc.perform(get(MY_OF_COUNCIL_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(examinerReviewService).getMyExaminerAssignmentsOfCouncil(eq(COUNCIL_ID));
    }

    // getMyExaminerAssignmentsOfCouncil(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC027", method = "getMyExaminerAssignmentsOfCouncil", type = Type.ABNORMAL,
            precondition = "No council in the system has the requested identifier",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC027_getMyOfCouncil_councilNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_FOUND)).given(examinerReviewService).getMyExaminerAssignmentsOfCouncil(COUNCIL_ID);

        expectError(mockMvc.perform(get(MY_OF_COUNCIL_URL)), ErrorCode.COUNCIL_NOT_FOUND);

        verify(examinerReviewService).getMyExaminerAssignmentsOfCouncil(eq(COUNCIL_ID));
    }

    // ===== getMyExaminerAssignments =====

    // getMyExaminerAssignments(String semesterId)
    @Test
    @UnitTestCase(id = "UTC028", method = "getMyExaminerAssignments", type = Type.NORMAL,
            precondition = "The current lecturer reviews 2 students in semester 12",
            input = "semesterId = \"12\"",
            returns = "HTTP 200, code 1000, returns 2 review assignments")
    void UTC028_getMyAssignments_twoAssignments_returnList() throws Exception {
        given(examinerReviewService.getMyExaminerAssignments("12"))
                .willReturn(List.of(myAssignment(STUDENT_NAME, 1), myAssignment("Lê Thị Dung", 2)));

        mockMvc.perform(get("/examiner-assignment/my").param("semesterId", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME));

        verify(examinerReviewService).getMyExaminerAssignments(eq("12"));
    }

    // getMyExaminerAssignments(String semesterId)
    @Test
    @UnitTestCase(id = "UTC029", method = "getMyExaminerAssignments", type = Type.BOUNDARY,
            precondition = "The current lecturer has no review assignment",
            input = "semesterId = null",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC029_getMyAssignments_noSemester_returnEmptyList() throws Exception {
        given(examinerReviewService.getMyExaminerAssignments(isNull())).willReturn(List.of());

        mockMvc.perform(get("/examiner-assignment/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(examinerReviewService).getMyExaminerAssignments(isNull());
    }

    // ===== scheduleExaminerReviewBatch =====

    // scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "scheduleExaminerReviewBatch", type = Type.NORMAL,
            precondition = "The current lecturer reviews Nguyễn Văn An and Lê Thị Dung in council HD01",
            input = "councilPublicId = council HD01\n" +
                    "request = {examinerAssignmentPublicIds: [2 review assignments], reviewDate: 2026-12-10, reviewStartTime: \"08:00\", reviewEndTime: \"10:00\", reviewLocation: \"P.201\"}",
            returns = "HTTP 200, code 1000, message \"Đã xếp lịch phản biện chung cho 2 sinh viên\"")
    void UTC030_schedule_twoStudents_returnCountMessage() throws Exception {
        given(examinerReviewService.scheduleExaminerReviewBatch(eq(COUNCIL_ID), any(ScheduleExaminerReviewBatchRequest.class)))
                .willReturn(2);

        expectSuccess(send(put(SCHEDULE_URL), scheduleBody("08:00", "10:00", LOCATION)),
                "Đã xếp lịch phản biện chung cho 2 sinh viên");

        ScheduleExaminerReviewBatchRequest request = capturedSchedule();
        assertSchedule(request, LocalTime.of(8, 0), LocalTime.of(10, 0));
        assertThat(request.getReviewNote()).isNull();
    }

    // scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {examinerAssignmentPublicIds: [], reviewDate: 2026-12-10, reviewStartTime: \"08:00\", reviewEndTime: \"10:00\", reviewLocation: \"P.201\"}",
            exception = "Vui lòng chọn ít nhất 1 sinh viên để xếp lịch phản biện")
    void UTC031_schedule_noStudent_returnValidationError() throws Exception {
        String body = "{\"examinerAssignmentPublicIds\": [], \"reviewDate\": \"2026-12-10\", \"reviewStartTime\": \"08:00\", "
                + "\"reviewEndTime\": \"10:00\", \"reviewLocation\": \"P.201\"}";
        expectError(send(put(SCHEDULE_URL), body), ErrorCode.REVIEW_STUDENTS_EMPTY);

        verifyNoInteractions(examinerReviewService);
    }

    // scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {examinerAssignmentPublicIds: [2 review assignments], reviewDate: null, reviewStartTime: \"08:00\", reviewEndTime: \"10:00\", reviewLocation: \"P.201\"}",
            exception = "Ngày phản biện không được để trống")
    void UTC032_schedule_dateNull_returnValidationError() throws Exception {
        String body = "{\"examinerAssignmentPublicIds\": [\"" + EXAMINER_ASSIGNMENT_ID + "\", \"" + EXAMINER_ASSIGNMENT_ID_2 + "\"], "
                + "\"reviewStartTime\": \"08:00\", \"reviewEndTime\": \"10:00\", \"reviewLocation\": \"P.201\"}";
        expectError(send(put(SCHEDULE_URL), body), ErrorCode.REVIEW_DATE_NULL);

        verifyNoInteractions(examinerReviewService);
    }

    // scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {examinerAssignmentPublicIds: [2 review assignments], reviewDate: 2026-12-10, reviewStartTime: \"08:00:00\", reviewEndTime: \"10:00\", reviewLocation: \"P.201\"}",
            exception = "Yêu cầu không hợp lệ")
    void UTC033_schedule_wrongTimeFormat_returnInvalidRequest() throws Exception {
        expectError(send(put(SCHEDULE_URL), scheduleBody("08:00:00", "10:00", LOCATION)), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(examinerReviewService);
    }

    // scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {examinerAssignmentPublicIds: [2 review assignments], reviewDate: 2026-12-10, reviewStartTime: \"08:00\", reviewEndTime: \"10:00\", reviewLocation: \"   \"}",
            exception = "Địa điểm phản biện không được để trống")
    void UTC034_schedule_locationBlank_returnValidationError() throws Exception {
        expectError(send(put(SCHEDULE_URL), scheduleBody("08:00", "10:00", "   ")), ErrorCode.REVIEW_LOCATION_EMPTY);

        verifyNoInteractions(examinerReviewService);
    }

    // scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "scheduleExaminerReviewBatch", type = Type.BOUNDARY,
            precondition = "The current lecturer reviews Nguyễn Văn An and Lê Thị Dung in council HD01",
            input = "councilPublicId = council HD01\n" +
                    "request = {examinerAssignmentPublicIds: [2 review assignments], reviewDate: 2026-12-10, reviewStartTime: \"08:00\", reviewEndTime: \"10:00\", reviewLocation: 255 characters}",
            returns = "HTTP 200, code 1000, message \"Đã xếp lịch phản biện chung cho 2 sinh viên\"")
    void UTC035_schedule_location255_returnCountMessage() throws Exception {
        given(examinerReviewService.scheduleExaminerReviewBatch(eq(COUNCIL_ID), any(ScheduleExaminerReviewBatchRequest.class)))
                .willReturn(2);

        expectSuccess(send(put(SCHEDULE_URL), scheduleBody("08:00", "10:00", "P".repeat(255))),
                "Đã xếp lịch phản biện chung cho 2 sinh viên");

        ScheduleExaminerReviewBatchRequest request = capturedSchedule();
        assertThat(request.getExaminerAssignmentPublicIds()).containsExactly(EXAMINER_ASSIGNMENT_ID, EXAMINER_ASSIGNMENT_ID_2);
        assertThat(request.getReviewLocation()).hasSize(255);
    }

    // scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {examinerAssignmentPublicIds: [2 review assignments], reviewDate: 2026-12-10, reviewStartTime: \"08:00\", reviewEndTime: \"10:00\", reviewLocation: 256 characters}",
            exception = "Địa điểm phản biện tối đa 255 ký tự")
    void UTC036_schedule_location256_returnValidationError() throws Exception {
        expectError(send(put(SCHEDULE_URL), scheduleBody("08:00", "10:00", "P".repeat(256))), ErrorCode.REVIEW_LOCATION_TOO_LONG);

        verifyNoInteractions(examinerReviewService);
    }

    // scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "The current lecturer reviews Nguyễn Văn An and Lê Thị Dung in council HD01",
            input = "councilPublicId = council HD01\n" +
                    "request = {examinerAssignmentPublicIds: [2 review assignments], reviewDate: 2026-12-10, reviewStartTime: \"10:00\", reviewEndTime: \"08:00\", reviewLocation: \"P.201\"}",
            exception = "Giờ bắt đầu phản biện phải trước giờ kết thúc")
    void UTC037_schedule_endBeforeStart_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.EXAMINER_REVIEW_TIME_INVALID))
                .given(examinerReviewService).scheduleExaminerReviewBatch(eq(COUNCIL_ID), any(ScheduleExaminerReviewBatchRequest.class));

        expectError(send(put(SCHEDULE_URL), scheduleBody("10:00", "08:00", LOCATION)), ErrorCode.EXAMINER_REVIEW_TIME_INVALID);

        assertSchedule(capturedSchedule(), LocalTime.of(10, 0), LocalTime.of(8, 0));
    }

    // scheduleExaminerReviewBatch(UUID councilPublicId, ScheduleExaminerReviewBatchRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "scheduleExaminerReviewBatch", type = Type.ABNORMAL,
            precondition = "The review time 2026-12-10 08:00 has already passed",
            input = "councilPublicId = council HD01\n" +
                    "request = {examinerAssignmentPublicIds: [2 review assignments], reviewDate: 2026-12-10, reviewStartTime: \"08:00\", reviewEndTime: \"10:00\", reviewLocation: \"P.201\"}",
            exception = "Lịch phản biện phải ở thời điểm chưa diễn ra")
    void UTC038_schedule_inPast_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.EXAMINER_REVIEW_IN_PAST))
                .given(examinerReviewService).scheduleExaminerReviewBatch(eq(COUNCIL_ID), any(ScheduleExaminerReviewBatchRequest.class));

        expectError(send(put(SCHEDULE_URL), scheduleBody("08:00", "10:00", LOCATION)), ErrorCode.EXAMINER_REVIEW_IN_PAST);

        assertSchedule(capturedSchedule(), LocalTime.of(8, 0), LocalTime.of(10, 0));
    }

    // ===== getMyEvaluation =====

    // getMyEvaluation(UUID examinerAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC039", method = "getMyEvaluation", type = Type.NORMAL,
            precondition = "The current lecturer is the assigned examiner 1 of Nguyễn Văn An",
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, returns the review form of \"Nguyễn Văn An\" with decision pending")
    void UTC039_getEvaluation_assignedExaminer_returnForm() throws Exception {
        given(examinerReviewService.getMyEvaluation(EXAMINER_ASSIGNMENT_ID)).willReturn(ExaminerEvaluationResponse.builder()
                .examinerAssignmentPublicId(EXAMINER_ASSIGNMENT_ID).examinerOrder(1).studentName(STUDENT_NAME)
                .decision(ExaminerDecision.PENDING).build());

        mockMvc.perform(get(EVALUATION_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.decision").value("PENDING"));

        verify(examinerReviewService).getMyEvaluation(eq(EXAMINER_ASSIGNMENT_ID));
    }

    // getMyEvaluation(UUID examinerAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC040", method = "getMyEvaluation", type = Type.ABNORMAL,
            precondition = "The current lecturer is not an assigned examiner of Nguyễn Văn An",
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An",
            exception = "Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này")
    void UTC040_getEvaluation_notAssigned_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.NOT_ASSIGNED_EXAMINER)).given(examinerReviewService).getMyEvaluation(EXAMINER_ASSIGNMENT_ID);

        expectError(mockMvc.perform(get(EVALUATION_URL)), ErrorCode.NOT_ASSIGNED_EXAMINER);

        verify(examinerReviewService).getMyEvaluation(eq(EXAMINER_ASSIGNMENT_ID));
    }

    // ===== exportMyEvaluation =====

    // exportMyEvaluation(UUID examinerAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC041", method = "exportMyEvaluation", type = Type.NORMAL,
            precondition = "The current lecturer is the assigned examiner of Nguyễn Văn An",
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An",
            returns = "HTTP 200, downloads the review sheet \"Phieu_phan_bien_Nguyen_Van_An.docx\"")
    void UTC041_export_assignedExaminer_returnDocxFile() throws Exception {
        byte[] fileContent = "noi dung phieu cham".getBytes(StandardCharsets.UTF_8);
        given(examinerReviewService.exportMyEvaluation(EXAMINER_ASSIGNMENT_ID)).willReturn(new RubricSheetFile(FILE_NAME, fileContent));

        mockMvc.perform(get(EVALUATION_URL + "/export"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, RubricSheetFile.DOCX_CONTENT_TYPE))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, startsWith("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(FILE_NAME)))
                .andExpect(content().bytes(fileContent));

        verify(examinerReviewService).exportMyEvaluation(eq(EXAMINER_ASSIGNMENT_ID));
    }

    // exportMyEvaluation(UUID examinerAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC042", method = "exportMyEvaluation", type = Type.ABNORMAL,
            precondition = "No review assignment in the system has the requested identifier",
            input = "examinerAssignmentPublicId = non-existent review assignment identifier",
            exception = "Không tìm thấy phân công phản biện")
    void UTC042_export_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.EXAMINER_ASSIGNMENT_NOT_FOUND))
                .given(examinerReviewService).exportMyEvaluation(EXAMINER_ASSIGNMENT_ID);

        expectError(mockMvc.perform(get(EVALUATION_URL + "/export")), ErrorCode.EXAMINER_ASSIGNMENT_NOT_FOUND);

        verify(examinerReviewService).exportMyEvaluation(eq(EXAMINER_ASSIGNMENT_ID));
    }

    // ===== saveEvaluation =====

    // saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC043", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "The current lecturer is the assigned examiner of Nguyễn Văn An",
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [{criteria 1, score 8.5}], generalComment: \"Báo cáo trình bày rõ ràng\", submit: false}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp phiếu chấm phản biện thành công\"")
    void UTC043_save_draft_returnDraftMessage() throws Exception {
        String body = "{\"criteriaScores\": [{\"criteriaPublicId\": \"" + CRITERIA_ID + "\", \"score\": 8.5}], "
                + "\"generalComment\": \"Báo cáo trình bày rõ ràng\", \"submit\": false}";
        expectSuccess(send(put(EVALUATION_URL), body), MSG_DRAFT);

        ExaminerEvaluationRequest request = capturedEvaluation();
        assertThat(request.isSubmit()).isFalse();
        assertThat(request.getGeneralComment()).isEqualTo("Báo cáo trình bày rõ ràng");
        assertThat(request.getCriteriaScores()).hasSize(1);
        assertThat(request.getCriteriaScores().get(0).getCriteriaPublicId()).isEqualTo(CRITERIA_ID);
        assertThat(request.getCriteriaScores().get(0).getScore()).isEqualByComparingTo(new BigDecimal("8.5"));
    }

    // saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC044", method = "saveEvaluation", type = Type.NORMAL,
            precondition = "The current lecturer is the assigned examiner of Nguyễn Văn An and has scored all criteria",
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đồng ý cho bảo vệ\", question1: \"Câu hỏi 1\", question2: \"Câu hỏi 2\", decision: APPROVED, submit: true}",
            returns = "HTTP 200, code 1000, message \"Nộp phiếu chấm phản biện thành công\"")
    void UTC044_save_submitApproved_returnSubmitMessage() throws Exception {
        String body = "{\"generalComment\": \"Đồng ý cho bảo vệ\", \"question1\": \"Câu hỏi 1\", \"question2\": \"Câu hỏi 2\", "
                + "\"decision\": \"APPROVED\", \"submit\": true}";
        expectSuccess(send(put(EVALUATION_URL), body), MSG_SUBMIT);

        ExaminerEvaluationRequest request = capturedEvaluation();
        assertThat(request.isSubmit()).isTrue();
        assertThat(request.getDecision()).isEqualTo(ExaminerDecision.APPROVED);
        assertThat(request.getGeneralComment()).isEqualTo("Đồng ý cho bảo vệ");
        assertThat(request.getQuestion1()).isEqualTo("Câu hỏi 1");
        assertThat(request.getQuestion2()).isEqualTo("Câu hỏi 2");
    }

    // saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC045", method = "saveEvaluation", type = Type.ABNORMAL,
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "request = {decision: \"ABC\", submit: false}",
            exception = "Yêu cầu không hợp lệ")
    void UTC045_save_unknownDecision_returnInvalidRequest() throws Exception {
        expectError(send(put(EVALUATION_URL), "{\"decision\": \"ABC\", \"submit\": false}"), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(examinerReviewService);
    }

    // saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC046", method = "saveEvaluation", type = Type.ABNORMAL,
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "request = {criteriaScores: [{criteriaPublicId: null, score 8.5}], submit: false}",
            exception = "Mã tiêu chí chấm không được để trống")
    void UTC046_save_criteriaIdNull_returnValidationError() throws Exception {
        expectError(send(put(EVALUATION_URL), "{\"criteriaScores\": [{\"score\": 8.5}], \"submit\": false}"),
                ErrorCode.EVALUATION_CRITERIA_ID_NULL);

        verifyNoInteractions(examinerReviewService);
    }

    // saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC047", method = "saveEvaluation", type = Type.BOUNDARY,
            precondition = "The current lecturer is the assigned examiner of Nguyễn Văn An",
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "request = {generalComment: 10000 characters, submit: false}",
            returns = "HTTP 200, code 1000, message \"Lưu nháp phiếu chấm phản biện thành công\"")
    void UTC047_save_comment10000_returnDraftMessage() throws Exception {
        expectSuccess(send(put(EVALUATION_URL), "{\"generalComment\": \"" + "A".repeat(10000) + "\", \"submit\": false}"), MSG_DRAFT);

        ExaminerEvaluationRequest request = capturedEvaluation();
        assertThat(request.isSubmit()).isFalse();
        assertThat(request.getGeneralComment()).hasSize(10000);
    }

    // saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC048", method = "saveEvaluation", type = Type.ABNORMAL,
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "request = {generalComment: 10001 characters, submit: false}",
            exception = "Nhận xét / câu hỏi tối đa 10000 ký tự")
    void UTC048_save_comment10001_returnValidationError() throws Exception {
        expectError(send(put(EVALUATION_URL), "{\"generalComment\": \"" + "A".repeat(10001) + "\", \"submit\": false}"),
                ErrorCode.EVALUATION_TEXT_TOO_LONG);

        verifyNoInteractions(examinerReviewService);
    }

    // saveEvaluation(UUID examinerAssignmentPublicId, ExaminerEvaluationRequest request)
    @Test
    @UnitTestCase(id = "UTC049", method = "saveEvaluation", type = Type.ABNORMAL,
            precondition = "The current lecturer is the assigned examiner of Nguyễn Văn An",
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "request = {generalComment: \"Đồng ý cho bảo vệ\", question1: null, question2: null, decision: APPROVED, submit: true}",
            exception = "Vui lòng nhập đủ Câu hỏi 1 và Câu hỏi 2 trước khi nộp phiếu phản biện")
    void UTC049_save_submitWithoutQuestions_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.EXAMINER_QUESTIONS_REQUIRED))
                .given(examinerReviewService).saveEvaluation(eq(EXAMINER_ASSIGNMENT_ID), any(ExaminerEvaluationRequest.class));

        expectError(send(put(EVALUATION_URL),
                        "{\"generalComment\": \"Đồng ý cho bảo vệ\", \"decision\": \"APPROVED\", \"submit\": true}"),
                ErrorCode.EXAMINER_QUESTIONS_REQUIRED);

        ExaminerEvaluationRequest request = capturedEvaluation();
        assertThat(request.isSubmit()).isTrue();
        assertThat(request.getDecision()).isEqualTo(ExaminerDecision.APPROVED);
        assertThat(request.getQuestion1()).isNull();
        assertThat(request.getQuestion2()).isNull();
    }

    // ===== uploadReviewFile =====

    // uploadReviewFile(UUID examinerAssignmentPublicId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC050", method = "uploadReviewFile", type = Type.NORMAL,
            precondition = "The current lecturer is the assigned examiner of Nguyễn Văn An",
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "file = \"nhan_xet.pdf\"",
            returns = "HTTP 200, code 1000, message \"Tải lên file nhận xét phản biện thành công\"")
    void UTC050_upload_pdf_returnSuccess() throws Exception {
        MockMultipartFile pdf = new MockMultipartFile("file", "nhan_xet.pdf", MediaType.APPLICATION_PDF_VALUE,
                "noi dung nhan xet".getBytes(StandardCharsets.UTF_8));

        expectSuccess(mockMvc.perform(multipart(UPLOAD_URL).file(pdf)), MSG_UPLOAD);

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(examinerReviewService).uploadReviewFile(eq(EXAMINER_ASSIGNMENT_ID), captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("nhan_xet.pdf");
    }

    // uploadReviewFile(UUID examinerAssignmentPublicId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC051", method = "uploadReviewFile", type = Type.ABNORMAL,
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "file = not sent",
            exception = "File import không được để trống")
    void UTC051_upload_fileMissing_returnFileEmpty() throws Exception {
        expectError(mockMvc.perform(multipart(UPLOAD_URL)), ErrorCode.FILE_EMPTY);

        verifyNoInteractions(examinerReviewService);
    }

    // uploadReviewFile(UUID examinerAssignmentPublicId, MultipartFile file)
    @Test
    @UnitTestCase(id = "UTC052", method = "uploadReviewFile", type = Type.ABNORMAL,
            precondition = "The current lecturer is the assigned examiner of Nguyễn Văn An",
            input = "examinerAssignmentPublicId = review assignment of Nguyễn Văn An\n" +
                    "file = \"nhan_xet.txt\"",
            exception = "File nhận xét phản biện chỉ chấp nhận định dạng PDF, DOC, DOCX")
    void UTC052_upload_txtFile_returnInvalidFormat() throws Exception {
        MockMultipartFile txt = new MockMultipartFile("file", "nhan_xet.txt", MediaType.TEXT_PLAIN_VALUE,
                "noi dung".getBytes(StandardCharsets.UTF_8));
        willThrow(new AppException(ErrorCode.REVIEW_FILE_INVALID_FORMAT))
                .given(examinerReviewService).uploadReviewFile(eq(EXAMINER_ASSIGNMENT_ID), any(MultipartFile.class));

        expectError(mockMvc.perform(multipart(UPLOAD_URL).file(txt)), ErrorCode.REVIEW_FILE_INVALID_FORMAT);

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(examinerReviewService).uploadReviewFile(eq(EXAMINER_ASSIGNMENT_ID), captor.capture());
        assertThat(captor.getValue().getOriginalFilename()).isEqualTo("nhan_xet.txt");
    }
}
