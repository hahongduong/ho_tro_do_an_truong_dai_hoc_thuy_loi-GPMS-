package com.example.tlu_gpms_system.features.notification.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.notification.dto.response.NotificationResponse;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class NotificationControllerTest {

    private static final String UNREAD_MESSAGE = "Đề tài của bạn đã được duyệt";
    private static final String READ_MESSAGE = "Lịch bảo vệ đã được công bố";

    @Mock
    NotificationService notificationService;

    @InjectMocks
    NotificationController notificationController;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(notificationController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private NotificationResponse notificationResponse(Long id, String message, boolean read) {
        return NotificationResponse.builder()
                .id(id)
                .message(message)
                .read(read)
                .build();
    }

    private List<NotificationResponse> allNotifications() {
        return List.of(
                notificationResponse(10L, UNREAD_MESSAGE, false),
                notificationResponse(11L, READ_MESSAGE, true)
        );
    }

    // ===== getNotification =====

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC001", method = "getNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 2 notifications in the system: 1 unread and 1 read",
            input = "isRead = null",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách thông báo thành công\", returns 2 notifications")
    void UTC001_getNotification_nullIsRead_returnAllNotifications() throws Exception {
        given(notificationService.getNotification(null))
                .willReturn(allNotifications());

        mockMvc.perform(get("/notification"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách thông báo thành công"))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].message").value(UNREAD_MESSAGE))
                .andExpect(jsonPath("$.data[0].isRead").value(false))
                .andExpect(jsonPath("$.data[1].message").value(READ_MESSAGE))
                .andExpect(jsonPath("$.data[1].isRead").value(true));

        verify(notificationService).getNotification(isNull());
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC002", method = "getNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 1 unread notification \"Đề tài của bạn đã được duyệt\"",
            input = "isRead = false",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách thông báo thành công\", returns 1 unread notification")
    void UTC002_getNotification_isReadFalse_returnUnreadNotifications() throws Exception {
        given(notificationService.getNotification(false))
                .willReturn(List.of(notificationResponse(10L, UNREAD_MESSAGE, false)));

        mockMvc.perform(get("/notification")
                        .param("isRead", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách thông báo thành công"))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].message").value(UNREAD_MESSAGE))
                .andExpect(jsonPath("$.data[0].isRead").value(false));

        verify(notificationService).getNotification(eq(false));
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC003", method = "getNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 1 read notification \"Lịch bảo vệ đã được công bố\"",
            input = "isRead = true",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách thông báo thành công\", returns 1 read notification")
    void UTC003_getNotification_isReadTrue_returnReadNotifications() throws Exception {
        given(notificationService.getNotification(true))
                .willReturn(List.of(notificationResponse(11L, READ_MESSAGE, true)));

        mockMvc.perform(get("/notification")
                        .param("isRead", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách thông báo thành công"))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].message").value(READ_MESSAGE))
                .andExpect(jsonPath("$.data[0].isRead").value(true));

        verify(notificationService).getNotification(eq(true));
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC004", method = "getNotification", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has no notifications in the system",
            input = "isRead = null",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách thông báo thành công\", returns an empty list")
    void UTC004_getNotification_noNotifications_returnEmptyList() throws Exception {
        given(notificationService.getNotification(null))
                .willReturn(Collections.emptyList());

        mockMvc.perform(get("/notification"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách thông báo thành công"))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(notificationService).getNotification(isNull());
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC005", method = "getNotification", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has 2 notifications in the system: 1 unread and 1 read",
            input = "isRead = \"\"",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách thông báo thành công\", returns 2 notifications")
    void UTC005_getNotification_emptyIsReadParam_treatedAsNull() throws Exception {
        given(notificationService.getNotification(null))
                .willReturn(allNotifications());

        mockMvc.perform(get("/notification")
                        .param("isRead", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách thông báo thành công"))
                .andExpect(jsonPath("$.data.length()").value(2));

        // Chuỗi rỗng trên query param Boolean được Spring chuyển thành null trước khi gọi service
        verify(notificationService).getNotification(isNull());
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC006", method = "getNotification", type = Type.ABNORMAL,
            input = "isRead = \"invalid\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC006_getNotification_invalidBooleanParam_returnInvalidRequest() throws Exception {
        mockMvc.perform(get("/notification")
                        .param("isRead", "invalid"))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(notificationService);
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC007", method = "getNotification", type = Type.ABNORMAL,
            precondition = "The signed-in account does not exist or has been deactivated",
            input = "isRead = null",
            exception = "Tài khoản của bạn không tồn tại")
    void UTC007_getNotification_userNotFound_returnNotFound() throws Exception {
        given(notificationService.getNotification(null))
                .willThrow(new AppException(ErrorCode.USER_NOT_FOUND));

        mockMvc.perform(get("/notification"))
                .andExpect(status().is(ErrorCode.USER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.USER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.USER_NOT_FOUND.getMessage()));

        verify(notificationService).getNotification(isNull());
    }

    // ===== connectNotification =====

    // connectNotification()
    @Test
    @UnitTestCase(id = "UTC008", method = "connectNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is signed in and opens a real-time notification connection",
            input = "N/A",
            returns = "HTTP 200, opens an event stream with the initial \"connected\" event")
    void UTC008_connectNotification_validUser_returnEventStream() throws Exception {
        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
        emitter.send(SseEmitter.event().name("connected").data("to client 1"));
        given(notificationService.getConnection()).willReturn(emitter);

        MvcResult result = mockMvc.perform(get("/connection"))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();

        assertThat(result.getResponse().getContentType())
                .isNotNull()
                .contains(MediaType.TEXT_EVENT_STREAM_VALUE);
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("event:connected")
                .contains("to client 1");
        verify(notificationService).getConnection();
    }

    // connectNotification()
    @Test
    @UnitTestCase(id = "UTC009", method = "connectNotification", type = Type.ABNORMAL,
            precondition = "The signed-in account does not exist or has been deactivated",
            input = "N/A",
            exception = "Tài khoản của bạn không tồn tại")
    void UTC009_connectNotification_userNotFound_returnNotFound() throws Exception {
        given(notificationService.getConnection())
                .willThrow(new AppException(ErrorCode.USER_NOT_FOUND));

        mockMvc.perform(get("/connection"))
                .andExpect(status().is(ErrorCode.USER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.USER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.USER_NOT_FOUND.getMessage()));

        verify(notificationService).getConnection();
    }

    // ===== readNotification =====

    // readNotification()
    @Test
    @UnitTestCase(id = "UTC010", method = "readNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is signed in and has unread notifications",
            input = "N/A",
            returns = "HTTP 200, code 1000, message \"Đã đọc toàn bộ thông báo\"")
    void UTC010_readNotification_validUser_returnSuccess() throws Exception {
        mockMvc.perform(patch("/notification"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã đọc toàn bộ thông báo"));

        verify(notificationService).readNotification();
    }

    // readNotification()
    @Test
    @UnitTestCase(id = "UTC011", method = "readNotification", type = Type.ABNORMAL,
            precondition = "The signed-in account does not exist or has been deactivated",
            input = "N/A",
            exception = "Tài khoản của bạn không tồn tại")
    void UTC011_readNotification_userNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.USER_NOT_FOUND))
                .given(notificationService).readNotification();

        mockMvc.perform(patch("/notification"))
                .andExpect(status().is(ErrorCode.USER_NOT_FOUND.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.USER_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.USER_NOT_FOUND.getMessage()));

        verify(notificationService).readNotification();
    }
}
