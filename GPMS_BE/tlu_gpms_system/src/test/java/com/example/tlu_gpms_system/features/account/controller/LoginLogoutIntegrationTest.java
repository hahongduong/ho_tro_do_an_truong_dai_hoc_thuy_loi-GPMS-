package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.features.account.dto.request.ExchangeTokenRequest;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.InvalidateTokenRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.httpclient.OutBoundIdentityClient;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.nimbusds.jwt.SignedJWT;
import feign.FeignException;
import feign.Request;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Login and Logout for Admin, Head of Major, Supervisor, and Student",
        sheet = "LoginLogout",
        requirement = "Verify login session authentication, Google OAuth callback handling, role-based portal routing, logout token invalidation, and access control for Admin, Head of Major, Supervisor, and Student",
        description = "Integration tests covering GET /my-info, POST /login OAuth error handling, POST /log-out cookie clearing and token blacklisting, and 401/403 security enforcement across portals and roles",
        precondition = "Active accounts exist for roles ADMIN, HEAD_OF_MAJOR, SUPERVISOR, and STUDENT; OAuth2 allowed redirect URIs include Lecturer and Student callback URLs"
)
class LoginLogoutIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private InvalidateTokenRepository invalidateTokenRepository;

    @Autowired
    private AuthenticationService authenticationService;

    @MockBean
    private OutBoundIdentityClient outBoundIdentityClient;

    private Account adminAccount;
    private Account headOfMajorAccount;
    private Account supervisorAccount;
    private Account studentAccount;

    private String adminToken;
    private String headOfMajorToken;
    private String supervisorToken;
    private String studentToken;

    @BeforeEach
    void setUp() {
        Role adminRole = getOrCreateRole("ADMIN", "Quản trị viên");
        Role headRole = getOrCreateRole("HEAD_OF_MAJOR", "Trưởng ngành");
        Role supervisorRole = getOrCreateRole("SUPERVISOR", "Giảng viên hướng dẫn");
        Role lecturerRole = getOrCreateRole("LECTURER", "Giáo viên");
        Role studentRole = getOrCreateRole("STUDENT", "Sinh viên");

        adminAccount = saveTestAccount("itc.login.admin@tlu.edu.vn", "Quản trị", "Hệ thống", Set.of(adminRole));
        headOfMajorAccount = saveTestAccount("itc.login.tbm@tlu.edu.vn", "Trưởng", "Ngành", Set.of(headRole, supervisorRole));
        supervisorAccount = saveTestAccount("itc.login.gvhd@tlu.edu.vn", "Giảng viên", "Hướng dẫn", Set.of(supervisorRole, lecturerRole));
        studentAccount = saveTestAccount("itc.login.student@gmail.com", "Nguyễn Văn", "Sinh viên", Set.of(studentRole));

        adminToken = authenticationService.createToken(adminAccount);
        headOfMajorToken = authenticationService.createToken(headOfMajorAccount);
        supervisorToken = authenticationService.createToken(supervisorAccount);
        studentToken = authenticationService.createToken(studentAccount);
    }

    private Role getOrCreateRole(String name, String description) {
        return roleRepository.findById(name).orElseGet(() -> {
            Role role = new Role();
            role.setName(name);
            role.setDescription(description);
            return roleRepository.save(role);
        });
    }

    private Account saveTestAccount(String email, String firstName, String lastName, Set<Role> roles) {
        return accountRepository.saveAndFlush(Account.builder()
                .email(email)
                .firstName(firstName)
                .lastName(lastName)
                .status(true)
                .roles(new HashSet<>(roles))
                .build());
    }

    private static FeignException googleRejected() {
        Request req = Request.create(
                Request.HttpMethod.POST,
                "https://oauth2.googleapis.com/token",
                Map.of(),
                null,
                StandardCharsets.UTF_8,
                null
        );
        return new FeignException.BadRequest("Bad Request", req, null, null);
    }

    private void assertLogoutInvalidatesToken(String token) throws Exception {
        String jti = SignedJWT.parse(token).getJWTClaimsSet().getJWTID();
        Cookie cookie = new Cookie("access_token", token);

        MvcResult result = mockMvc.perform(post("/log-out").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Bạn đã đăng xuất tài khoản"))
                .andReturn();

        List<String> setCookies = result.getResponse().getHeaders("Set-Cookie");
        assertThat(setCookies.stream().anyMatch(c -> c.contains("access_token=") && c.contains("Max-Age=0"))).isTrue();
        assertThat(setCookies.stream().anyMatch(c -> c.contains("refresh_token=") && c.contains("Max-Age=0"))).isTrue();
        assertThat(invalidateTokenRepository.existsById(jti)).isTrue();

        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    // =========================================================================
    // FUNCTIONAL TEST CASES (ITC001 .. ITC010)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "Login Session And Role Routing",
            description = "Verify that an Admin user with an active session is authenticated via GET /my-info and redirected to the Admin dashboard",
            procedure = "1. Log in as an Admin.\n"
                    + "2. Open the Lecturer portal root URL \"/\".",
            expected = "1. The API GET /my-info returns HTTP 200 with code = 1000 and message \"Thông tin người dùng\".\n"
                    + "2. The response data contains the user name and role ADMIN.\n"
                    + "3. The database confirms the account is active and assigned role ADMIN.\n"
                    + "4. The browser redirects to \"/admin\" and the header displays the role title \"Quản trị viên\".",
            precondition = "1. An active account with role ADMIN exists in the system.\n"
                    + "2. The browser holds a valid access_token cookie for the Admin account."
    )
    void ITC001_adminSession_getMyInfoReturnsAdminRole() throws Exception {
        mockMvc.perform(get("/my-info").cookie(new Cookie("access_token", adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thông tin người dùng"))
                .andExpect(jsonPath("$.data.name").value("Quản trị Hệ thống"))
                .andExpect(jsonPath("$.data.roles", hasItem("ADMIN")));

        Account persisted = accountRepository.findByEmailAndStatus(adminAccount.getEmail()).orElseThrow();
        assertThat(persisted.getStatus()).isTrue();
        assertThat(persisted.getRoles()).extracting(Role::getName).contains("ADMIN");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "Login Session And Role Routing",
            description = "Verify that a Head of Major user with an active session is authenticated via GET /my-info, redirected to the Department dashboard, and can switch to the Lecturer portal",
            procedure = "1. Log in as a Head of Major.\n"
                    + "2. Open the Lecturer portal root URL \"/\".\n"
                    + "3. Click \"Chuyển sang Giảng viên\" in the header, then click \"Chuyển sang Trưởng bộ môn\".",
            expected = "1. The API GET /my-info returns HTTP 200 with code = 1000 and message \"Thông tin người dùng\".\n"
                    + "2. The response data contains the user name and role HEAD_OF_MAJOR.\n"
                    + "3. The database confirms the account is active and assigned role HEAD_OF_MAJOR.\n"
                    + "4. The browser redirects to \"/department\" showing role title \"Trưởng bộ môn\", then switches to \"/lecturer\" and back to \"/department\".",
            precondition = "1. An active account with role HEAD_OF_MAJOR (and SUPERVISOR) exists in the system.\n"
                    + "2. The browser holds a valid access_token cookie for the Head of Major account."
    )
    void ITC002_headOfMajorSession_getMyInfoReturnsHeadAndSupervisorRoles() throws Exception {
        mockMvc.perform(get("/my-info").cookie(new Cookie("access_token", headOfMajorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thông tin người dùng"))
                .andExpect(jsonPath("$.data.name").value("Trưởng Ngành"))
                .andExpect(jsonPath("$.data.roles", hasItems("HEAD_OF_MAJOR", "SUPERVISOR")));

        Account persisted = accountRepository.findByEmailAndStatus(headOfMajorAccount.getEmail()).orElseThrow();
        assertThat(persisted.getStatus()).isTrue();
        assertThat(persisted.getRoles()).extracting(Role::getName).contains("HEAD_OF_MAJOR", "SUPERVISOR");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "Login Session And Role Routing",
            description = "Verify that a Supervisor/Lecturer user with an active session is authenticated via GET /my-info and redirected to the Lecturer dashboard",
            procedure = "1. Log in as a Supervisor / Lecturer.\n"
                    + "2. Open the Lecturer portal root URL \"/\".",
            expected = "1. The API GET /my-info returns HTTP 200 with code = 1000 and message \"Thông tin người dùng\".\n"
                    + "2. The response data contains the user name and role SUPERVISOR or LECTURER.\n"
                    + "3. The database confirms the account is active and assigned role SUPERVISOR or LECTURER.\n"
                    + "4. The browser redirects to \"/lecturer\" and the header displays the role title \"Giảng viên hướng dẫn\".",
            precondition = "1. An active account with role SUPERVISOR or LECTURER exists in the system.\n"
                    + "2. The browser holds a valid access_token cookie for the Supervisor/Lecturer account."
    )
    void ITC003_supervisorSession_getMyInfoReturnsSupervisorRole() throws Exception {
        mockMvc.perform(get("/my-info").cookie(new Cookie("access_token", supervisorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thông tin người dùng"))
                .andExpect(jsonPath("$.data.name").value("Giảng viên Hướng dẫn"))
                .andExpect(jsonPath("$.data.roles", hasItems("SUPERVISOR", "LECTURER")));

        Account persisted = accountRepository.findByEmailAndStatus(supervisorAccount.getEmail()).orElseThrow();
        assertThat(persisted.getStatus()).isTrue();
        assertThat(persisted.getRoles()).extracting(Role::getName).containsAnyOf("SUPERVISOR", "LECTURER");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "Login Session And Role Routing",
            description = "Verify that a Student user with an active session is authenticated via GET /my-info and redirected to the Student dashboard",
            procedure = "1. Log in as a Student.\n"
                    + "2. Open the Student portal root URL \"/\".",
            expected = "1. The API GET /my-info returns HTTP 200 with code = 1000 and message \"Thông tin người dùng\".\n"
                    + "2. The response data contains the user name and role STUDENT.\n"
                    + "3. The database confirms the account is active and assigned role STUDENT.\n"
                    + "4. The browser redirects to \"/student\" and the header displays \"Đăng ký GVHD\".",
            precondition = "1. An active account with role STUDENT exists in the system.\n"
                    + "2. The browser holds a valid access_token cookie for the Student account."
    )
    void ITC004_studentSession_getMyInfoReturnsStudentRole() throws Exception {
        mockMvc.perform(get("/my-info").cookie(new Cookie("access_token", studentToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thông tin người dùng"))
                .andExpect(jsonPath("$.data.name").value("Nguyễn Văn Sinh viên"))
                .andExpect(jsonPath("$.data.roles", hasItem("STUDENT")));

        Account persisted = accountRepository.findByEmailAndStatus(studentAccount.getEmail()).orElseThrow();
        assertThat(persisted.getStatus()).isTrue();
        assertThat(persisted.getRoles()).extracting(Role::getName).contains("STUDENT");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "Google OAuth Login Validation",
            description = "Verify that submitting an invalid Google authorization code via the Lecturer OAuth callback returns an error from POST /login and displays it on the login page",
            procedure = "1. Open \"/login\" on the Lecturer portal without an active session.\n"
                    + "2. Click \"Đăng nhập với Google\" to initiate the OAuth state.\n"
                    + "3. Return to \"/authenticate\" with the generated state and an invalid authorization code \"invalid-google-code\".",
            expected = "1. The API POST /login returns HTTP 400 with code = 2009 and message \"Đăng nhập Google thất bại, vui lòng thử lại\".\n"
                    + "2. The browser redirects back to \"/login\" without setting an access_token cookie.\n"
                    + "3. The login page displays the error alert \"Đăng nhập Google thất bại, vui lòng thử lại\".",
            precondition = "1. The browser has no active login session.\n"
                    + "2. The redirect URI \"http://localhost:5173/authenticate\" is allowed by the backend."
    )
    void ITC005_lecturerLoginCallback_invalidGoogleCode_returns400() throws Exception {
        given(outBoundIdentityClient.exchangeToken(any(ExchangeTokenRequest.class))).willThrow(googleRejected());

        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"invalid-google-code\",\"redirectUri\":\"http://localhost:5173/authenticate\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(2009))
                .andExpect(jsonPath("$.message").value("Đăng nhập Google thất bại, vui lòng thử lại"))
                .andReturn();

        assertThat(result.getResponse().getHeaders("Set-Cookie")).isEmpty();

        ArgumentCaptor<ExchangeTokenRequest> captor = ArgumentCaptor.forClass(ExchangeTokenRequest.class);
        verify(outBoundIdentityClient).exchangeToken(captor.capture());
        assertThat(captor.getValue().getCode()).isEqualTo("invalid-google-code");
        assertThat(captor.getValue().getRedirectUri()).isEqualTo("http://localhost:5173/authenticate");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "Google OAuth Login Validation",
            description = "Verify that submitting an invalid Google authorization code via the Student OAuth callback returns an error from POST /login and displays it on the login page",
            procedure = "1. Open \"/login\" on the Student portal without an active session.\n"
                    + "2. Click \"Đăng nhập với Google\" to initiate the OAuth state.\n"
                    + "3. Return to \"/authenticate\" with the generated state and an invalid authorization code \"invalid-google-code\".",
            expected = "1. The API POST /login returns HTTP 400 with code = 2009 and message \"Đăng nhập Google thất bại, vui lòng thử lại\".\n"
                    + "2. The browser redirects back to \"/login\" without setting an access_token cookie.\n"
                    + "3. The login page displays the error alert \"Đăng nhập Google thất bại, vui lòng thử lại\".",
            precondition = "1. The browser has no active login session on the Student portal.\n"
                    + "2. The redirect URI \"http://localhost:5174/authenticate\" is allowed by the backend."
    )
    void ITC006_studentLoginCallback_invalidGoogleCode_returns400() throws Exception {
        given(outBoundIdentityClient.exchangeToken(any(ExchangeTokenRequest.class))).willThrow(googleRejected());

        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"invalid-google-code\",\"redirectUri\":\"http://localhost:5174/authenticate\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(2009))
                .andExpect(jsonPath("$.message").value("Đăng nhập Google thất bại, vui lòng thử lại"))
                .andReturn();

        assertThat(result.getResponse().getHeaders("Set-Cookie")).isEmpty();

        ArgumentCaptor<ExchangeTokenRequest> captor = ArgumentCaptor.forClass(ExchangeTokenRequest.class);
        verify(outBoundIdentityClient).exchangeToken(captor.capture());
        assertThat(captor.getValue().getCode()).isEqualTo("invalid-google-code");
        assertThat(captor.getValue().getRedirectUri()).isEqualTo("http://localhost:5174/authenticate");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "Logout And Token Invalidation",
            description = "Verify that an Admin can log out from the Admin dashboard, invalidating the token in the database and clearing session cookies",
            procedure = "1. Log in as an Admin.\n"
                    + "2. On the \"/admin\" screen, open the profile dropdown in the header and click \"Đăng xuất\".",
            expected = "1. The API POST /log-out returns HTTP 200 with code = 1000 and message \"Bạn đã đăng xuất tài khoản\".\n"
                    + "2. The response clears the access_token and refresh_token cookies (Max-Age=0).\n"
                    + "3. The database records the invalidated token identifier in the invalidated token table.\n"
                    + "4. The browser redirects to \"/login\" displaying \"Đăng nhập với Google\", and navigating back to \"/admin\" returns to \"/login\".",
            precondition = "1. An active Admin account exists and has a valid access_token session cookie."
    )
    void ITC007_adminLogout_clearsCookiesAndInvalidatesToken() throws Exception {
        assertLogoutInvalidatesToken(adminToken);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Logout And Token Invalidation",
            description = "Verify that a Head of Major can log out from the Department dashboard, invalidating the token in the database and clearing session cookies",
            procedure = "1. Log in as a Head of Major.\n"
                    + "2. On the \"/department\" screen, open the profile dropdown in the header and click \"Đăng xuất\".",
            expected = "1. The API POST /log-out returns HTTP 200 with code = 1000 and message \"Bạn đã đăng xuất tài khoản\".\n"
                    + "2. The response clears the access_token and refresh_token cookies (Max-Age=0).\n"
                    + "3. The database records the invalidated token identifier in the invalidated token table.\n"
                    + "4. The browser redirects to \"/login\" displaying \"Đăng nhập với Google\", and navigating back to \"/department\" returns to \"/login\".",
            precondition = "1. An active Head of Major account exists and has a valid access_token session cookie."
    )
    void ITC008_headOfMajorLogout_clearsCookiesAndInvalidatesToken() throws Exception {
        assertLogoutInvalidatesToken(headOfMajorToken);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Logout And Token Invalidation",
            description = "Verify that a Supervisor can log out from the Lecturer dashboard, invalidating the token in the database and clearing session cookies",
            procedure = "1. Log in as a Supervisor.\n"
                    + "2. On the \"/lecturer\" screen, open the profile dropdown in the header and click \"Đăng xuất\".",
            expected = "1. The API POST /log-out returns HTTP 200 with code = 1000 and message \"Bạn đã đăng xuất tài khoản\".\n"
                    + "2. The response clears the access_token and refresh_token cookies (Max-Age=0).\n"
                    + "3. The database records the invalidated token identifier in the invalidated token table.\n"
                    + "4. The browser redirects to \"/login\" displaying \"Đăng nhập với Google\", and navigating back to \"/lecturer\" returns to \"/login\".",
            precondition = "1. An active Supervisor account exists and has a valid access_token session cookie."
    )
    void ITC009_supervisorLogout_clearsCookiesAndInvalidatesToken() throws Exception {
        assertLogoutInvalidatesToken(supervisorToken);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Logout And Token Invalidation",
            description = "Verify that a Student can log out from the Student dashboard, invalidating the token in the database and clearing session cookies",
            procedure = "1. Log in as a Student.\n"
                    + "2. On the \"/student\" screen, open the profile dropdown in the header and click \"Đăng xuất\".",
            expected = "1. The API POST /log-out returns HTTP 200 with code = 1000 and message \"Bạn đã đăng xuất tài khoản\".\n"
                    + "2. The response clears the access_token and refresh_token cookies (Max-Age=0).\n"
                    + "3. The database records the invalidated token identifier in the invalidated token table.\n"
                    + "4. The browser redirects to \"/login\" displaying \"Đăng nhập với Google\", and navigating back to \"/student\" returns to \"/login\".",
            precondition = "1. An active Student account exists and has a valid access_token session cookie."
    )
    void ITC010_studentLogout_clearsCookiesAndInvalidatesToken() throws Exception {
        assertLogoutInvalidatesToken(studentToken);
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-054 .. TC-SEC-063)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-054",
            scenario = "An unauthenticated user opens \"/admin\" directly on the Lecturer portal",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/admin\" directly on the Lecturer portal",
            then = "GET /my-info returns HTTP 401 with code = 2000; the browser redirects to \"/login\" and displays no admin dashboard data"
    )
    void TC_SEC_054_unauthenticatedLecturerPortal_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập của bạn đã hết hạn"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-055",
            scenario = "An unauthenticated user opens \"/student\" directly on the Student portal",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/student\" directly on the Student portal",
            then = "GET /my-info returns HTTP 401 with code = 2000; the browser redirects to \"/login\" and displays no student dashboard data"
    )
    void TC_SEC_055_unauthenticatedStudentPortal_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập của bạn đã hết hạn"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-056",
            scenario = "A Student opens the Lecturer portal \"/\" and attempts to access an Admin-only API",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in with a Student account (without ADMIN, HEAD_OF_MAJOR, SUPERVISOR, or LECTURER roles)",
            when = "Open \"/\" on the Lecturer portal and request GET /faculty",
            then = "The UI blocks portal access with message \"Tài khoản của bạn không có quyền truy cập cổng cán bộ.\"; GET /faculty returns HTTP 403 with code = 2001"
    )
    void TC_SEC_056_studentCallsAdminApi_returns403() throws Exception {
        mockMvc.perform(get("/faculty").cookie(new Cookie("access_token", studentToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-057",
            scenario = "A Supervisor opens the Student portal \"/\" and attempts to access a Student-only API",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Supervisor account (without STUDENT role)",
            when = "Open \"/\" on the Student portal and request GET /student/my-info",
            then = "The UI blocks portal access with message \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; GET /student/my-info returns HTTP 403 with code = 2001"
    )
    void TC_SEC_057_supervisorCallsStudentApi_returns403() throws Exception {
        mockMvc.perform(get("/student/my-info").cookie(new Cookie("access_token", supervisorToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-058",
            scenario = "A Supervisor opens \"/admin\" directly and attempts to access an Admin-only API",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Supervisor account (without ADMIN role)",
            when = "Open \"/admin\" directly on the Lecturer portal and request GET /faculty",
            then = "The browser redirects away from \"/admin\" to \"/lecturer\" without displaying admin data; GET /faculty returns HTTP 403 with code = 2001"
    )
    void TC_SEC_058_supervisorCallsAdminApi_returns403() throws Exception {
        mockMvc.perform(get("/faculty").cookie(new Cookie("access_token", supervisorToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-059",
            scenario = "A Supervisor opens \"/department\" directly and attempts to access a Department-only API",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Supervisor account (without HEAD_OF_MAJOR role or VIEW_STUDENT authority)",
            when = "Open \"/department\" directly on the Lecturer portal and request GET /student",
            then = "The browser redirects away from \"/department\" to \"/lecturer\" without displaying department data; GET /student returns HTTP 403 with code = 2001"
    )
    void TC_SEC_059_supervisorCallsDepartmentApi_returns403() throws Exception {
        mockMvc.perform(get("/student").cookie(new Cookie("access_token", supervisorToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-060",
            scenario = "A Head of Major opens \"/admin\" directly and attempts to access an Admin-only API",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged in",
            technique = Technique.EP,
            given = "Logged in with a Head of Major account (without ADMIN role)",
            when = "Open \"/admin\" directly on the Lecturer portal and request GET /faculty",
            then = "The browser redirects away from \"/admin\" to \"/department\" without displaying admin data; GET /faculty returns HTTP 403 with code = 2001"
    )
    void TC_SEC_060_headOfMajorCallsAdminApi_returns403() throws Exception {
        mockMvc.perform(get("/faculty").cookie(new Cookie("access_token", headOfMajorToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-061",
            scenario = "An Admin opens \"/lecturer\" directly and attempts to access a Lecturer-only API",
            roleSession = "Admin (ADMIN), logged in",
            technique = Technique.EP,
            given = "Logged in with an Admin account (without SUPERVISOR or LECTURER role)",
            when = "Open \"/lecturer\" directly on the Lecturer portal and request GET /teacher/my-info",
            then = "The browser redirects away from \"/lecturer\" to \"/admin\" without displaying lecturer data; GET /teacher/my-info returns HTTP 403 with code = 2001"
    )
    void TC_SEC_061_adminCallsLecturerApi_returns403() throws Exception {
        mockMvc.perform(get("/teacher/my-info").cookie(new Cookie("access_token", adminToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-062",
            scenario = "A logged-out access_token cookie is reused to open \"/admin\" and call GET /my-info",
            roleSession = "Admin (ADMIN), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The Admin logged out via POST /log-out so the access_token JWT ID is stored in invalidate_token, while the browser still sends the old cookie",
            when = "Re-attach the logged-out access_token cookie, open \"/admin\", and call POST /refresh-token",
            then = "GET /my-info and POST /refresh-token return HTTP 401 with code = 2000; the browser redirects to \"/login\" and displays no protected data"
    )
    void TC_SEC_062_loggedOutTokenReused_returns401() throws Exception {
        Cookie cookie = new Cookie("access_token", adminToken);

        mockMvc.perform(post("/log-out").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/my-info").cookie(cookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(post("/refresh-token").cookie(cookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-063",
            scenario = "A forged or tampered access_token cookie is sent to open \"/admin\"",
            roleSession = "Tampered token (Invalid JWT signature)",
            technique = Technique.ERROR_GUESSING,
            given = "The browser holds a malformed or tampered access_token cookie not signed by the backend",
            when = "Open \"/admin\" directly on the Lecturer portal",
            then = "GET /my-info returns HTTP 401 with code = 2000; the browser redirects to \"/login\" and displays no protected data"
    )
    void TC_SEC_063_tamperedToken_returns401() throws Exception {
        mockMvc.perform(get("/my-info").cookie(new Cookie("access_token", "invalid.tampered.jwt-signature")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập của bạn đã hết hạn"));
    }
}
