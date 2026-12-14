package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.account.dto.request.IntrospectRequest;
import com.example.tlu_gpms_system.features.account.dto.request.LoginRequest;
import com.example.tlu_gpms_system.features.account.dto.response.IntrospectResponse;
import com.example.tlu_gpms_system.features.account.dto.response.LoginResponse;
import com.example.tlu_gpms_system.features.account.dto.response.UserInfoResponse;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Set;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class AuthenticationControllerTest {

    // Thời gian sống token dùng trong test: 1 giờ + 23 giờ = 86400 giây cho cookie access_token
    private static final long EXPIRATION_MS = 3_600_000L;
    private static final long REFRESH_MS = 82_800_000L;
    private static final String COOKIE_MAX_AGE = "Max-Age=86400";

    private static final String GOOGLE_CODE = "4/0AeanS0b-google-code";
    private static final String REDIRECT_URI = "http://localhost:5173";
    private static final String STUDENT_NAME = "Lê Trung Đức";

    private static final String ACCESS_TOKEN = "access-token-cua-le-trung-duc";
    private static final String BODY_TOKEN = "token-gui-trong-body";
    private static final String REFRESH_TOKEN = "refresh-token-cua-le-trung-duc";
    private static final String NEW_TOKEN = "access-token-moi";

    @Mock
    AuthenticationService authenticationService;

    @InjectMocks
    AuthenticationController authenticationController;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        // @Value không được Spring nạp trong standalone nên gán trực tiếp
        ReflectionTestUtils.setField(authenticationController, "expirationTime", EXPIRATION_MS);
        ReflectionTestUtils.setField(authenticationController, "timeRefresh", REFRESH_MS);
        mockMvc = MockMvcBuilders.standaloneSetup(authenticationController)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private LoginResponse loginResponse() {
        return LoginResponse.builder()
                .token(ACCESS_TOKEN)
                .authenticated(true)
                .name(STUDENT_NAME)
                .roles(Set.of("STUDENT"))
                .build();
    }

    private String loginBody(String code, String redirectUri) throws Exception {
        return objectMapper.writeValueAsString(LoginRequest.builder().code(code).redirectUri(redirectUri).build());
    }

    private String tokenBody(String token) throws Exception {
        return objectMapper.writeValueAsString(IntrospectRequest.builder().token(token).build());
    }

    private List<String> setCookies(MvcResult result) {
        return result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
    }

    // Kiểm tra cookie access_token mới được set đúng thuộc tính bảo mật
    private void assertAccessTokenCookie(MvcResult result, String expectedToken) {
        List<String> cookies = setCookies(result);
        assertThat(cookies).hasSize(1);
        assertThat(cookies.get(0))
                .startsWith("access_token=" + expectedToken + ";")
                .contains("HttpOnly", "Path=/", "SameSite=Lax", COOKIE_MAX_AGE);
    }

    // Kiểm tra cả 2 cookie access_token và refresh_token bị xóa
    private void assertCookiesCleared(MvcResult result) {
        List<String> cookies = setCookies(result);
        assertThat(cookies).hasSize(2);
        assertThat(cookies.get(0)).startsWith("access_token=;").contains("Max-Age=0", "Path=/", "HttpOnly");
        assertThat(cookies.get(1)).startsWith("refresh_token=;").contains("Max-Age=0", "Path=/", "HttpOnly");
    }

    private String capturedToken(ArgumentCaptor<IntrospectRequest> captor) {
        return captor.getValue().getToken();
    }

    // ===== login =====

    // login(LoginRequest request, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC001", method = "login", type = Type.NORMAL,
            precondition = "Google account of student Lê Trung Đức is registered in the system",
            input = "request = {code: \"4/0AeanS0b-google-code\", redirectUri: \"http://localhost:5173\"}\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, message \"Đăng nhập thành công\", HttpOnly access_token cookie is set")
    void UTC001_login_validCode_returnSuccessAndSetCookie() throws Exception {
        given(authenticationService.login(GOOGLE_CODE, REDIRECT_URI)).willReturn(loginResponse());

        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(GOOGLE_CODE, REDIRECT_URI)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng nhập thành công"))
                .andExpect(jsonPath("$.data.name").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.roles[0]").value("STUDENT"))
                // Token chỉ nằm trong cookie HttpOnly, không trả trong body
                .andExpect(jsonPath("$.data.token").doesNotExist())
                .andReturn();

        verify(authenticationService).login(eq(GOOGLE_CODE), eq(REDIRECT_URI));
        assertAccessTokenCookie(result, ACCESS_TOKEN);
    }

    // login(LoginRequest request, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC002", method = "login", type = Type.BOUNDARY,
            precondition = "Google account of student Lê Trung Đức is registered in the system",
            input = "request = {code: \"4/0AeanS0b-google-code\", redirectUri: null}\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, message \"Đăng nhập thành công\" using the default redirect address")
    void UTC002_login_redirectUriMissing_returnSuccess() throws Exception {
        given(authenticationService.login(GOOGLE_CODE, null)).willReturn(loginResponse());

        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(GOOGLE_CODE, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng nhập thành công"))
                .andReturn();

        // Không gửi redirectUri thì service nhận null để tự dùng địa chỉ mặc định
        verify(authenticationService).login(eq(GOOGLE_CODE), isNull());
        assertAccessTokenCookie(result, ACCESS_TOKEN);
    }

    // login(LoginRequest request, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC003", method = "login", type = Type.ABNORMAL,
            input = "request = {code: \"\", redirectUri: \"http://localhost:5173\"}\n" +
                    "servletResponse = HTTP response sent back to the browser",
            exception = "Mã định danh google gửi không được để trống")
    void UTC003_login_codeBlank_returnValidationError() throws Exception {
        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("", REDIRECT_URI)))
                .andExpect(status().is(ErrorCode.CODE_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.CODE_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.CODE_EMPTY.getMessage()))
                .andReturn();

        verifyNoInteractions(authenticationService);
        assertThat(setCookies(result)).isEmpty();
    }

    // login(LoginRequest request, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC004", method = "login", type = Type.ABNORMAL,
            input = "request = {code: null, redirectUri: \"http://localhost:5173\"}\n" +
                    "servletResponse = HTTP response sent back to the browser",
            exception = "Mã định danh google gửi không được để trống")
    void UTC004_login_codeMissing_returnValidationError() throws Exception {
        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(null, REDIRECT_URI)))
                .andExpect(status().is(ErrorCode.CODE_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.CODE_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.CODE_EMPTY.getMessage()))
                .andReturn();

        verifyNoInteractions(authenticationService);
        assertThat(setCookies(result)).isEmpty();
    }

    // login(LoginRequest request, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC005", method = "login", type = Type.ABNORMAL,
            input = "request = no request body sent\n" +
                    "servletResponse = HTTP response sent back to the browser",
            exception = "Yêu cầu không hợp lệ")
    void UTC005_login_bodyMissing_returnInvalidRequest() throws Exception {
        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().is(ErrorCode.INVALID_REQUEST.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REQUEST.getMessage()));

        verifyNoInteractions(authenticationService);
    }

    // login(LoginRequest request, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC006", method = "login", type = Type.ABNORMAL,
            precondition = "The Google account used to sign in is not registered in the system",
            input = "request = {code: \"4/0AeanS0b-google-code\", redirectUri: \"http://localhost:5173\"}\n" +
                    "servletResponse = HTTP response sent back to the browser",
            exception = "Tài khoản của bạn không được cấp phép hệ thống")
    void UTC006_login_accountNotRegistered_returnAccountInvalid() throws Exception {
        willThrow(new AppException(ErrorCode.ACCOUNT_INVALID))
                .given(authenticationService).login(GOOGLE_CODE, REDIRECT_URI);

        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(GOOGLE_CODE, REDIRECT_URI)))
                .andExpect(status().is(ErrorCode.ACCOUNT_INVALID.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.ACCOUNT_INVALID.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.ACCOUNT_INVALID.getMessage()))
                .andReturn();

        verify(authenticationService).login(eq(GOOGLE_CODE), eq(REDIRECT_URI));
        assertThat(setCookies(result)).isEmpty();
    }

    // login(LoginRequest request, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC007", method = "login", type = Type.ABNORMAL,
            precondition = "Google rejects the sign-in code (expired or already used)",
            input = "request = {code: \"4/0AeanS0b-google-code\", redirectUri: \"http://localhost:5173\"}\n" +
                    "servletResponse = HTTP response sent back to the browser",
            exception = "Đăng nhập Google thất bại, vui lòng thử lại")
    void UTC007_login_googleRejectsCode_returnGoogleLoginFailed() throws Exception {
        willThrow(new AppException(ErrorCode.GOOGLE_LOGIN_FAILED))
                .given(authenticationService).login(GOOGLE_CODE, REDIRECT_URI);

        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(GOOGLE_CODE, REDIRECT_URI)))
                .andExpect(status().is(ErrorCode.GOOGLE_LOGIN_FAILED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.GOOGLE_LOGIN_FAILED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.GOOGLE_LOGIN_FAILED.getMessage()))
                .andReturn();

        verify(authenticationService).login(eq(GOOGLE_CODE), eq(REDIRECT_URI));
        assertThat(setCookies(result)).isEmpty();
    }

    // login(LoginRequest request, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC008", method = "login", type = Type.ABNORMAL,
            precondition = "Address http://evil.example.com is not in the list of allowed sign-in redirect addresses",
            input = "request = {code: \"4/0AeanS0b-google-code\", redirectUri: \"http://evil.example.com\"}\n" +
                    "servletResponse = HTTP response sent back to the browser",
            exception = "Địa chỉ chuyển hướng đăng nhập không hợp lệ")
    void UTC008_login_redirectUriNotAllowed_returnInvalidRedirectUri() throws Exception {
        String badUri = "http://evil.example.com";
        willThrow(new AppException(ErrorCode.INVALID_REDIRECT_URI))
                .given(authenticationService).login(GOOGLE_CODE, badUri);

        MvcResult result = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(GOOGLE_CODE, badUri)))
                .andExpect(status().is(ErrorCode.INVALID_REDIRECT_URI.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REDIRECT_URI.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_REDIRECT_URI.getMessage()))
                .andReturn();

        verify(authenticationService).login(eq(GOOGLE_CODE), eq(badUri));
        assertThat(setCookies(result)).isEmpty();
    }

    // ===== refreshToken =====

    // refreshToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC009", method = "refreshToken", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is signed in and the token is still within the refresh period",
            input = "request = {token: \"token-gui-trong-body\"}\n" +
                    "tokenFromCookie = \"access-token-cua-le-trung-duc\"\n" +
                    "refreshTokenFromCookie = null\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, the token in the request body is renewed and set as access_token cookie")
    void UTC009_refreshToken_bodyAndCookieToken_useBodyToken() throws Exception {
        given(authenticationService.refreshToken(any(IntrospectRequest.class)))
                .willReturn(IntrospectResponse.builder().token(NEW_TOKEN).build());

        MvcResult result = mockMvc.perform(post("/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenBody(BODY_TOKEN))
                        .cookie(new Cookie("access_token", ACCESS_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.authenticated").value(true))
                .andExpect(jsonPath("$.data.token").doesNotExist())
                .andReturn();

        // Token trong body được ưu tiên hơn token trong cookie
        ArgumentCaptor<IntrospectRequest> captor = ArgumentCaptor.forClass(IntrospectRequest.class);
        verify(authenticationService).refreshToken(captor.capture());
        assertThat(capturedToken(captor)).isEqualTo(BODY_TOKEN);
        assertAccessTokenCookie(result, NEW_TOKEN);
    }

    // refreshToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC010", method = "refreshToken", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is signed in and the token is still within the refresh period",
            input = "request = null\n" +
                    "tokenFromCookie = \"access-token-cua-le-trung-duc\"\n" +
                    "refreshTokenFromCookie = null\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, the access_token cookie is renewed")
    void UTC010_refreshToken_onlyAccessTokenCookie_useCookieToken() throws Exception {
        given(authenticationService.refreshToken(any(IntrospectRequest.class)))
                .willReturn(IntrospectResponse.builder().token(NEW_TOKEN).build());

        MvcResult result = mockMvc.perform(post("/refresh-token")
                        .cookie(new Cookie("access_token", ACCESS_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andReturn();

        ArgumentCaptor<IntrospectRequest> captor = ArgumentCaptor.forClass(IntrospectRequest.class);
        verify(authenticationService).refreshToken(captor.capture());
        assertThat(capturedToken(captor)).isEqualTo(ACCESS_TOKEN);
        assertAccessTokenCookie(result, NEW_TOKEN);
    }

    // refreshToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC011", method = "refreshToken", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức only has a refresh token that is still within the refresh period",
            input = "request = null\n" +
                    "tokenFromCookie = null\n" +
                    "refreshTokenFromCookie = \"refresh-token-cua-le-trung-duc\"\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, a new access_token cookie is issued from the refresh token")
    void UTC011_refreshToken_onlyRefreshTokenCookie_useRefreshToken() throws Exception {
        given(authenticationService.refreshToken(any(IntrospectRequest.class)))
                .willReturn(IntrospectResponse.builder().token(NEW_TOKEN).build());

        MvcResult result = mockMvc.perform(post("/refresh-token")
                        .cookie(new Cookie("refresh_token", REFRESH_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andReturn();

        ArgumentCaptor<IntrospectRequest> captor = ArgumentCaptor.forClass(IntrospectRequest.class);
        verify(authenticationService).refreshToken(captor.capture());
        assertThat(capturedToken(captor)).isEqualTo(REFRESH_TOKEN);
        assertAccessTokenCookie(result, NEW_TOKEN);
    }

    // refreshToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC012", method = "refreshToken", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức is signed in and the token is still within the refresh period",
            input = "request = {token: \"   \"}\n" +
                    "tokenFromCookie = \"access-token-cua-le-trung-duc\"\n" +
                    "refreshTokenFromCookie = null\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, the blank token is ignored and the access_token cookie is renewed")
    void UTC012_refreshToken_blankBodyToken_fallBackToCookie() throws Exception {
        given(authenticationService.refreshToken(any(IntrospectRequest.class)))
                .willReturn(IntrospectResponse.builder().token(NEW_TOKEN).build());

        MvcResult result = mockMvc.perform(post("/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenBody("   "))
                        .cookie(new Cookie("access_token", ACCESS_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andReturn();

        ArgumentCaptor<IntrospectRequest> captor = ArgumentCaptor.forClass(IntrospectRequest.class);
        verify(authenticationService).refreshToken(captor.capture());
        assertThat(capturedToken(captor)).isEqualTo(ACCESS_TOKEN);
        assertAccessTokenCookie(result, NEW_TOKEN);
    }

    // refreshToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC013", method = "refreshToken", type = Type.ABNORMAL,
            precondition = "The browser has no sign-in token",
            input = "request = null\n" +
                    "tokenFromCookie = null\n" +
                    "refreshTokenFromCookie = null\n" +
                    "servletResponse = HTTP response sent back to the browser",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC013_refreshToken_noToken_returnUnauthorized() throws Exception {
        MvcResult result = mockMvc.perform(post("/refresh-token"))
                .andExpect(status().is(ErrorCode.UNAUTHORIZED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.UNAUTHORIZED.getMessage()))
                .andReturn();

        verifyNoInteractions(authenticationService);
        assertThat(setCookies(result)).isEmpty();
    }

    // refreshToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC014", method = "refreshToken", type = Type.ABNORMAL,
            precondition = "The token of student Lê Trung Đức has passed the refresh period",
            input = "request = null\n" +
                    "tokenFromCookie = \"access-token-cua-le-trung-duc\"\n" +
                    "refreshTokenFromCookie = null\n" +
                    "servletResponse = HTTP response sent back to the browser",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC014_refreshToken_tokenPastRefreshPeriod_returnUnauthorized() throws Exception {
        willThrow(new AppException(ErrorCode.UNAUTHORIZED))
                .given(authenticationService).refreshToken(any(IntrospectRequest.class));

        MvcResult result = mockMvc.perform(post("/refresh-token")
                        .cookie(new Cookie("access_token", ACCESS_TOKEN)))
                .andExpect(status().is(ErrorCode.UNAUTHORIZED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.UNAUTHORIZED.getMessage()))
                .andReturn();

        ArgumentCaptor<IntrospectRequest> captor = ArgumentCaptor.forClass(IntrospectRequest.class);
        verify(authenticationService).refreshToken(captor.capture());
        assertThat(capturedToken(captor)).isEqualTo(ACCESS_TOKEN);
        assertThat(setCookies(result)).isEmpty();
    }

    // ===== logoutToken =====

    // logoutToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC015", method = "logoutToken", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is signed in",
            input = "request = null\n" +
                    "tokenFromCookie = \"access-token-cua-le-trung-duc\"\n" +
                    "refreshTokenFromCookie = \"refresh-token-cua-le-trung-duc\"\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, message \"Bạn đã đăng xuất tài khoản\", sign-in cookies are cleared")
    void UTC015_logoutToken_accessTokenCookie_logoutAndClearCookies() throws Exception {
        MvcResult result = mockMvc.perform(post("/log-out")
                        .cookie(new Cookie("access_token", ACCESS_TOKEN),
                                new Cookie("refresh_token", REFRESH_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Bạn đã đăng xuất tài khoản"))
                .andReturn();

        // Token trong cookie access_token được ưu tiên hơn refresh_token
        ArgumentCaptor<IntrospectRequest> captor = ArgumentCaptor.forClass(IntrospectRequest.class);
        verify(authenticationService).logout(captor.capture());
        assertThat(capturedToken(captor)).isEqualTo(ACCESS_TOKEN);
        assertCookiesCleared(result);
    }

    // logoutToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC016", method = "logoutToken", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is signed in",
            input = "request = {token: \"token-gui-trong-body\"}\n" +
                    "tokenFromCookie = null\n" +
                    "refreshTokenFromCookie = null\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, message \"Bạn đã đăng xuất tài khoản\", the token in the request body is revoked")
    void UTC016_logoutToken_bodyToken_logoutAndClearCookies() throws Exception {
        MvcResult result = mockMvc.perform(post("/log-out")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenBody(BODY_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Bạn đã đăng xuất tài khoản"))
                .andReturn();

        ArgumentCaptor<IntrospectRequest> captor = ArgumentCaptor.forClass(IntrospectRequest.class);
        verify(authenticationService).logout(captor.capture());
        assertThat(capturedToken(captor)).isEqualTo(BODY_TOKEN);
        assertCookiesCleared(result);
    }

    // logoutToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC017", method = "logoutToken", type = Type.BOUNDARY,
            precondition = "The browser has no sign-in token",
            input = "request = null\n" +
                    "tokenFromCookie = null\n" +
                    "refreshTokenFromCookie = null\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, message \"Bạn đã đăng xuất tài khoản\", sign-in cookies are cleared")
    void UTC017_logoutToken_noToken_stillLogoutAndClearCookies() throws Exception {
        MvcResult result = mockMvc.perform(post("/log-out"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Bạn đã đăng xuất tài khoản"))
                .andReturn();

        // Không có token thì không cần vô hiệu hóa token nào
        verifyNoInteractions(authenticationService);
        assertCookiesCleared(result);
    }

    // logoutToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC018", method = "logoutToken", type = Type.ABNORMAL,
            precondition = "The token of student Lê Trung Đức has expired or is invalid",
            input = "request = null\n" +
                    "tokenFromCookie = \"access-token-cua-le-trung-duc\"\n" +
                    "refreshTokenFromCookie = null\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, message \"Bạn đã đăng xuất tài khoản\", sign-in cookies are cleared")
    void UTC018_logoutToken_invalidToken_stillLogoutAndClearCookies() throws Exception {
        willThrow(new AppException(ErrorCode.TOKEN_INVALID))
                .given(authenticationService).logout(any(IntrospectRequest.class));

        MvcResult result = mockMvc.perform(post("/log-out")
                        .cookie(new Cookie("access_token", ACCESS_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Bạn đã đăng xuất tài khoản"))
                .andReturn();

        ArgumentCaptor<IntrospectRequest> captor = ArgumentCaptor.forClass(IntrospectRequest.class);
        verify(authenticationService).logout(captor.capture());
        assertThat(capturedToken(captor)).isEqualTo(ACCESS_TOKEN);
        assertCookiesCleared(result);
    }

    // ===== getInfo =====

    // getInfo()
    @Test
    @UnitTestCase(id = "UTC019", method = "getInfo", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức is signed in",
            input = "N/A",
            returns = "HTTP 200, code 1000, message \"Thông tin người dùng\", returns name \"Lê Trung Đức\" and role STUDENT")
    void UTC019_getInfo_signedIn_returnUserInfo() throws Exception {
        given(authenticationService.userInfo()).willReturn(
                UserInfoResponse.builder().name(STUDENT_NAME).roles(Set.of("STUDENT")).build());

        mockMvc.perform(get("/my-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thông tin người dùng"))
                .andExpect(jsonPath("$.data.name").value(STUDENT_NAME))
                .andExpect(jsonPath("$.data.roles[0]").value("STUDENT"));

        verify(authenticationService).userInfo();
    }

    // getInfo()
    @Test
    @UnitTestCase(id = "UTC020", method = "getInfo", type = Type.ABNORMAL,
            precondition = "The sign-in session of the user has expired",
            input = "N/A",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC020_getInfo_sessionExpired_returnUnauthorized() throws Exception {
        willThrow(new AppException(ErrorCode.UNAUTHORIZED)).given(authenticationService).userInfo();

        mockMvc.perform(get("/my-info"))
                .andExpect(status().is(ErrorCode.UNAUTHORIZED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.UNAUTHORIZED.getMessage()));

        verify(authenticationService).userInfo();
    }

    // ===== Bổ sung case để phủ đủ nhánh chọn token =====

    // refreshToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC024", method = "refreshToken", type = Type.ABNORMAL,
            precondition = "The browser keeps only empty sign-in cookies",
            input = "request = {token: null}\n" +
                    "tokenFromCookie = \"\"\n" +
                    "refreshTokenFromCookie = \"   \"\n" +
                    "servletResponse = HTTP response sent back to the browser",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC024_refreshToken_allTokensBlank_returnUnauthorized() throws Exception {
        MvcResult result = mockMvc.perform(post("/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .cookie(new Cookie("access_token", ""), new Cookie("refresh_token", "   ")))
                .andExpect(status().is(ErrorCode.UNAUTHORIZED.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.UNAUTHORIZED.getMessage()))
                .andReturn();

        verifyNoInteractions(authenticationService);
        assertThat(setCookies(result)).isEmpty();
    }

    // logoutToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC025", method = "logoutToken", type = Type.BOUNDARY,
            precondition = "The browser keeps only empty sign-in cookies",
            input = "request = {token: null}\n" +
                    "tokenFromCookie = \"\"\n" +
                    "refreshTokenFromCookie = \"   \"\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, message \"Bạn đã đăng xuất tài khoản\", sign-in cookies are cleared")
    void UTC025_logoutToken_allTokensBlank_stillLogoutAndClearCookies() throws Exception {
        MvcResult result = mockMvc.perform(post("/log-out")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .cookie(new Cookie("access_token", ""), new Cookie("refresh_token", "   ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Bạn đã đăng xuất tài khoản"))
                .andReturn();

        // Mọi token đều rỗng thì không gọi vô hiệu hóa token
        verifyNoInteractions(authenticationService);
        assertCookiesCleared(result);
    }

    // logoutToken(IntrospectRequest request, String tokenFromCookie, String refreshTokenFromCookie, HttpServletResponse servletResponse)
    @Test
    @UnitTestCase(id = "UTC026", method = "logoutToken", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức is signed in",
            input = "request = {token: \"   \"}\n" +
                    "tokenFromCookie = \"access-token-cua-le-trung-duc\"\n" +
                    "refreshTokenFromCookie = null\n" +
                    "servletResponse = HTTP response sent back to the browser",
            returns = "HTTP 200, code 1000, message \"Bạn đã đăng xuất tài khoản\", the token in the access_token cookie is revoked")
    void UTC026_logoutToken_blankBodyToken_useCookieToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/log-out")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenBody("   "))
                        .cookie(new Cookie("access_token", ACCESS_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Bạn đã đăng xuất tài khoản"))
                .andReturn();

        ArgumentCaptor<IntrospectRequest> captor = ArgumentCaptor.forClass(IntrospectRequest.class);
        verify(authenticationService).logout(captor.capture());
        assertThat(capturedToken(captor)).isEqualTo(ACCESS_TOKEN);
        assertCookiesCleared(result);
    }
}
