package com.example.tlu_gpms_system.features.deadline.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineBatchUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineItemUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.InitSemesterDeadlinesRequest;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineGroupedResponse;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineResponse;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.service.SemesterDeadlineService;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DeadlineControllerTest {

    // Học kỳ 1 năm học 2025-2026 và học kỳ cũ Học kỳ 2 năm học 2024-2025
    private static final UUID SEMESTER_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-111111111111");
    private static final UUID OLD_SEMESTER_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-555555555555");
    // Mốc "Đăng kí giáo viên hướng dẫn" của học kỳ và khuôn mẫu tương ứng
    private static final UUID DEADLINE_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-666666666666");
    private static final UUID TEMPLATE_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-777777777777");

    private static final String MILESTONE_NAME = "Đăng kí giáo viên hướng dẫn";
    private static final LocalDateTime START = LocalDateTime.of(2025, 9, 8, 8, 0);
    private static final LocalDateTime END = LocalDateTime.of(2025, 9, 20, 17, 0);

    private static final String MSG_BATCH = "Cập nhật kế hoạch mốc thời hạn thành công";
    private static final String MSG_INIT = "Khởi tạo danh sách mốc thời hạn cho học kỳ thành công";

    @Mock
    SemesterDeadlineService semesterDeadlineService;

    @InjectMocks
    DeadlineController deadlineController;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(deadlineController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private DeadlineResponse milestone(String name, DeadlineStage stage, int order, LocalDateTime start, LocalDateTime end) {
        return DeadlineResponse.builder()
                .templateId(UUID.randomUUID())
                .name(name)
                .stage(stage)
                .orderIndex(order)
                .startDate(start)
                .endDate(end)
                .build();
    }

    // Bộ 9 mốc chuẩn: 3 mốc Giao nhận, 1 mốc Thực hiện, 5 mốc Đánh giá
    private DeadlineGroupedResponse grouped(LocalDateTime start, LocalDateTime end) {
        List<DeadlineResponse> giaoNhan = List.of(
                milestone(MILESTONE_NAME, DeadlineStage.GIAO_NHAN, 1, start, end),
                milestone("Hạn TBM chốt & gửi danh sách GVHD dự kiến", DeadlineStage.GIAO_NHAN, 2, start, end),
                milestone("Hạn sinh viên chỉnh sửa & nộp lại đề cương", DeadlineStage.GIAO_NHAN, 3, start, end));
        List<DeadlineResponse> thucHien = List.of(
                milestone("Hạn nộp báo cáo ĐATN & Phiếu theo dõi", DeadlineStage.THUC_HIEN, 1, start, end));
        List<DeadlineResponse> danhGia = IntStream.rangeClosed(1, 5)
                .mapToObj(i -> milestone("Mốc đánh giá " + i, DeadlineStage.DANH_GIA, i, start, end))
                .toList();
        return DeadlineGroupedResponse.builder()
                .giaoNhanDeadlines(giaoNhan)
                .thucHienDeadlines(thucHien)
                .danhGiaDeadlines(danhGia)
                .build();
    }

    // Body batch-update có 1 mốc đã lưu trước đó (theo deadlineId)
    private String batchBody(String startDate, String endDate) {
        return "{\"semesterId\": \"" + SEMESTER_ID + "\", \"deadlines\": [{"
                + "\"deadlineId\": \"" + DEADLINE_ID + "\", "
                + "\"startDate\": " + startDate + ", "
                + "\"endDate\": " + endDate + "}]}";
    }

    private String validBatchBody() {
        return batchBody("\"2025-09-08T08:00:00\"", "\"2025-09-20T17:00:00\"");
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private DeadlineBatchUpdateRequest capturedBatch() {
        ArgumentCaptor<DeadlineBatchUpdateRequest> captor = ArgumentCaptor.forClass(DeadlineBatchUpdateRequest.class);
        verify(semesterDeadlineService).batchUpdateDeadlines(captor.capture());
        return captor.getValue();
    }

    // Kiểm tra request batch-update chuyển xuống service đúng học kỳ, đúng mốc và đúng thời gian
    private void assertBatchItem(DeadlineBatchUpdateRequest request, LocalDateTime start, LocalDateTime end) {
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getDeadlines()).hasSize(1);
        DeadlineItemUpdateRequest item = request.getDeadlines().get(0);
        assertThat(item.getDeadlineId()).isEqualTo(DEADLINE_ID);
        assertThat(item.getStartDate()).isEqualTo(start);
        assertThat(item.getEndDate()).isEqualTo(end);
    }

    private InitSemesterDeadlinesRequest capturedInit() {
        ArgumentCaptor<InitSemesterDeadlinesRequest> captor = ArgumentCaptor.forClass(InitSemesterDeadlinesRequest.class);
        verify(semesterDeadlineService).initSemesterDeadlines(captor.capture());
        return captor.getValue();
    }

    // ===== getDeadlines =====

    // getDeadlines(String semesterId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getDeadlines", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has dates set for the milestones of all 3 stages",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns milestones in 3 groups: 3 Giao nhận, 1 Thực hiện, 5 Đánh giá")
    void UTC001_getDeadlines_validSemester_returnGroupedMilestones() throws Exception {
        given(semesterDeadlineService.getDeadlines(SEMESTER_ID.toString())).willReturn(grouped(START, END));

        mockMvc.perform(get("/api/v1/deadlines").param("semesterId", SEMESTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines.length()").value(3))
                .andExpect(jsonPath("$.data.thucHienDeadlines.length()").value(1))
                .andExpect(jsonPath("$.data.danhGiaDeadlines.length()").value(5))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[0].name").value(MILESTONE_NAME));

        verify(semesterDeadlineService).getDeadlines(eq(SEMESTER_ID.toString()));
    }

    // getDeadlines(String semesterId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getDeadlines", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has dates set for the milestones of all 3 stages",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns milestones in 3 groups via the second address /api/v1/milestones")
    void UTC002_getDeadlines_milestonesUrl_returnGroupedMilestones() throws Exception {
        given(semesterDeadlineService.getDeadlines(SEMESTER_ID.toString())).willReturn(grouped(START, END));

        mockMvc.perform(get("/api/v1/milestones").param("semesterId", SEMESTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines.length()").value(3))
                .andExpect(jsonPath("$.data.thucHienDeadlines.length()").value(1))
                .andExpect(jsonPath("$.data.danhGiaDeadlines.length()").value(5));

        verify(semesterDeadlineService).getDeadlines(eq(SEMESTER_ID.toString()));
    }

    // getDeadlines(String semesterId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getDeadlines", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 is new and no milestone dates have been set",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns all 9 milestones without start or end dates")
    void UTC003_getDeadlines_newSemester_returnMilestonesWithoutDates() throws Exception {
        given(semesterDeadlineService.getDeadlines(SEMESTER_ID.toString())).willReturn(grouped(null, null));

        mockMvc.perform(get("/api/v1/deadlines").param("semesterId", SEMESTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines.length()").value(3))
                .andExpect(jsonPath("$.data.thucHienDeadlines.length()").value(1))
                .andExpect(jsonPath("$.data.danhGiaDeadlines.length()").value(5))
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[0].startDate").doesNotExist())
                .andExpect(jsonPath("$.data.giaoNhanDeadlines[0].endDate").doesNotExist());

        verify(semesterDeadlineService).getDeadlines(eq(SEMESTER_ID.toString()));
    }

    // getDeadlines(String semesterId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getDeadlines", type = Type.ABNORMAL,
            input = "semesterId = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_getDeadlines_semesterMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/api/v1/deadlines")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterDeadlineService);
    }

    // getDeadlines(String semesterId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getDeadlines", type = Type.ABNORMAL,
            precondition = "The requested semester does not exist in the system",
            input = "semesterId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC005_getDeadlines_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(semesterDeadlineService).getDeadlines(SEMESTER_ID.toString());

        expectError(mockMvc.perform(get("/api/v1/deadlines").param("semesterId", SEMESTER_ID.toString())),
                ErrorCode.SEMESTER_NOT_FOUND);

        verify(semesterDeadlineService).getDeadlines(eq(SEMESTER_ID.toString()));
    }

    // ===== batchUpdateDeadlines =====

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC006", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Milestone \"Đăng kí giáo viên hướng dẫn\" of Học kỳ 1 năm học 2025-2026 has been saved before",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: 2025-09-08T08:00, endDate: 2025-09-20T17:00}]}",
            returns = "HTTP 200, code 1000, message \"Cập nhật kế hoạch mốc thời hạn thành công\"")
    void UTC006_batchUpdateDeadlines_validRequest_returnSuccess() throws Exception {
        mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBatchBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_BATCH));

        assertBatchItem(capturedBatch(), START, END);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC007", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Milestone \"Đăng kí giáo viên hướng dẫn\" of Học kỳ 1 năm học 2025-2026 has been saved before",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: 2025-09-08T08:00, endDate: 2025-09-20T17:00}]}",
            returns = "HTTP 200, code 1000, message \"Cập nhật kế hoạch mốc thời hạn thành công\" via /api/v1/milestones/batch-update")
    void UTC007_batchUpdateDeadlines_milestonesUrl_returnSuccess() throws Exception {
        mockMvc.perform(put("/api/v1/milestones/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBatchBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_BATCH));

        assertBatchItem(capturedBatch(), START, END);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC008", method = "batchUpdateDeadlines", type = Type.BOUNDARY,
            precondition = "Milestone \"Đăng kí giáo viên hướng dẫn\" of Học kỳ 1 năm học 2025-2026 has never been saved",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: [{templateId: template \"Đăng kí giáo viên hướng dẫn\", startDate: 2025-09-08T08:00, endDate: null}]}",
            returns = "HTTP 200, code 1000, message \"Cập nhật kế hoạch mốc thời hạn thành công\", the milestone is saved with no end time")
    void UTC008_batchUpdateDeadlines_firstSaveWithoutEndDate_returnSuccess() throws Exception {
        mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"" + SEMESTER_ID + "\", \"deadlines\": [{"
                                + "\"templateId\": \"" + TEMPLATE_ID + "\", "
                                + "\"startDate\": \"2025-09-08T08:00:00\", \"endDate\": null}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_BATCH));

        DeadlineBatchUpdateRequest request = capturedBatch();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getDeadlines()).hasSize(1);
        DeadlineItemUpdateRequest item = request.getDeadlines().get(0);
        assertThat(item.getDeadlineId()).isNull();
        assertThat(item.getTemplateId()).isEqualTo(TEMPLATE_ID);
        assertThat(item.getStartDate()).isEqualTo(START);
        assertThat(item.getEndDate()).isNull();
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            input = "request = {semesterId: null, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: 2025-09-08T08:00, endDate: 2025-09-20T17:00}]}",
            exception = "Vui lòng chọn học kỳ")
    void UTC009_batchUpdateDeadlines_semesterMissing_returnValidationError() throws Exception {
        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deadlines\": [{\"deadlineId\": \"" + DEADLINE_ID + "\", "
                                + "\"startDate\": \"2025-09-08T08:00:00\", \"endDate\": \"2025-09-20T17:00:00\"}]}")),
                ErrorCode.SEMESTER_PUBLIC_ID_REQUIRED);

        verifyNoInteractions(semesterDeadlineService);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: []}",
            exception = "Danh sách mốc thời hạn không được để trống")
    void UTC010_batchUpdateDeadlines_emptyList_returnValidationError() throws Exception {
        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"" + SEMESTER_ID + "\", \"deadlines\": []}")),
                ErrorCode.DEADLINE_LIST_EMPTY);

        verifyNoInteractions(semesterDeadlineService);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: null}",
            exception = "Danh sách mốc thời hạn không được để trống")
    void UTC011_batchUpdateDeadlines_listMissing_returnValidationError() throws Exception {
        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"" + SEMESTER_ID + "\"}")),
                ErrorCode.DEADLINE_LIST_EMPTY);

        verifyNoInteractions(semesterDeadlineService);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: null, endDate: 2025-09-20T17:00}]}",
            exception = "Thời gian bắt đầu không được để trống")
    void UTC012_batchUpdateDeadlines_itemStartDateMissing_returnValidationError() throws Exception {
        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchBody("null", "\"2025-09-20T17:00:00\""))),
                ErrorCode.START_DATE_REQUIRED);

        verifyNoInteractions(semesterDeadlineService);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: \"08/09/2025\", endDate: 2025-09-20T17:00}]}",
            exception = "Yêu cầu không hợp lệ")
    void UTC013_batchUpdateDeadlines_wrongDateFormat_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchBody("\"08/09/2025\"", "\"2025-09-20T17:00:00\""))),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterDeadlineService);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: 2025-09-08T08:00, endDate: 2025-09-20T17:00, status: \"DONE\"}]}",
            exception = "Yêu cầu không hợp lệ")
    void UTC014_batchUpdateDeadlines_unknownStatus_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"" + SEMESTER_ID + "\", \"deadlines\": [{"
                                + "\"deadlineId\": \"" + DEADLINE_ID + "\", "
                                + "\"startDate\": \"2025-09-08T08:00:00\", \"endDate\": \"2025-09-20T17:00:00\", "
                                + "\"status\": \"DONE\"}]}")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterDeadlineService);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            input = "request = {semesterId: \"abc\", deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: 2025-09-08T08:00, endDate: 2025-09-20T17:00}]}",
            exception = "Yêu cầu không hợp lệ")
    void UTC015_batchUpdateDeadlines_semesterNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"abc\", \"deadlines\": [{\"deadlineId\": \"" + DEADLINE_ID + "\", "
                                + "\"startDate\": \"2025-09-08T08:00:00\", \"endDate\": \"2025-09-20T17:00:00\"}]}")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterDeadlineService);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            input = "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC016_batchUpdateDeadlines_bodyMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update").contentType(MediaType.APPLICATION_JSON)),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterDeadlineService);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "The start time of milestone \"Đăng kí giáo viên hướng dẫn\" is after its end time",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: 2025-09-20T17:00, endDate: 2025-09-08T08:00}]}",
            exception = "Thời gian bắt đầu phải trước hoặc bằng thời gian kết thúc")
    void UTC017_batchUpdateDeadlines_startAfterEnd_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEADLINE_INVALID_DATE_RANGE))
                .given(semesterDeadlineService).batchUpdateDeadlines(any(DeadlineBatchUpdateRequest.class));

        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchBody("\"2025-09-20T17:00:00\"", "\"2025-09-08T08:00:00\""))),
                ErrorCode.DEADLINE_INVALID_DATE_RANGE);

        assertBatchItem(capturedBatch(), END, START);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 runs from 2025-09-01 to 2026-01-15",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: 2025-08-01T08:00, endDate: 2025-09-20T17:00}]}",
            exception = "Thời gian của mốc phải nằm trong khoảng thời gian của học kỳ")
    void UTC018_batchUpdateDeadlines_outsideSemester_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEADLINE_OUT_OF_SEMESTER_RANGE))
                .given(semesterDeadlineService).batchUpdateDeadlines(any(DeadlineBatchUpdateRequest.class));

        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchBody("\"2025-08-01T08:00:00\"", "\"2025-09-20T17:00:00\""))),
                ErrorCode.DEADLINE_OUT_OF_SEMESTER_RANGE);

        assertBatchItem(capturedBatch(), LocalDateTime.of(2025, 8, 1, 8, 0), END);
    }

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Milestone \"Đăng kí giáo viên hướng dẫn\" belongs to Học kỳ 2 năm học 2024-2025, not the chosen semester",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: 2025-09-08T08:00, endDate: 2025-09-20T17:00}]}",
            exception = "Mốc thời hạn không thuộc học kỳ được chỉ định")
    void UTC019_batchUpdateDeadlines_milestoneOfOtherSemester_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEADLINE_SEMESTER_MISMATCH))
                .given(semesterDeadlineService).batchUpdateDeadlines(any(DeadlineBatchUpdateRequest.class));

        expectError(mockMvc.perform(put("/api/v1/deadlines/batch-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBatchBody())),
                ErrorCode.DEADLINE_SEMESTER_MISMATCH);

        assertBatchItem(capturedBatch(), START, END);
    }

    // ===== initSemester =====

    // initSemester(InitSemesterDeadlinesRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "initSemester", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is a new semester",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, copyFromSemesterId: null}",
            returns = "HTTP 200, code 1000, message \"Khởi tạo danh sách mốc thời hạn cho học kỳ thành công\"")
    void UTC020_initSemester_validRequest_returnSuccess() throws Exception {
        mockMvc.perform(post("/api/v1/deadlines/init-semester")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"" + SEMESTER_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_INIT));

        InitSemesterDeadlinesRequest request = capturedInit();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getCopyFromSemesterId()).isNull();
    }

    // initSemester(InitSemesterDeadlinesRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "initSemester", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is a new semester; Học kỳ 2 năm học 2024-2025 already has milestones",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, copyFromSemesterId: Học kỳ 2 năm học 2024-2025}",
            returns = "HTTP 200, code 1000, message \"Khởi tạo danh sách mốc thời hạn cho học kỳ thành công\", both semesters are passed on")
    void UTC021_initSemester_copyFromOldSemester_returnSuccess() throws Exception {
        mockMvc.perform(post("/api/v1/deadlines/init-semester")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"" + SEMESTER_ID + "\", \"copyFromSemesterId\": \"" + OLD_SEMESTER_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_INIT));

        InitSemesterDeadlinesRequest request = capturedInit();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getCopyFromSemesterId()).isEqualTo(OLD_SEMESTER_ID);
    }

    // initSemester(InitSemesterDeadlinesRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "initSemester", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is a new semester",
            input = "request = {semesterId: Học kỳ 1 năm học 2025-2026, copyFromSemesterId: null}",
            returns = "HTTP 200, code 1000, message \"Khởi tạo danh sách mốc thời hạn cho học kỳ thành công\" via /api/v1/milestones/init-semester")
    void UTC022_initSemester_milestonesUrl_returnSuccess() throws Exception {
        mockMvc.perform(post("/api/v1/milestones/init-semester")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"" + SEMESTER_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_INIT));

        InitSemesterDeadlinesRequest request = capturedInit();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getCopyFromSemesterId()).isNull();
    }

    // initSemester(InitSemesterDeadlinesRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "initSemester", type = Type.ABNORMAL,
            input = "request = {semesterId: null, copyFromSemesterId: null}",
            exception = "Vui lòng chọn học kỳ")
    void UTC023_initSemester_semesterMissing_returnValidationError() throws Exception {
        expectError(mockMvc.perform(post("/api/v1/deadlines/init-semester")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")),
                ErrorCode.SEMESTER_PUBLIC_ID_REQUIRED);

        verifyNoInteractions(semesterDeadlineService);
    }

    // initSemester(InitSemesterDeadlinesRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "initSemester", type = Type.ABNORMAL,
            input = "request = {semesterId: \"abc\", copyFromSemesterId: null}",
            exception = "Yêu cầu không hợp lệ")
    void UTC024_initSemester_semesterNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post("/api/v1/deadlines/init-semester")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesterId\": \"abc\"}")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterDeadlineService);
    }

    // initSemester(InitSemesterDeadlinesRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "initSemester", type = Type.ABNORMAL,
            input = "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC025_initSemester_bodyMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post("/api/v1/deadlines/init-semester").contentType(MediaType.APPLICATION_JSON)),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(semesterDeadlineService);
    }
}
