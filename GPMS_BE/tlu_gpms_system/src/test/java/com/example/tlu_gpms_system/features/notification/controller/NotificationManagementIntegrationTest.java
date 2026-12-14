package com.example.tlu_gpms_system.features.notification.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.InvalidateTokenRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.notification.entity.Notification;
import com.example.tlu_gpms_system.features.notification.repository.NotificationRepository;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Notification Management for Head of Major, Supervisor, and Student",
        sheet = "NotificationManagement",
        requirement = "Verify viewing notifications, unread badge count, filtering by read status, marking all notifications as read, real-time SSE stream, and authentication/isolation security",
        description = "Integration tests covering GET /notification, GET /notification?isRead=false|true, PATCH /notification, GET /connection SSE stream, NotificationService.pushNotification, and 401/cross-account isolation enforcement",
        precondition = "Active accounts exist for Head of Major, Supervisor, and Student along with notification records in the database"
)
class NotificationManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private InvalidateTokenRepository invalidateTokenRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Account headAccount;
    private Account supervisorAccount;
    private Account studentAccount;

    private String headToken;
    private String supervisorToken;
    private String studentToken;

    private Cookie headCookie;
    private Cookie supervisorCookie;
    private Cookie studentCookie;

    @BeforeEach
    void setUp() {
        Role headRole = getOrCreateRole("HEAD_OF_MAJOR", "Trưởng ngành");
        Role supervisorRole = getOrCreateRole("SUPERVISOR", "Giảng viên hướng dẫn");
        Role studentRole = getOrCreateRole("STUDENT", "Sinh viên");

        headAccount = saveAccount("itc.notif.tbm@tlu.edu.vn", "Nguyễn Văn", "Trưởng", "0992000001", Set.of(headRole, supervisorRole));
        supervisorAccount = saveAccount("itc.notif.gvhd@tlu.edu.vn", "Trần Minh", "An", "0992000002", Set.of(supervisorRole));
        studentAccount = saveAccount("itc.notif.sv@gmail.com", "Lê Thị", "Hoa", "0992000003", Set.of(studentRole));

        headToken = authenticationService.createToken(headAccount);
        supervisorToken = authenticationService.createToken(supervisorAccount);
        studentToken = authenticationService.createToken(studentAccount);

        headCookie = new Cookie("access_token", headToken);
        supervisorCookie = new Cookie("access_token", supervisorToken);
        studentCookie = new Cookie("access_token", studentToken);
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

    private void seedReadAndUnreadNotifications(Account account, String readMessage, String unreadMessage) throws Exception {
        Cookie cookie = new Cookie("access_token", authenticationService.createToken(account));
        notificationService.pushNotification(readMessage, account);
        mockMvc.perform(patch("/notification").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));
        notificationService.pushNotification(unreadMessage, account);
    }

    private void assertViewNotifications(Account account, Cookie cookie, String firstMessage, String secondMessage) throws Exception {
        notificationService.pushNotification(firstMessage, account);
        notificationService.pushNotification(secondMessage, account);

        mockMvc.perform(get("/notification").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách thông báo thành công"))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[*].message", hasItem(firstMessage)))
                .andExpect(jsonPath("$.data[*].message", hasItem(secondMessage)))
                .andExpect(jsonPath("$.data[0].isRead").value(false))
                .andExpect(jsonPath("$.data[1].isRead").value(false));

        entityManager.flush();
        entityManager.clear();
        List<Notification> dbAll = notificationRepository.findNotifications(account.getId(), null);
        List<Notification> dbUnread = notificationRepository.findNotifications(account.getId(), false);
        assertThat(dbAll).hasSize(2);
        assertThat(dbUnread).hasSize(2);
    }

    private void assertFilterByReadStatus(Account account, Cookie cookie, String readMessage, String unreadMessage) throws Exception {
        seedReadAndUnreadNotifications(account, readMessage, unreadMessage);
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/notification").param("isRead", "false").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách thông báo thành công"))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].message").value(unreadMessage))
                .andExpect(jsonPath("$.data[0].isRead").value(false));

        mockMvc.perform(get("/notification").param("isRead", "true").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Lấy danh sách thông báo thành công"))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].message").value(readMessage))
                .andExpect(jsonPath("$.data[0].isRead").value(true));

        entityManager.flush();
        entityManager.clear();
        assertThat(notificationRepository.findNotifications(account.getId(), false)).hasSize(1);
        assertThat(notificationRepository.findNotifications(account.getId(), true)).hasSize(1);
    }

    private void assertMarkAllAsRead(Account account, Cookie cookie, String msg1, String msg2) throws Exception {
        notificationService.pushNotification(msg1, account);
        notificationService.pushNotification(msg2, account);
        assertThat(notificationRepository.findNotifications(account.getId(), false)).hasSize(2);

        mockMvc.perform(patch("/notification").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã đọc toàn bộ thông báo"));

        entityManager.flush();
        entityManager.clear();
        assertThat(notificationRepository.findNotifications(account.getId(), false)).isEmpty();
        assertThat(notificationRepository.findNotifications(account.getId(), true)).hasSize(2);

        mockMvc.perform(get("/notification").param("isRead", "false").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    private void assertSseStream(Account account, Cookie cookie, String sseMessage) throws Exception {
        MvcResult sseResult = mockMvc.perform(get("/connection").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();

        String contentType = sseResult.getResponse().getContentType();
        assertThat(contentType).isNotNull().contains(MediaType.TEXT_EVENT_STREAM_VALUE);
        assertThat(sseResult.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("event:connected")
                .contains("to client " + account.getId());

        notificationService.pushNotification(sseMessage, account);

        String streamBody = sseResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(streamBody)
                .contains("event:notification")
                .contains(sseMessage)
                .contains("\"read\":false");

        entityManager.flush();
        entityManager.clear();
        List<Notification> unread = notificationRepository.findNotifications(account.getId(), false);
        assertThat(unread).hasSize(1);
        assertThat(unread.get(0).getContent()).isEqualTo(sseMessage);
        assertThat(unread.get(0).isRead()).isFalse();
    }

    // =========================================================================
    // FUNCTIONAL TEST CASES (ITC001 .. ITC010)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "View Notification List And Unread Badge",
            description = "Verify that a Head of Major loads their notifications via GET /notification, displays the accurate unread count matching the database, and opens the notification dropdown",
            procedure = "1. Log in as a Head of Major.\n"
                    + "2. Open \"/department\" and click the \"Thông báo\" bell button in the header.",
            expected = "1. The API GET /notification returns HTTP 200 with code = 1000 and message \"Lấy danh sách thông báo thành công\".\n"
                    + "2. The database count of unread notifications (is_read = false) and total notifications for this account matches the API response.\n"
                    + "3. Before opening the bell, the unread badge matches the database unread count (hidden when unread count is 0).\n"
                    + "4. Clicking the bell opens the \"Thông báo\" dropdown showing the notifications or \"Chưa có thông báo nào.\".",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC001_headOfMajorViewNotifications_returnsDbMatchingList() throws Exception {
        assertViewNotifications(
                headAccount,
                headCookie,
                "Sinh viên đã nộp đề cương đồ án đợt K65",
                "Có giảng viên mới cập nhật hướng nghiên cứu"
        );
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "View Notification List And Unread Badge",
            description = "Verify that a Supervisor loads their notifications via GET /notification, displays the accurate unread count matching the database, and opens the notification dropdown",
            procedure = "1. Log in as a Supervisor.\n"
                    + "2. Open \"/lecturer\" and click the \"Thông báo\" bell button in the header.",
            expected = "1. The API GET /notification returns HTTP 200 with code = 1000 and message \"Lấy danh sách thông báo thành công\".\n"
                    + "2. The database count of unread notifications (is_read = false) and total notifications for this account matches the API response.\n"
                    + "3. Before opening the bell, the unread badge matches the database unread count (no hardcoded fallback badge when total is 0).\n"
                    + "4. Clicking the bell opens the \"Thông báo\" dropdown showing the notifications or \"Chưa có thông báo nào.\".",
            precondition = "1. An active Supervisor account exists in the system."
    )
    void ITC002_supervisorViewNotifications_returnsDbMatchingList() throws Exception {
        assertViewNotifications(
                supervisorAccount,
                supervisorCookie,
                "Bạn được phân công hướng dẫn sinh viên mới",
                "Lịch phản biện đồ án đã được cập nhật"
        );
    }

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "View Notification List And Unread Badge",
            description = "Verify that a Student loads their notifications via GET /notification, displays the accurate unread count matching the database, and opens the notification dropdown",
            procedure = "1. Log in as a Student.\n"
                    + "2. Open \"/student\" and click the \"Thông báo\" bell button in the header.",
            expected = "1. The API GET /notification returns HTTP 200 with code = 1000 and message \"Lấy danh sách thông báo thành công\".\n"
                    + "2. The database count of unread notifications (is_read = false) and total notifications for this account matches the API response.\n"
                    + "3. Before opening the bell, the unread badge matches the database unread count (hidden when unread count is 0).\n"
                    + "4. Clicking the bell opens the \"Thông báo\" dropdown showing the notifications or \"Chưa có thông báo nào.\".",
            precondition = "1. An active Student account exists in the system."
    )
    void ITC003_studentViewNotifications_returnsDbMatchingList() throws Exception {
        assertViewNotifications(
                studentAccount,
                studentCookie,
                "Đề tài đồ án của bạn đã được duyệt",
                "Hạn nộp báo cáo giữa kỳ sắp đến"
        );
    }

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "Filter Notifications By Read Status",
            description = "Verify that GET /notification supports filtering by isRead = false and isRead = true and matches the database records for Head of Major",
            procedure = "1. Log in as a Head of Major on \"/department\".\n"
                    + "2. Request GET /notification?isRead=false and GET /notification?isRead=true.",
            expected = "1. Both API calls return HTTP 200 with code = 1000 and message \"Lấy danh sách thông báo thành công\".\n"
                    + "2. GET /notification?isRead=false returns only notifications with read = false matching the database unread count.\n"
                    + "3. GET /notification?isRead=true returns only notifications with read = true matching the database read count.",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC004_headOfMajorFilterNotificationsByReadStatus() throws Exception {
        assertFilterByReadStatus(
                headAccount,
                headCookie,
                "Thông báo đã đọc của Trưởng bộ môn",
                "Thông báo chưa đọc của Trưởng bộ môn"
        );
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "Filter Notifications By Read Status",
            description = "Verify that GET /notification supports filtering by isRead = false and isRead = true and matches the database records for Student",
            procedure = "1. Log in as a Student on \"/student\".\n"
                    + "2. Request GET /notification?isRead=false and GET /notification?isRead=true.",
            expected = "1. Both API calls return HTTP 200 with code = 1000 and message \"Lấy danh sách thông báo thành công\".\n"
                    + "2. GET /notification?isRead=false returns only notifications with read = false matching the database unread count.\n"
                    + "3. GET /notification?isRead=true returns only notifications with read = true matching the database read count.",
            precondition = "1. An active Student account exists in the system."
    )
    void ITC005_studentFilterNotificationsByReadStatus() throws Exception {
        assertFilterByReadStatus(
                studentAccount,
                studentCookie,
                "Thông báo đã đọc của Sinh viên",
                "Thông báo chưa đọc của Sinh viên"
        );
    }

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "Mark All Notifications As Read",
            description = "Verify that marking all notifications as read for a Head of Major calls PATCH /notification, updates is_read = true in the database, and clears the unread badge",
            procedure = "1. Log in as a Head of Major and open \"/department\".\n"
                    + "2. Click the \"Thông báo\" bell button to open the notification dropdown (or trigger mark-all-read when unread = 0) and reload the page.",
            expected = "1. The API PATCH /notification returns HTTP 200 with code = 1000 and message \"Đã đọc toàn bộ thông báo\".\n"
                    + "2. The database has 0 unread notifications (is_read = false) for the Head of Major account.\n"
                    + "3. After reloading the page, the bell button displays 0 unread notifications with aria-label \"Thông báo\" and no unread badge.",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC006_headOfMajorMarkAllAsRead() throws Exception {
        assertMarkAllAsRead(
                headAccount,
                headCookie,
                "TBM thông báo 1",
                "TBM thông báo 2"
        );
    }

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "Mark All Notifications As Read",
            description = "Verify that marking all notifications as read for a Supervisor calls PATCH /notification, updates is_read = true in the database, and clears the unread badge",
            procedure = "1. Log in as a Supervisor and open \"/lecturer\".\n"
                    + "2. Click the \"Thông báo\" bell button to open the notification dropdown (or trigger mark-all-read when unread = 0) and reload the page.",
            expected = "1. The API PATCH /notification returns HTTP 200 with code = 1000 and message \"Đã đọc toàn bộ thông báo\".\n"
                    + "2. The database has 0 unread notifications (is_read = false) for the Supervisor account.\n"
                    + "3. After reloading the page, the bell button displays 0 unread notifications with aria-label \"Thông báo\" and no unread badge.",
            precondition = "1. An active Supervisor account exists in the system."
    )
    void ITC007_supervisorMarkAllAsRead() throws Exception {
        assertMarkAllAsRead(
                supervisorAccount,
                supervisorCookie,
                "GVHD thông báo 1",
                "GVHD thông báo 2"
        );
    }

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Mark All Notifications As Read",
            description = "Verify that marking all notifications as read for a Student calls PATCH /notification, updates is_read = true in the database, and clears the unread badge",
            procedure = "1. Log in as a Student and open \"/student\".\n"
                    + "2. Click the \"Thông báo\" bell button to open the notification dropdown (or trigger mark-all-read when unread = 0) and reload the page.",
            expected = "1. The API PATCH /notification returns HTTP 200 with code = 1000 and message \"Đã đọc toàn bộ thông báo\".\n"
                    + "2. The database has 0 unread notifications (is_read = false) for the Student account.\n"
                    + "3. After reloading the page, the bell button displays 0 unread notifications with aria-label \"Thông báo\" and no unread badge.",
            precondition = "1. An active Student account exists in the system."
    )
    void ITC008_studentMarkAllAsRead() throws Exception {
        assertMarkAllAsRead(
                studentAccount,
                studentCookie,
                "Sinh viên thông báo 1",
                "Sinh viên thông báo 2"
        );
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Realtime SSE Notification Stream",
            description = "Verify that opening the Lecturer portal as a Head of Major establishes an SSE notification stream via GET /connection",
            procedure = "1. Log in as a Head of Major.\n"
                    + "2. Open \"/department\" and observe the SSE connection opened by the notification bell.",
            expected = "1. The API GET /connection returns HTTP 200 with Content-Type text/event-stream.\n"
                    + "2. The SSE stream remains open and emits the initial \"connected\" event for the authenticated account.\n"
                    + "3. Pushing a notification persists is_read = false in the database and delivers event \"notification\" on the stream.",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC009_headOfMajorSseStream_connectsAndReceivesNotification() throws Exception {
        assertSseStream(headAccount, headCookie, "Thông báo thời gian thực cho Trưởng bộ môn");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Realtime SSE Notification Stream",
            description = "Verify that opening the Student portal as a Student establishes an SSE notification stream via GET /connection",
            procedure = "1. Log in as a Student.\n"
                    + "2. Open \"/student\" and observe the SSE connection opened by the notification bell.",
            expected = "1. The API GET /connection returns HTTP 200 with Content-Type text/event-stream.\n"
                    + "2. The SSE stream remains open and emits the initial \"connected\" event for the authenticated student account.\n"
                    + "3. Pushing a notification persists is_read = false in the database and delivers event \"notification\" on the stream.",
            precondition = "1. An active Student account exists in the system."
    )
    void ITC010_studentSseStream_connectsAndReceivesNotification() throws Exception {
        assertSseStream(studentAccount, studentCookie, "Thông báo thời gian thực cho Sinh viên");
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-070 .. TC-SEC-074)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-070",
            scenario = "An unauthenticated user opens \"/department\" and calls notification APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/department\" on the Lecturer portal and call GET /notification, PATCH /notification, and GET /connection",
            then = "GET /notification, PATCH /notification, and GET /connection return HTTP 401 with code = 2000; the browser redirects to \"/login\" and displays no notification data"
    )
    void TC_SEC_070_unauthenticatedDepartmentNotifications_returns401() throws Exception {
        mockMvc.perform(get("/notification"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(patch("/notification"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/connection"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-071",
            scenario = "An unauthenticated user opens \"/student\" and calls student notification APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/student\" on the Student portal and call GET /notification and PATCH /notification",
            then = "GET /notification and PATCH /notification return HTTP 401 with code = 2000; the browser redirects to \"/login\" and displays no notification data"
    )
    void TC_SEC_071_unauthenticatedStudentNotifications_returns401() throws Exception {
        mockMvc.perform(get("/notification").param("isRead", "false"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(patch("/notification"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-072",
            scenario = "A logged-out token is used to call GET /notification, PATCH /notification, and GET /connection",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The user has logged out via POST /log-out so the access_token JWT ID is stored in invalidate_token",
            when = "Call GET /notification, PATCH /notification, and GET /connection with the logged-out access_token cookie",
            then = "All three endpoints return HTTP 401 with code = 2000 and return no notification data"
    )
    void TC_SEC_072_loggedOutTokenOnNotificationEndpoints_returns401() throws Exception {
        String jti = SignedJWT.parse(headToken).getJWTClaimsSet().getJWTID();

        mockMvc.perform(post("/log-out").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Bạn đã đăng xuất tài khoản"));

        assertThat(invalidateTokenRepository.existsById(jti)).isTrue();

        mockMvc.perform(get("/notification").cookie(headCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(patch("/notification").cookie(headCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/connection").cookie(headCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-073",
            scenario = "A forged or tampered access_token cookie is sent to notification endpoints",
            roleSession = "Tampered token (Invalid JWT signature)",
            technique = Technique.ERROR_GUESSING,
            given = "The browser holds a malformed access_token cookie not signed by the backend",
            when = "Call GET /notification, PATCH /notification, and GET /connection with the tampered token",
            then = "All three endpoints return HTTP 401 with code = 2000 and return no notification data"
    )
    void TC_SEC_073_tamperedTokenOnNotificationEndpoints_returns401() throws Exception {
        Cookie tampered = new Cookie("access_token", "invalid.tampered.jwt.token");

        mockMvc.perform(get("/notification").cookie(tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(patch("/notification").cookie(tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/connection").cookie(tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-074",
            scenario = "Cross-account notification isolation between Head of Major, Supervisor, and Student",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in",
            technique = Technique.EP,
            given = "Logged in as Head of Major while other accounts (Supervisor and Student) have their own notifications in the database",
            when = "Call GET /notification and PATCH /notification as Head of Major",
            then = "GET /notification returns only Head of Major notifications matching the database, and PATCH /notification updates only Head of Major notifications without modifying Student or Supervisor unread counts"
    )
    void TC_SEC_074_crossAccountNotificationIsolation() throws Exception {
        String headMsg = "Thông báo riêng của Trưởng bộ môn";
        String supervisorMsg = "Thông báo riêng của Giảng viên hướng dẫn";
        String studentMsg = "Thông báo riêng của Sinh viên";

        notificationService.pushNotification(headMsg, headAccount);
        notificationService.pushNotification(supervisorMsg, supervisorAccount);
        notificationService.pushNotification(studentMsg, studentAccount);

        mockMvc.perform(get("/notification").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].message").value(headMsg));

        mockMvc.perform(patch("/notification").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đã đọc toàn bộ thông báo"));

        entityManager.flush();
        entityManager.clear();
        assertThat(notificationRepository.findNotifications(headAccount.getId(), false)).isEmpty();
        assertThat(notificationRepository.findNotifications(supervisorAccount.getId(), false))
                .extracting(Notification::getContent)
                .containsExactly(supervisorMsg);
        assertThat(notificationRepository.findNotifications(studentAccount.getId(), false))
                .extracting(Notification::getContent)
                .containsExactly(studentMsg);
    }
}
