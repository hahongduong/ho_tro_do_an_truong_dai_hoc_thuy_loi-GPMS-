package com.example.tlu_gpms_system.features.notification.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.notification.dto.response.NotificationResponse;
import com.example.tlu_gpms_system.features.notification.entity.Notification;
import com.example.tlu_gpms_system.features.notification.mapper.NotificationMapping;
import com.example.tlu_gpms_system.features.notification.repository.NotificationRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter.DataWithMediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class NotificationServiceImplTest {

    @Mock
    NotificationRepository notificationRepository;
    @Mock
    AuthenticationService authenticationService;
    @Mock
    NotificationMapping notificationMapping;

    @InjectMocks
    NotificationServiceImpl notificationService;

    // ===== Helper dựng dữ liệu =====

    private Account account(Long id, String firstName, String lastName) {
        return Account.builder().id(id).firstName(firstName).lastName(lastName).build();
    }

    private Account studentDuc() {
        return account(1L, "Lê Trung", "Đức");
    }

    private Notification notification(Long id, String content, boolean read, Account owner) {
        Notification n = new Notification();
        n.setId(id);
        n.setContent(content);
        n.setRead(read);
        n.setCreatedAt(LocalDateTime.now());
        n.setAccount(owner);
        return n;
    }

    private NotificationResponse response(Long id, String message, boolean read) {
        return NotificationResponse.builder().id(id).message(message).read(read).build();
    }

    private void loginAs(Account account) {
        given(authenticationService.getAccountInfo()).willReturn(account);
    }

    private void sessionExpired() {
        given(authenticationService.getAccountInfo()).willThrow(new AppException(ErrorCode.UNAUTHORIZED));
    }

    // Danh sách kết nối SSE đang online nội bộ của service
    @SuppressWarnings("unchecked")
    private Map<Long, List<SseEmitter>> emitterMap() {
        return (Map<Long, List<SseEmitter>>) ReflectionTestUtils.getField(notificationService, "emitterMap");
    }

    // Đăng ký sẵn các kết nối (mock) cho một tài khoản
    private List<SseEmitter> registerOnline(Long accountId, SseEmitter... emitters) {
        List<SseEmitter> list = new CopyOnWriteArrayList<>(List.of(emitters));
        emitterMap().put(accountId, list);
        return list;
    }

    // Lấy toàn bộ phần dữ liệu của event SSE đã gửi qua một kết nối mock
    private Set<DataWithMediaType> capturedEvent(SseEmitter emitter) throws IOException {
        ArgumentCaptor<SseEmitter.SseEventBuilder> captor = ArgumentCaptor.forClass(SseEmitter.SseEventBuilder.class);
        verify(emitter).send(captor.capture());
        return captor.getValue().build();
    }

    // Ghép phần text (id:, event:, data:, comment) của event SSE
    private String eventText(Set<DataWithMediaType> parts) {
        return parts.stream()
                .filter(p -> p.getData() instanceof String)
                .map(p -> (String) p.getData())
                .collect(Collectors.joining());
    }

    private List<Object> eventPayloads(Set<DataWithMediaType> parts) {
        return parts.stream()
                .filter(p -> !(p.getData() instanceof String))
                .map(DataWithMediaType::getData)
                .collect(Collectors.toList());
    }

    private Notification capturedSavedNotification() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        return captor.getValue();
    }

    // ===== getNotification =====

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC001", method = "getNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in and has 2 notifications: \"Đề tài của bạn đã được duyệt\" (unread) and \"Lịch bảo vệ đã được công bố\" (read)",
            input = "isRead = null",
            returns = "The returned list contains both notifications of Lê Trung Đức, not filtered by read status")
    void UTC001_getNotification_isReadNull_returnAllNotifications() {
        Account duc = studentDuc();
        loginAs(duc);
        List<Notification> entities = List.of(
                notification(10L, "Đề tài của bạn đã được duyệt", false, duc),
                notification(11L, "Lịch bảo vệ đã được công bố", true, duc));
        List<NotificationResponse> responses = List.of(
                response(10L, "Đề tài của bạn đã được duyệt", false),
                response(11L, "Lịch bảo vệ đã được công bố", true));
        given(notificationRepository.findNotifications(eq(1L), isNull())).willReturn(entities);
        given(notificationMapping.toNotiListResponse(entities)).willReturn(responses);

        List<NotificationResponse> result = notificationService.getNotification(null);

        assertThat(result).hasSize(2);
        assertThat(result).extracting(NotificationResponse::getMessage)
                .containsExactly("Đề tài của bạn đã được duyệt", "Lịch bảo vệ đã được công bố");
        verify(notificationRepository).findNotifications(eq(1L), isNull());
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC002", method = "getNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in and has 1 unread notification \"Đề tài của bạn đã được duyệt\"",
            input = "isRead = false",
            returns = "Only unread notifications of Lê Trung Đức are returned: 1 notification \"Đề tài của bạn đã được duyệt\", marked as unread")
    void UTC002_getNotification_isReadFalse_returnUnreadOnly() {
        Account duc = studentDuc();
        loginAs(duc);
        List<Notification> entities = List.of(notification(10L, "Đề tài của bạn đã được duyệt", false, duc));
        List<NotificationResponse> responses = List.of(response(10L, "Đề tài của bạn đã được duyệt", false));
        given(notificationRepository.findNotifications(1L, false)).willReturn(entities);
        given(notificationMapping.toNotiListResponse(entities)).willReturn(responses);

        List<NotificationResponse> result = notificationService.getNotification(false);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getMessage()).isEqualTo("Đề tài của bạn đã được duyệt");
        assertThat(result.get(0).isRead()).isFalse();
        verify(notificationRepository).findNotifications(eq(1L), eq(false));
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC003", method = "getNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in and has 1 read notification \"Lịch bảo vệ đã được công bố\"",
            input = "isRead = true",
            returns = "Only read notifications of Lê Trung Đức are returned: 1 notification \"Lịch bảo vệ đã được công bố\", marked as read")
    void UTC003_getNotification_isReadTrue_returnReadOnly() {
        Account duc = studentDuc();
        loginAs(duc);
        List<Notification> entities = List.of(notification(11L, "Lịch bảo vệ đã được công bố", true, duc));
        List<NotificationResponse> responses = List.of(response(11L, "Lịch bảo vệ đã được công bố", true));
        given(notificationRepository.findNotifications(1L, true)).willReturn(entities);
        given(notificationMapping.toNotiListResponse(entities)).willReturn(responses);

        List<NotificationResponse> result = notificationService.getNotification(true);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getMessage()).isEqualTo("Lịch bảo vệ đã được công bố");
        assertThat(result.get(0).isRead()).isTrue();
        verify(notificationRepository).findNotifications(eq(1L), eq(true));
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC004", method = "getNotification", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức is logged in and has no notifications",
            input = "isRead = null",
            returns = "The returned list is empty")
    void UTC004_getNotification_noNotification_returnEmptyList() {
        loginAs(studentDuc());
        given(notificationRepository.findNotifications(eq(1L), isNull())).willReturn(List.of());
        given(notificationMapping.toNotiListResponse(List.of())).willReturn(List.of());

        List<NotificationResponse> result = notificationService.getNotification(null);

        assertThat(result).isEmpty();
        verify(notificationRepository).findNotifications(eq(1L), isNull());
    }

    // getNotification(Boolean isRead)
    @Test
    @UnitTestCase(id = "UTC005", method = "getNotification", type = Type.ABNORMAL,
            precondition = "The user's login session has expired",
            input = "isRead = null",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC005_getNotification_sessionExpired_throwAppException() {
        sessionExpired();

        assertThatThrownBy(() -> notificationService.getNotification(null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(notificationRepository, notificationMapping);
    }

    // ===== getConnection =====

    // getConnection()
    @Test
    @UnitTestCase(id = "UTC006", method = "getConnection", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in and has no open real-time connection",
            input = "N/A",
            returns = "A real-time connection with a 30-minute timeout is returned, and Lê Trung Đức is registered as online with exactly this connection")
    void UTC006_getConnection_firstConnection_registerOnline() {
        loginAs(studentDuc());

        SseEmitter result = notificationService.getConnection();

        assertThat(result).isNotNull();
        assertThat(result.getTimeout()).isEqualTo(30 * 60 * 1000L);
        assertThat(emitterMap().get(1L)).containsExactly(result);
    }

    // getConnection()
    @Test
    @UnitTestCase(id = "UTC007", method = "getConnection", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in and already has 1 open real-time connection (another browser tab)",
            input = "N/A",
            returns = "Lê Trung Đức now has 2 real-time connections: the old one is kept and the new one is added")
    void UTC007_getConnection_alreadyConnected_keepBothConnections() {
        loginAs(studentDuc());
        SseEmitter oldTab = mock(SseEmitter.class);
        registerOnline(1L, oldTab);

        SseEmitter result = notificationService.getConnection();

        assertThat(emitterMap().get(1L)).containsExactly(oldTab, result);
    }

    // getConnection()
    @Test
    @UnitTestCase(id = "UTC008", method = "getConnection", type = Type.ABNORMAL,
            precondition = "The user's login session has expired",
            input = "N/A",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC008_getConnection_sessionExpired_throwAppException() {
        sessionExpired();

        assertThatThrownBy(() -> notificationService.getConnection())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(emitterMap()).isEmpty();
    }

    // ===== pushNotification =====

    // pushNotification(String message, Account recipient)
    @Test
    @UnitTestCase(id = "UTC009", method = "pushNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is offline (no open real-time connection)",
            input = "message = \"Đề tài của bạn đã được duyệt\"\n" +
                    "recipient = student Lê Trung Đức",
            returns = "A notification \"Đề tài của bạn đã được duyệt\" is saved for Lê Trung Đức, marked as unread, with the creation time set to now. Nothing is sent in real time")
    void UTC009_pushNotification_recipientOffline_saveOnly() {
        Account duc = studentDuc();

        notificationService.pushNotification("Đề tài của bạn đã được duyệt", duc);

        Notification saved = capturedSavedNotification();
        assertThat(saved.getContent()).isEqualTo("Đề tài của bạn đã được duyệt");
        assertThat(saved.getAccount()).isSameAs(duc);
        assertThat(saved.isRead()).isFalse();
        assertThat(saved.getCreatedAt()).isCloseTo(LocalDateTime.now(), within(5, ChronoUnit.SECONDS));
        verifyNoInteractions(notificationMapping);
    }

    // pushNotification(String message, Account recipient)
    @Test
    @UnitTestCase(id = "UTC010", method = "pushNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is online with 2 open real-time connections",
            input = "message = \"Đề tài của bạn đã được duyệt\"\n" +
                    "recipient = student Lê Trung Đức",
            returns = "The notification \"Đề tài của bạn đã được duyệt\" is saved for Lê Trung Đức as unread, and both connections receive a \"notification\" event containing it")
    void UTC010_pushNotification_recipientOnline_sendToAllConnections() throws IOException {
        Account duc = studentDuc();
        SseEmitter tab1 = mock(SseEmitter.class);
        SseEmitter tab2 = mock(SseEmitter.class);
        registerOnline(1L, tab1, tab2);
        NotificationResponse res = response(null, "Đề tài của bạn đã được duyệt", false);
        given(notificationMapping.toNotiResponse(any(Notification.class))).willReturn(res);

        notificationService.pushNotification("Đề tài của bạn đã được duyệt", duc);

        Notification saved = capturedSavedNotification();
        assertThat(saved.getContent()).isEqualTo("Đề tài của bạn đã được duyệt");
        assertThat(saved.getAccount()).isSameAs(duc);
        assertThat(saved.isRead()).isFalse();
        verify(notificationMapping).toNotiResponse(saved);
        for (SseEmitter tab : List.of(tab1, tab2)) {
            Set<DataWithMediaType> event = capturedEvent(tab);
            assertThat(eventText(event)).contains("event:notification");
            assertThat(eventPayloads(event)).containsExactly(res);
        }
    }

    // pushNotification(String message, Account recipient)
    @Test
    @UnitTestCase(id = "UTC011", method = "pushNotification", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is online with 2 real-time connections; the first connection is broken",
            input = "message = \"Đề tài của bạn đã được duyệt\"\n" +
                    "recipient = student Lê Trung Đức",
            returns = "The notification is still saved; the broken connection is removed from Lê Trung Đức's online connections, and the remaining connection still receives the notification")
    void UTC011_pushNotification_brokenConnection_removeAndContinue() throws IOException {
        Account duc = studentDuc();
        SseEmitter broken = mock(SseEmitter.class);
        SseEmitter alive = mock(SseEmitter.class);
        willThrow(new IOException("Broken pipe")).given(broken).send(any(SseEmitter.SseEventBuilder.class));
        List<SseEmitter> connections = registerOnline(1L, broken, alive);
        NotificationResponse res = response(null, "Đề tài của bạn đã được duyệt", false);
        given(notificationMapping.toNotiResponse(any(Notification.class))).willReturn(res);

        notificationService.pushNotification("Đề tài của bạn đã được duyệt", duc);

        Notification saved = capturedSavedNotification();
        assertThat(saved.getContent()).isEqualTo("Đề tài của bạn đã được duyệt");
        assertThat(connections).containsExactly(alive);
        assertThat(eventPayloads(capturedEvent(alive))).containsExactly(res);
    }

    // pushNotification(String message, Account recipient)
    @Test
    @UnitTestCase(id = "UTC012", method = "pushNotification", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức is still listed as online but has 0 open real-time connections left",
            input = "message = \"Đề tài của bạn đã được duyệt\"\n" +
                    "recipient = student Lê Trung Đức",
            returns = "The notification \"Đề tài của bạn đã được duyệt\" is saved for Lê Trung Đức as unread. Nothing is sent in real time")
    void UTC012_pushNotification_emptyConnectionList_saveOnly() {
        Account duc = studentDuc();
        registerOnline(1L);

        notificationService.pushNotification("Đề tài của bạn đã được duyệt", duc);

        Notification saved = capturedSavedNotification();
        assertThat(saved.getContent()).isEqualTo("Đề tài của bạn đã được duyệt");
        assertThat(saved.getAccount()).isSameAs(duc);
        assertThat(saved.isRead()).isFalse();
        verifyNoInteractions(notificationMapping);
    }

    // ===== readNotification =====

    // readNotification()
    @Test
    @UnitTestCase(id = "UTC013", method = "readNotification", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is logged in and has unread notifications",
            input = "N/A",
            returns = "All notifications of Lê Trung Đức are marked as read")
    void UTC013_readNotification_loggedIn_markAllRead() {
        loginAs(studentDuc());

        notificationService.readNotification();

        verify(notificationRepository).updateNotification(eq(1L));
    }

    // readNotification()
    @Test
    @UnitTestCase(id = "UTC014", method = "readNotification", type = Type.ABNORMAL,
            precondition = "The user's login session has expired",
            input = "N/A",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC014_readNotification_sessionExpired_throwAppException() {
        sessionExpired();

        assertThatThrownBy(() -> notificationService.readNotification())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(notificationRepository, never()).updateNotification(anyLong());
    }

    // ===== deleteAllOfAccount =====

    // deleteAllOfAccount(Long accountId)
    @Test
    @UnitTestCase(id = "UTC015", method = "deleteAllOfAccount", type = Type.NORMAL,
            precondition = "Account of student Lê Trung Đức is about to be deleted and still has notifications",
            input = "accountId = account of student Lê Trung Đức",
            returns = "All notifications of Lê Trung Đức's account are deleted")
    void UTC015_deleteAllOfAccount_validAccount_deleteAll() {
        notificationService.deleteAllOfAccount(1L);

        verify(notificationRepository).deleteAllByAccountId(eq(1L));
    }

    // ===== heartbeat =====

    // heartbeat()
    @Test
    @UnitTestCase(id = "UTC016", method = "heartbeat", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức and lecturer Nguyễn Văn An are online, each with 1 real-time connection",
            input = "N/A",
            returns = "Every connection receives a \"ping\" keep-alive signal and all connections stay online")
    void UTC016_heartbeat_twoOnlineAccounts_pingAll() throws IOException {
        SseEmitter ducTab = mock(SseEmitter.class);
        SseEmitter anTab = mock(SseEmitter.class);
        registerOnline(1L, ducTab);
        registerOnline(2L, anTab);

        notificationService.heartbeat();

        assertThat(eventText(capturedEvent(ducTab))).contains(":ping");
        assertThat(eventText(capturedEvent(anTab))).contains(":ping");
        assertThat(emitterMap().get(1L)).containsExactly(ducTab);
        assertThat(emitterMap().get(2L)).containsExactly(anTab);
    }

    // heartbeat()
    @Test
    @UnitTestCase(id = "UTC017", method = "heartbeat", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is online with 2 real-time connections; the first connection is broken",
            input = "N/A",
            returns = "The broken connection is removed from Lê Trung Đức's online connections; the remaining connection receives the \"ping\" signal and stays online")
    void UTC017_heartbeat_brokenConnection_removeIt() throws IOException {
        SseEmitter broken = mock(SseEmitter.class);
        SseEmitter alive = mock(SseEmitter.class);
        willThrow(new IOException("Broken pipe")).given(broken).send(any(SseEmitter.SseEventBuilder.class));
        List<SseEmitter> connections = registerOnline(1L, broken, alive);

        notificationService.heartbeat();

        assertThat(connections).containsExactly(alive);
        assertThat(eventText(capturedEvent(alive))).contains(":ping");
    }

    // heartbeat()
    @Test
    @UnitTestCase(id = "UTC018", method = "heartbeat", type = Type.BOUNDARY,
            precondition = "No user is online",
            input = "N/A",
            returns = "Nothing is sent and no error occurs")
    void UTC018_heartbeat_noOnlineUser_doNothing() {
        notificationService.heartbeat();

        assertThat(emitterMap()).isEmpty();
        verifyNoInteractions(notificationRepository, authenticationService, notificationMapping);
    }
}
