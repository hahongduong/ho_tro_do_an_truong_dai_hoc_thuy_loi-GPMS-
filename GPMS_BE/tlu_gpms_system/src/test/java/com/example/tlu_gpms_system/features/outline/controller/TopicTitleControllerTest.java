package com.example.tlu_gpms_system.features.outline.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleSubmitRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentTopicOverviewResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.TopicTitleHistoryResponse;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import com.example.tlu_gpms_system.features.outline.service.TopicTitleService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TopicTitleControllerTest {

    private static final UUID SEMESTER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID UNKNOWN_SEMESTER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID TOPIC_PUBLIC_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID UNKNOWN_TOPIC_ID = UUID.fromString("88888888-8888-8888-8888-888888888888");
    private static final UUID HISTORY_PUBLIC_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID UNKNOWN_HISTORY_ID = UUID.fromString("77777777-7777-7777-7777-777777777777");
    private static final UUID STUDENT_PUBLIC_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID LECTURER_PUBLIC_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");

    private static final String STUDENT_NAME = "Lê Trung Đức";
    private static final String LECTURER_NAME = "Nguyễn Văn An";
    private static final String INITIAL_TITLE = "Hệ thống quản lý đồ án tốt nghiệp";
    private static final String UPDATED_TITLE = "Hệ thống quản lý đồ án tốt nghiệp thông minh";

    @Mock
    TopicTitleService topicTitleService;

    @InjectMocks
    TopicTitleController topicTitleController;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(topicTitleController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private TopicTitleHistoryResponse historyResponse(String oldName, String newName, String status) {
        return TopicTitleHistoryResponse.builder()
                .publicId(HISTORY_PUBLIC_ID)
                .topicPublicId(TOPIC_PUBLIC_ID)
                .studentPublicId(STUDENT_PUBLIC_ID)
                .studentCode("2251172489")
                .studentName(STUDENT_NAME)
                .oldName(oldName)
                .newName(newName)
                .status(status)
                .canReview(true)
                .build();
    }

    private StudentTopicOverviewResponse overviewResponse(List<TopicTitleHistoryResponse> histories) {
        return StudentTopicOverviewResponse.builder()
                .topicPublicId(TOPIC_PUBLIC_ID)
                .officialName(INITIAL_TITLE)
                .currentStage("STAGE_2_TOPIC_CONFIRMED")
                .status("IN_PROGRESS")
                .lecturerPublicId(LECTURER_PUBLIC_ID)
                .lecturerName(LECTURER_NAME)
                .histories(histories)
                .build();
    }

    // ===== confirmInitialTitle =====

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC001", method = "confirmInitialTitle", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is eligible to submit the initial official topic title",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            returns = "HTTP 200, code 1000, message \"Gửi tên đề tài chính thức thành công\"")
    void UTC001_confirmInitialTitle_validRequest_returnSuccess() throws Exception {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName(INITIAL_TITLE)
                .build();

        mockMvc.perform(post("/topic/confirm-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi tên đề tài chính thức thành công"));

        ArgumentCaptor<TopicTitleSubmitRequest> captor = ArgumentCaptor.forClass(TopicTitleSubmitRequest.class);
        verify(topicTitleService).confirmInitialTitle(captor.capture());
        assertThat(captor.getValue().getNewName()).isEqualTo(INITIAL_TITLE);
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC002", method = "confirmInitialTitle", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức is eligible to submit the initial official topic title",
            input = "request = {newName: 500-character string}",
            returns = "HTTP 200, code 1000, message \"Gửi tên đề tài chính thức thành công\"")
    void UTC002_confirmInitialTitle_maxLength500_returnSuccess() throws Exception {
        String maxTitle = "A".repeat(500);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName(maxTitle)
                .build();

        mockMvc.perform(post("/topic/confirm-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi tên đề tài chính thức thành công"));

        ArgumentCaptor<TopicTitleSubmitRequest> captor = ArgumentCaptor.forClass(TopicTitleSubmitRequest.class);
        verify(topicTitleService).confirmInitialTitle(captor.capture());
        assertThat(captor.getValue().getNewName()).isEqualTo(maxTitle);
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC003", method = "confirmInitialTitle", type = Type.ABNORMAL,
            input = "request = {newName: \"   \"}",
            exception = "Tên đề tài không được để trống")
    void UTC003_confirmInitialTitle_blankNewName_returnValidationError() throws Exception {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("   ")
                .build();

        mockMvc.perform(post("/topic/confirm-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TOPIC_NAME_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TOPIC_NAME_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TOPIC_NAME_EMPTY.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC004", method = "confirmInitialTitle", type = Type.ABNORMAL,
            input = "request = {newName: 501-character string}",
            exception = "Tên đề tài không được vượt quá 500 ký tự")
    void UTC004_confirmInitialTitle_newNameExceeds500_returnValidationError() throws Exception {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("A".repeat(501))
                .build();

        mockMvc.perform(post("/topic/confirm-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC005", method = "confirmInitialTitle", type = Type.ABNORMAL,
            input = "request = malformed JSON body",
            exception = "Yêu cầu không hợp lệ")
    void UTC005_confirmInitialTitle_malformedJson_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/topic/confirm-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC006", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức already has a pending topic title confirmation request",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận")
    void UTC006_confirmInitialTitle_pendingRequestExists_returnConflictError() throws Exception {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName(INITIAL_TITLE)
                .build();
        willThrow(new AppException(ErrorCode.TOPIC_TITLE_PENDING_EXISTS))
                .given(topicTitleService).confirmInitialTitle(any(TopicTitleSubmitRequest.class));

        mockMvc.perform(post("/topic/confirm-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TOPIC_TITLE_PENDING_EXISTS.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TOPIC_TITLE_PENDING_EXISTS.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TOPIC_TITLE_PENDING_EXISTS.getMessage()));

        ArgumentCaptor<TopicTitleSubmitRequest> captor = ArgumentCaptor.forClass(TopicTitleSubmitRequest.class);
        verify(topicTitleService).confirmInitialTitle(captor.capture());
        assertThat(captor.getValue().getNewName()).isEqualTo(INITIAL_TITLE);
    }

    // ===== requestChangeTitle =====

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC007", method = "requestChangeTitle", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a confirmed topic title and is eligible to request a title change",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp thông minh\"}",
            returns = "HTTP 200, code 1000, message \"Gửi yêu cầu đổi tên đề tài thành công\"")
    void UTC007_requestChangeTitle_validRequest_returnSuccess() throws Exception {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName(UPDATED_TITLE)
                .build();

        mockMvc.perform(post("/topic/change-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi yêu cầu đổi tên đề tài thành công"));

        ArgumentCaptor<TopicTitleSubmitRequest> captor = ArgumentCaptor.forClass(TopicTitleSubmitRequest.class);
        verify(topicTitleService).requestChangeTitle(captor.capture());
        assertThat(captor.getValue().getNewName()).isEqualTo(UPDATED_TITLE);
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC008", method = "requestChangeTitle", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has a confirmed topic title and is eligible to request a title change",
            input = "request = {newName: 500-character string}",
            returns = "HTTP 200, code 1000, message \"Gửi yêu cầu đổi tên đề tài thành công\"")
    void UTC008_requestChangeTitle_maxLength500_returnSuccess() throws Exception {
        String maxTitle = "B".repeat(500);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName(maxTitle)
                .build();

        mockMvc.perform(post("/topic/change-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Gửi yêu cầu đổi tên đề tài thành công"));

        ArgumentCaptor<TopicTitleSubmitRequest> captor = ArgumentCaptor.forClass(TopicTitleSubmitRequest.class);
        verify(topicTitleService).requestChangeTitle(captor.capture());
        assertThat(captor.getValue().getNewName()).isEqualTo(maxTitle);
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "requestChangeTitle", type = Type.ABNORMAL,
            input = "request = {newName: \"\"}",
            exception = "Tên đề tài không được để trống")
    void UTC009_requestChangeTitle_emptyNewName_returnValidationError() throws Exception {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("")
                .build();

        mockMvc.perform(post("/topic/change-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TOPIC_NAME_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TOPIC_NAME_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TOPIC_NAME_EMPTY.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "requestChangeTitle", type = Type.ABNORMAL,
            input = "request = {newName: 501-character string}",
            exception = "Tên đề tài không được vượt quá 500 ký tự")
    void UTC010_requestChangeTitle_newNameExceeds500_returnValidationError() throws Exception {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("B".repeat(501))
                .build();

        mockMvc.perform(post("/topic/change-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "requestChangeTitle", type = Type.ABNORMAL,
            input = "request = missing body",
            exception = "Yêu cầu không hợp lệ")
    void UTC011_requestChangeTitle_missingBody_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/topic/change-title")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức already has the official topic title \"Hệ thống quản lý đồ án tốt nghiệp\"",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Tên đề tài mới trùng với tên đề tài hiện tại")
    void UTC012_requestChangeTitle_sameAsCurrentTitle_returnBadRequest() throws Exception {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName(INITIAL_TITLE)
                .build();
        willThrow(new AppException(ErrorCode.TOPIC_NEW_NAME_UNCHANGED))
                .given(topicTitleService).requestChangeTitle(any(TopicTitleSubmitRequest.class));

        mockMvc.perform(post("/topic/change-title")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TOPIC_NEW_NAME_UNCHANGED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TOPIC_NEW_NAME_UNCHANGED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TOPIC_NEW_NAME_UNCHANGED.getMessage()));

        ArgumentCaptor<TopicTitleSubmitRequest> captor = ArgumentCaptor.forClass(TopicTitleSubmitRequest.class);
        verify(topicTitleService).requestChangeTitle(captor.capture());
        assertThat(captor.getValue().getNewName()).isEqualTo(INITIAL_TITLE);
    }

    // ===== getMyTopicAndHistory =====

    // getMyTopicAndHistory(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC013", method = "getMyTopicAndHistory", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has topic \"Hệ thống quản lý đồ án tốt nghiệp\" with 1 history record in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "HTTP 200, code 1000, returns topic \"Hệ thống quản lý đồ án tốt nghiệp\" with 1 history record")
    void UTC013_getMyTopicAndHistory_validSemester_returnOverview() throws Exception {
        TopicTitleHistoryResponse history = historyResponse(null, INITIAL_TITLE, "APPROVED");
        given(topicTitleService.getMyTopicAndHistory(SEMESTER_ID))
                .willReturn(overviewResponse(List.of(history)));

        mockMvc.perform(get("/topic/my-title-history")
                        .param("semesterId", SEMESTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.officialName").value(INITIAL_TITLE))
                .andExpect(jsonPath("$.data.histories.length()").value(1))
                .andExpect(jsonPath("$.data.histories[0].newName").value(INITIAL_TITLE));

        verify(topicTitleService).getMyTopicAndHistory(eq(SEMESTER_ID));
    }

    // getMyTopicAndHistory(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC014", method = "getMyTopicAndHistory", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has a topic in the ongoing semester with no title history records",
            input = "semesterId = null",
            returns = "HTTP 200, code 1000, returns topic overview with an empty history list")
    void UTC014_getMyTopicAndHistory_nullSemester_returnOverviewWithEmptyHistory() throws Exception {
        given(topicTitleService.getMyTopicAndHistory(null))
                .willReturn(overviewResponse(Collections.emptyList()));

        mockMvc.perform(get("/topic/my-title-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.officialName").value(INITIAL_TITLE))
                .andExpect(jsonPath("$.data.histories.length()").value(0));

        verify(topicTitleService).getMyTopicAndHistory(isNull());
    }

    // getMyTopicAndHistory(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC015", method = "getMyTopicAndHistory", type = Type.ABNORMAL,
            input = "semesterId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC015_getMyTopicAndHistory_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/topic/my-title-history")
                        .param("semesterId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // getMyTopicAndHistory(UUID semesterId)
    @Test
    @UnitTestCase(id = "UTC016", method = "getMyTopicAndHistory", type = Type.ABNORMAL,
            precondition = "The specified semester does not exist in the system",
            input = "semesterId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC016_getMyTopicAndHistory_semesterNotFound_returnNotFound() throws Exception {
        given(topicTitleService.getMyTopicAndHistory(UNKNOWN_SEMESTER_ID))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        mockMvc.perform(get("/topic/my-title-history")
                        .param("semesterId", UNKNOWN_SEMESTER_ID.toString()))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(topicTitleService).getMyTopicAndHistory(eq(UNKNOWN_SEMESTER_ID));
    }

    // ===== getRequestsForSupervisor =====

    // getRequestsForSupervisor(UUID semesterId, TopicTitleChangeStatus status)
    @Test
    @UnitTestCase(id = "UTC017", method = "getRequestsForSupervisor", type = Type.NORMAL,
            precondition = "Supervisor Nguyễn Văn An has 1 pending title request from student Lê Trung Đức in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = PENDING",
            returns = "HTTP 200, code 1000, returns 1 title request of student \"Lê Trung Đức\"")
    void UTC017_getRequestsForSupervisor_validParams_returnRequestList() throws Exception {
        given(topicTitleService.getRequestsForSupervisor(SEMESTER_ID, TopicTitleChangeStatus.PENDING))
                .willReturn(List.of(historyResponse(null, INITIAL_TITLE, "PENDING")));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data[0].newName").value(INITIAL_TITLE));

        verify(topicTitleService).getRequestsForSupervisor(eq(SEMESTER_ID), eq(TopicTitleChangeStatus.PENDING));
    }

    // getRequestsForSupervisor(UUID semesterId, TopicTitleChangeStatus status)
    @Test
    @UnitTestCase(id = "UTC018", method = "getRequestsForSupervisor", type = Type.BOUNDARY,
            precondition = "Supervisor Nguyễn Văn An has no topic title requests in the ongoing semester",
            input = "semesterId = null\n" +
                    "status = null",
            returns = "HTTP 200, code 1000, returns an empty list of title requests")
    void UTC018_getRequestsForSupervisor_nullParams_returnEmptyList() throws Exception {
        given(topicTitleService.getRequestsForSupervisor(null, null))
                .willReturn(Collections.emptyList());

        mockMvc.perform(get("/topic/title-request"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(topicTitleService).getRequestsForSupervisor(isNull(), isNull());
    }

    // getRequestsForSupervisor(UUID semesterId, TopicTitleChangeStatus status)
    @Test
    @UnitTestCase(id = "UTC019", method = "getRequestsForSupervisor", type = Type.ABNORMAL,
            input = "semesterId = \"invalid-uuid\"\n" +
                    "status = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC019_getRequestsForSupervisor_invalidSemesterUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // getRequestsForSupervisor(UUID semesterId, TopicTitleChangeStatus status)
    @Test
    @UnitTestCase(id = "UTC020", method = "getRequestsForSupervisor", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "status = \"UNKNOWN\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC020_getRequestsForSupervisor_invalidStatusEnum_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", SEMESTER_ID.toString())
                        .param("status", "UNKNOWN"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // getRequestsForSupervisor(UUID semesterId, TopicTitleChangeStatus status)
    @Test
    @UnitTestCase(id = "UTC021", method = "getRequestsForSupervisor", type = Type.ABNORMAL,
            precondition = "The specified semester does not exist in the system",
            input = "semesterId = non-existent semester identifier\n" +
                    "status = PENDING",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC021_getRequestsForSupervisor_semesterNotFound_returnNotFound() throws Exception {
        given(topicTitleService.getRequestsForSupervisor(UNKNOWN_SEMESTER_ID, TopicTitleChangeStatus.PENDING))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        mockMvc.perform(get("/topic/title-request")
                        .param("semesterId", UNKNOWN_SEMESTER_ID.toString())
                        .param("status", "PENDING"))
                .andExpect(status().is(ErrorCode.SEMESTER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.SEMESTER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.SEMESTER_NOT_FOUND.getMessage()));

        verify(topicTitleService).getRequestsForSupervisor(eq(UNKNOWN_SEMESTER_ID), eq(TopicTitleChangeStatus.PENDING));
    }

    // ===== getTopicHistoryForSupervisor =====

    // getTopicHistoryForSupervisor(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC022", method = "getTopicHistoryForSupervisor", type = Type.NORMAL,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" of student Lê Trung Đức has 1 title history record",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            returns = "HTTP 200, code 1000, returns 1 title history record of student \"Lê Trung Đức\"")
    void UTC022_getTopicHistoryForSupervisor_validTopic_returnHistoryList() throws Exception {
        given(topicTitleService.getTopicHistoryForSupervisor(TOPIC_PUBLIC_ID))
                .willReturn(List.of(historyResponse(null, INITIAL_TITLE, "APPROVED")));

        mockMvc.perform(get("/topic/{topicPublicId}/title-history", TOPIC_PUBLIC_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data[0].newName").value(INITIAL_TITLE));

        verify(topicTitleService).getTopicHistoryForSupervisor(eq(TOPIC_PUBLIC_ID));
    }

    // getTopicHistoryForSupervisor(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC023", method = "getTopicHistoryForSupervisor", type = Type.BOUNDARY,
            precondition = "Topic \"Hệ thống quản lý đồ án tốt nghiệp\" has no title history records yet",
            input = "topicPublicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            returns = "HTTP 200, code 1000, returns an empty title history list")
    void UTC023_getTopicHistoryForSupervisor_noHistory_returnEmptyList() throws Exception {
        given(topicTitleService.getTopicHistoryForSupervisor(TOPIC_PUBLIC_ID))
                .willReturn(Collections.emptyList());

        mockMvc.perform(get("/topic/{topicPublicId}/title-history", TOPIC_PUBLIC_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(topicTitleService).getTopicHistoryForSupervisor(eq(TOPIC_PUBLIC_ID));
    }

    // getTopicHistoryForSupervisor(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC024", method = "getTopicHistoryForSupervisor", type = Type.ABNORMAL,
            input = "topicPublicId = \"invalid-uuid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC024_getTopicHistoryForSupervisor_invalidUuid_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/topic/{topicPublicId}/title-history", "invalid-uuid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // getTopicHistoryForSupervisor(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC025", method = "getTopicHistoryForSupervisor", type = Type.ABNORMAL,
            precondition = "The specified thesis topic does not exist in the system",
            input = "topicPublicId = non-existent topic identifier",
            exception = "Không tìm thấy đề tài đồ án")
    void UTC025_getTopicHistoryForSupervisor_topicNotFound_returnNotFound() throws Exception {
        given(topicTitleService.getTopicHistoryForSupervisor(UNKNOWN_TOPIC_ID))
                .willThrow(new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND));

        mockMvc.perform(get("/topic/{topicPublicId}/title-history", UNKNOWN_TOPIC_ID))
                .andExpect(status().is(ErrorCode.THESIS_TOPIC_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.THESIS_TOPIC_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.THESIS_TOPIC_NOT_FOUND.getMessage()));

        verify(topicTitleService).getTopicHistoryForSupervisor(eq(UNKNOWN_TOPIC_ID));
    }

    // ===== reviewTopicTitle =====

    // reviewTopicTitle(UUID publicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "reviewTopicTitle", type = Type.NORMAL,
            precondition = "Topic title request of student Lê Trung Đức is pending review by main supervisor Nguyễn Văn An",
            input = "publicId = title request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            returns = "HTTP 200, code 1000, message \"Xử lý yêu cầu tên đề tài thành công\"")
    void UTC026_reviewTopicTitle_approved_returnSuccess() throws Exception {
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                .decision(TopicTitleChangeStatus.APPROVED)
                .build();

        mockMvc.perform(put("/topic/title-request/{publicId}/review", HISTORY_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xử lý yêu cầu tên đề tài thành công"));

        ArgumentCaptor<TopicTitleReviewRequest> captor = ArgumentCaptor.forClass(TopicTitleReviewRequest.class);
        verify(topicTitleService).reviewTopicTitle(eq(HISTORY_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo(TopicTitleChangeStatus.APPROVED);
    }

    // reviewTopicTitle(UUID publicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "reviewTopicTitle", type = Type.NORMAL,
            precondition = "Topic title request of student Lê Trung Đức is pending review by main supervisor Nguyễn Văn An",
            input = "publicId = title request of student Lê Trung Đức\n" +
                    "request = {decision: REJECTED}",
            returns = "HTTP 200, code 1000, message \"Xử lý yêu cầu tên đề tài thành công\"")
    void UTC027_reviewTopicTitle_rejected_returnSuccess() throws Exception {
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                .decision(TopicTitleChangeStatus.REJECTED)
                .build();

        mockMvc.perform(put("/topic/title-request/{publicId}/review", HISTORY_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xử lý yêu cầu tên đề tài thành công"));

        ArgumentCaptor<TopicTitleReviewRequest> captor = ArgumentCaptor.forClass(TopicTitleReviewRequest.class);
        verify(topicTitleService).reviewTopicTitle(eq(HISTORY_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo(TopicTitleChangeStatus.REJECTED);
    }

    // reviewTopicTitle(UUID publicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "reviewTopicTitle", type = Type.ABNORMAL,
            input = "publicId = title request of student Lê Trung Đức\n" +
                    "request = {decision: null}",
            exception = "Vui lòng chọn quyết định phê duyệt hoặc từ chối")
    void UTC028_reviewTopicTitle_nullDecision_returnValidationError() throws Exception {
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                .decision(null)
                .build();

        mockMvc.perform(put("/topic/title-request/{publicId}/review", HISTORY_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TOPIC_TITLE_DECISION_NULL.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TOPIC_TITLE_DECISION_NULL.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TOPIC_TITLE_DECISION_NULL.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // reviewTopicTitle(UUID publicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "reviewTopicTitle", type = Type.ABNORMAL,
            input = "publicId = title request of student Lê Trung Đức\n" +
                    "request = {decision: \"INVALID\"}",
            exception = "Yêu cầu không hợp lệ")
    void UTC029_reviewTopicTitle_invalidDecisionEnum_returnInvalidRequest() throws Exception {
        mockMvc.perform(put("/topic/title-request/{publicId}/review", HISTORY_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"INVALID\"}"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // reviewTopicTitle(UUID publicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "reviewTopicTitle", type = Type.ABNORMAL,
            input = "publicId = \"invalid-uuid\"\n" +
                    "request = {decision: APPROVED}",
            exception = "Yêu cầu không hợp lệ")
    void UTC030_reviewTopicTitle_invalidPathUuid_returnInvalidRequest() throws Exception {
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                .decision(TopicTitleChangeStatus.APPROVED)
                .build();

        mockMvc.perform(put("/topic/title-request/{publicId}/review", "invalid-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(topicTitleService);
    }

    // reviewTopicTitle(UUID publicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "The specified topic title request does not exist in the system",
            input = "publicId = non-existent title request identifier\n" +
                    "request = {decision: APPROVED}",
            exception = "Không tìm thấy yêu cầu chốt/đổi tên đề tài")
    void UTC031_reviewTopicTitle_requestNotFound_returnNotFound() throws Exception {
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                .decision(TopicTitleChangeStatus.APPROVED)
                .build();
        willThrow(new AppException(ErrorCode.TOPIC_TITLE_HISTORY_NOT_FOUND))
                .given(topicTitleService).reviewTopicTitle(eq(UNKNOWN_HISTORY_ID), any(TopicTitleReviewRequest.class));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", UNKNOWN_HISTORY_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TOPIC_TITLE_HISTORY_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TOPIC_TITLE_HISTORY_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TOPIC_TITLE_HISTORY_NOT_FOUND.getMessage()));

        ArgumentCaptor<TopicTitleReviewRequest> captor = ArgumentCaptor.forClass(TopicTitleReviewRequest.class);
        verify(topicTitleService).reviewTopicTitle(eq(UNKNOWN_HISTORY_ID), captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo(TopicTitleChangeStatus.APPROVED);
    }

    // reviewTopicTitle(UUID publicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Topic title request of student Lê Trung Đức is pending review by main supervisor Nguyễn Văn An",
            input = "publicId = title request of student Lê Trung Đức\n" +
                    "request = {decision: PENDING}",
            exception = "Quyết định chỉ được nhận giá trị APPROVED hoặc REJECTED")
    void UTC032_reviewTopicTitle_pendingDecision_returnBadRequest() throws Exception {
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder()
                .decision(TopicTitleChangeStatus.PENDING)
                .build();
        willThrow(new AppException(ErrorCode.TOPIC_TITLE_DECISION_INVALID))
                .given(topicTitleService).reviewTopicTitle(eq(HISTORY_PUBLIC_ID), any(TopicTitleReviewRequest.class));

        mockMvc.perform(put("/topic/title-request/{publicId}/review", HISTORY_PUBLIC_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TOPIC_TITLE_DECISION_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TOPIC_TITLE_DECISION_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TOPIC_TITLE_DECISION_INVALID.getMessage()));

        ArgumentCaptor<TopicTitleReviewRequest> captor = ArgumentCaptor.forClass(TopicTitleReviewRequest.class);
        verify(topicTitleService).reviewTopicTitle(eq(HISTORY_PUBLIC_ID), captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo(TopicTitleChangeStatus.PENDING);
    }
}
