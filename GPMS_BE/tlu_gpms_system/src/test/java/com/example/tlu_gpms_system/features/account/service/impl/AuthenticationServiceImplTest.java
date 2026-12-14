package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.request.ExchangeTokenRequest;
import com.example.tlu_gpms_system.features.account.dto.request.IntrospectRequest;
import com.example.tlu_gpms_system.features.account.dto.response.ExchangeTokenResponse;
import com.example.tlu_gpms_system.features.account.dto.response.IntrospectResponse;
import com.example.tlu_gpms_system.features.account.dto.response.LoginResponse;
import com.example.tlu_gpms_system.features.account.dto.response.OutBoundUserResponse;
import com.example.tlu_gpms_system.features.account.dto.response.UserInfoResponse;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.InvalidateToken;
import com.example.tlu_gpms_system.features.account.entity.Permission;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.InvalidateTokenRepository;
import com.example.tlu_gpms_system.features.account.repository.httpclient.OutBoundIdentityClient;
import com.example.tlu_gpms_system.features.account.repository.httpclient.OutBoundUserClient;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class AuthenticationServiceImplTest {

    // Cấu hình giả cho test (không lấy từ application.properties)
    private static final String SIGN_KEY = "unit-test-sign-key-0123456789-abcdefghijklmnopqrstuvwxyz-ABCDEF";
    private static final String OTHER_SIGN_KEY = "another-sign-key-not-issued-by-gpms-0123456789-abcdefghijklmnop";
    private static final long EXPIRATION_TIME = Duration.ofHours(1).toMillis();
    private static final long TIME_REFRESH = Duration.ofDays(1).toMillis();
    private static final String DEFAULT_REDIRECT = "http://localhost:3000/authenticate";
    private static final String SECOND_REDIRECT = "http://localhost:5173/authenticate";
    private static final String CLIENT_ID = "test-client-id";
    private static final String CLIENT_SECRET = "test-client-secret";
    private static final String GRANT_TYPE = "authorization_code";

    private static final String GOOGLE_CODE = "google-auth-code";
    private static final String GOOGLE_ACCESS_TOKEN = "google-access-token";
    private static final String EMAIL = "duclt@tlu.edu.vn";

    @Mock InvalidateTokenRepository invalidateTokenRepository;
    @Mock AccountRepository accountRepository;
    @Mock OutBoundIdentityClient outBoundIdentityClient;
    @Mock OutBoundUserClient outBoundUserClient;

    @InjectMocks AuthenticationServiceImpl authenticationService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authenticationService, "SIGN_KEY", SIGN_KEY);
        ReflectionTestUtils.setField(authenticationService, "expirationTime", EXPIRATION_TIME);
        ReflectionTestUtils.setField(authenticationService, "timeRefresh", TIME_REFRESH);
        ReflectionTestUtils.setField(authenticationService, "CLIENT_ID", CLIENT_ID);
        ReflectionTestUtils.setField(authenticationService, "CLIENT_SECRET", CLIENT_SECRET);
        ReflectionTestUtils.setField(authenticationService, "GRANT_TYPE", GRANT_TYPE);
        ReflectionTestUtils.setField(authenticationService, "allowedRedirectUrls",
                List.of(DEFAULT_REDIRECT, SECOND_REDIRECT));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ===== Helper =====

    private static Permission permission(String name) {
        Permission p = new Permission();
        p.setName(name);
        return p;
    }

    private static Role role(String name, String... permissionNames) {
        Role r = new Role();
        r.setName(name);
        Set<Permission> permissions = new HashSet<>();
        for (String p : permissionNames) {
            permissions.add(permission(p));
        }
        r.setPermissions(permissions);
        return r;
    }

    private static Account account(Long id, String firstName, String lastName, Role... roles) {
        return Account.builder()
                .id(id)
                .email(EMAIL)
                .firstName(firstName)
                .lastName(lastName)
                .status(true)
                .roles(new HashSet<>(Arrays.asList(roles)))
                .build();
    }

    // Thời điểm làm tròn tới giây (JWT lưu thời gian theo giây)
    private static Instant nowPlus(Duration duration) {
        return Instant.now().plus(duration).truncatedTo(ChronoUnit.SECONDS);
    }

    // Tạo token đã ký để làm đầu vào cho refreshToken / logout
    private static String signedToken(String signKey, String subject, String jwtId, Instant expiration) throws Exception {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .subject(subject)
                .issuer("https://www.tlu-gpms.com")
                .issueTime(new Date())
                .claim("authorities", "ROLE_STUDENT");
        if (jwtId != null) {
            claims.jwtID(jwtId);
        }
        if (expiration != null) {
            claims.expirationTime(Date.from(expiration));
        }
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
        jwt.sign(new MACSigner(signKey));
        return jwt.serialize();
    }

    private static SignedJWT parseVerified(String token) throws Exception {
        SignedJWT jwt = SignedJWT.parse(token);
        assertThat(jwt.verify(new MACVerifier(SIGN_KEY.getBytes()))).isTrue();
        return jwt;
    }

    private static FeignException googleRejected(String url) {
        Request request = Request.create(Request.HttpMethod.POST, url, Map.of(), null,
                StandardCharsets.UTF_8, null);
        return new FeignException.BadRequest("Bad Request", request, null, null);
    }

    private static OutBoundUserResponse googleUser() {
        return OutBoundUserResponse.builder()
                .email(EMAIL)
                .name("Đức Lê Trung")
                .build();
    }

    private void stubGoogleSuccess() {
        given(outBoundIdentityClient.exchangeToken(any(ExchangeTokenRequest.class)))
                .willReturn(ExchangeTokenResponse.builder().accessToken(GOOGLE_ACCESS_TOKEN).build());
        given(outBoundUserClient.getUserInfo(eq("json"), eq(GOOGLE_ACCESS_TOKEN))).willReturn(googleUser());
    }

    private String capturedRedirectUri() {
        ArgumentCaptor<ExchangeTokenRequest> captor = ArgumentCaptor.forClass(ExchangeTokenRequest.class);
        verify(outBoundIdentityClient).exchangeToken(captor.capture());
        return captor.getValue().getRedirectUri();
    }

    private static void loginAs(String userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    // ===== login =====

    // login(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC001", method = "login", type = Type.NORMAL,
            precondition = "The Google account duclt@tlu.edu.vn signs in successfully. " +
                    "Active account Lê Trung Đức with this email has the role Sinh viên (STUDENT)",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = \"http://localhost:5173/authenticate\"",
            returns = "Login succeeds for Lê Trung Đức with the role STUDENT and a valid access token issued for this account. " +
                    "Google is asked with the same authorization code and redirect address")
    void UTC001_login_validCodeAndAllowedRedirect_returnLoginResponse() throws Exception {
        stubGoogleSuccess();
        Account acc = account(1L, "Lê Trung", "Đức", role("STUDENT"));
        given(accountRepository.findByEmailAndStatus(eq(EMAIL))).willReturn(Optional.of(acc));

        LoginResponse response = authenticationService.login(GOOGLE_CODE, SECOND_REDIRECT);

        assertThat(response.isAuthenticated()).isTrue();
        assertThat(response.getName()).isEqualTo("Lê Trung Đức");
        assertThat(response.getRoles()).containsExactly("STUDENT");
        assertThat(parseVerified(response.getToken()).getJWTClaimsSet().getSubject()).isEqualTo("1");

        ArgumentCaptor<ExchangeTokenRequest> captor = ArgumentCaptor.forClass(ExchangeTokenRequest.class);
        verify(outBoundIdentityClient).exchangeToken(captor.capture());
        assertThat(captor.getValue().getCode()).isEqualTo(GOOGLE_CODE);
        assertThat(captor.getValue().getRedirectUri()).isEqualTo(SECOND_REDIRECT);
    }

    // login(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC002", method = "login", type = Type.BOUNDARY,
            precondition = "The Google account duclt@tlu.edu.vn signs in successfully. " +
                    "Active account Lê Trung Đức with this email has the role Sinh viên (STUDENT)",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = null",
            returns = "Login succeeds for Lê Trung Đức. The default redirect address \"http://localhost:3000/authenticate\" is sent to Google")
    void UTC002_login_redirectUriNull_useDefaultRedirect() {
        stubGoogleSuccess();
        given(accountRepository.findByEmailAndStatus(eq(EMAIL)))
                .willReturn(Optional.of(account(1L, "Lê Trung", "Đức", role("STUDENT"))));

        LoginResponse response = authenticationService.login(GOOGLE_CODE, null);

        assertThat(response.isAuthenticated()).isTrue();
        assertThat(response.getName()).isEqualTo("Lê Trung Đức");
        assertThat(capturedRedirectUri()).isEqualTo(DEFAULT_REDIRECT);
    }

    // login(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC003", method = "login", type = Type.BOUNDARY,
            precondition = "The Google account duclt@tlu.edu.vn signs in successfully. " +
                    "Active account Lê Trung Đức with this email has the role Sinh viên (STUDENT)",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = \"   \"",
            returns = "Login succeeds for Lê Trung Đức. A redirect address containing only spaces is treated as empty, " +
                    "so the default address \"http://localhost:3000/authenticate\" is sent to Google")
    void UTC003_login_redirectUriBlank_useDefaultRedirect() {
        stubGoogleSuccess();
        given(accountRepository.findByEmailAndStatus(eq(EMAIL)))
                .willReturn(Optional.of(account(1L, "Lê Trung", "Đức", role("STUDENT"))));

        LoginResponse response = authenticationService.login(GOOGLE_CODE, "   ");

        assertThat(response.isAuthenticated()).isTrue();
        assertThat(response.getName()).isEqualTo("Lê Trung Đức");
        assertThat(capturedRedirectUri()).isEqualTo(DEFAULT_REDIRECT);
    }

    // login(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC004", method = "login", type = Type.ABNORMAL,
            precondition = "The system only allows the redirect addresses \"http://localhost:3000/authenticate\" " +
                    "and \"http://localhost:5173/authenticate\"",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = \"https://evil.com/callback\"",
            returns = "Google is not contacted",
            exception = "Địa chỉ chuyển hướng đăng nhập không hợp lệ")
    void UTC004_login_redirectUriNotAllowed_throwAppException() {
        assertThatThrownBy(() -> authenticationService.login(GOOGLE_CODE, "https://evil.com/callback"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REDIRECT_URI);
        verifyNoInteractions(outBoundIdentityClient, outBoundUserClient, accountRepository);
    }

    // login(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC005", method = "login", type = Type.ABNORMAL,
            precondition = "The Google account duclt@tlu.edu.vn signs in successfully, " +
                    "but no active account in the system uses this email (not registered or locked)",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = \"http://localhost:3000/authenticate\"",
            exception = "Tài khoản của bạn không được cấp phép hệ thống")
    void UTC005_login_accountNotActive_throwAppException() {
        stubGoogleSuccess();
        given(accountRepository.findByEmailAndStatus(eq(EMAIL))).willReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.login(GOOGLE_CODE, DEFAULT_REDIRECT))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_INVALID);
    }

    // login(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC006", method = "login", type = Type.ABNORMAL,
            precondition = "Google rejects the authorization code (expired or already used)",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = \"http://localhost:3000/authenticate\"",
            exception = "Đăng nhập Google thất bại, vui lòng thử lại")
    void UTC006_login_googleRejected_throwAppException() {
        given(outBoundIdentityClient.exchangeToken(any(ExchangeTokenRequest.class)))
                .willThrow(googleRejected("https://oauth2.googleapis.com/token"));

        assertThatThrownBy(() -> authenticationService.login(GOOGLE_CODE, DEFAULT_REDIRECT))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.GOOGLE_LOGIN_FAILED);
        verifyNoInteractions(accountRepository);
    }

    // login(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC007", method = "login", type = Type.BOUNDARY,
            precondition = "The Google account duclt@tlu.edu.vn signs in successfully. " +
                    "Active account Lê Trung Đức with this email has not been assigned any role",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = \"http://localhost:3000/authenticate\"",
            returns = "Login succeeds for Lê Trung Đức with an empty role list and a valid access token issued for this account")
    void UTC007_login_accountWithoutRole_returnEmptyRoles() throws Exception {
        stubGoogleSuccess();
        given(accountRepository.findByEmailAndStatus(eq(EMAIL)))
                .willReturn(Optional.of(account(1L, "Lê Trung", "Đức")));

        LoginResponse response = authenticationService.login(GOOGLE_CODE, DEFAULT_REDIRECT);

        assertThat(response.isAuthenticated()).isTrue();
        assertThat(response.getName()).isEqualTo("Lê Trung Đức");
        assertThat(response.getRoles()).isEmpty();
        assertThat(parseVerified(response.getToken()).getJWTClaimsSet().getSubject()).isEqualTo("1");
    }

    // ===== createToken =====

    // createToken(Account account)
    @Test
    @UnitTestCase(id = "UTC008", method = "createToken", type = Type.NORMAL,
            precondition = "Token lifetime is configured as 1 hour",
            input = "account = {id: 1, firstName: \"Lê Trung\", lastName: \"Đức\", " +
                    "roles: [Trưởng bộ môn (HEAD_OF_MAJOR) with permissions CREATE_COUNCIL, ASSIGN_SUPERVISOR]}",
            returns = "An access token signed with the system key (HS256) is issued for account 1 by \"https://www.tlu-gpms.com\", " +
                    "has its own token identifier, expires 1 hour after it is issued, " +
                    "and carries the authorities ROLE_HEAD_OF_MAJOR, CREATE_COUNCIL, ASSIGN_SUPERVISOR")
    void UTC008_createToken_accountWithRoleAndPermissions_returnSignedToken() throws Exception {
        Account acc = account(1L, "Lê Trung", "Đức", role("HEAD_OF_MAJOR", "CREATE_COUNCIL", "ASSIGN_SUPERVISOR"));

        String token = authenticationService.createToken(acc);

        SignedJWT jwt = parseVerified(token);
        JWTClaimsSet claims = jwt.getJWTClaimsSet();
        assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.HS256);
        assertThat(claims.getSubject()).isEqualTo("1");
        assertThat(claims.getIssuer()).isEqualTo("https://www.tlu-gpms.com");
        assertThat(claims.getJWTID()).isNotBlank();
        long lifetimeSeconds = Duration.between(claims.getIssueTime().toInstant(),
                claims.getExpirationTime().toInstant()).getSeconds();
        assertThat(lifetimeSeconds).isCloseTo(3600L, within(1L));
        assertThat(claims.getStringClaim("authorities").split(" "))
                .containsExactlyInAnyOrder("ROLE_HEAD_OF_MAJOR", "CREATE_COUNCIL", "ASSIGN_SUPERVISOR");
    }

    // createToken(Account account)
    @Test
    @UnitTestCase(id = "UTC009", method = "createToken", type = Type.NORMAL,
            precondition = "N/A",
            input = "account = {id: 1, firstName: \"Lê Trung\", lastName: \"Đức\", roles: [Sinh viên (STUDENT)]} (token issued twice)",
            returns = "Both tokens belong to account 1, and each has a different token identifier")
    void UTC009_createToken_calledTwice_returnDifferentTokenId() throws Exception {
        Account acc = account(1L, "Lê Trung", "Đức", role("STUDENT"));

        JWTClaimsSet first = parseVerified(authenticationService.createToken(acc)).getJWTClaimsSet();
        JWTClaimsSet second = parseVerified(authenticationService.createToken(acc)).getJWTClaimsSet();

        assertThat(first.getSubject()).isEqualTo("1");
        assertThat(second.getSubject()).isEqualTo("1");
        assertThat(first.getJWTID()).isNotEqualTo(second.getJWTID());
    }

    // ===== getRoleAndPermission =====

    // getRoleAndPermission(Account account)
    @Test
    @UnitTestCase(id = "UTC010", method = "getRoleAndPermission", type = Type.NORMAL,
            input = "account = {roles: [Giáo viên hướng dẫn (SUPERVISOR) with permission GRADE_PROGRESS, " +
                    "Giáo viên phản biện (EXAMINER) with permission GRADE_REVIEW]}",
            returns = "The authority list contains exactly ROLE_SUPERVISOR, GRADE_PROGRESS, ROLE_EXAMINER, GRADE_REVIEW, separated by spaces")
    void UTC010_getRoleAndPermission_twoRolesWithPermissions_returnAllAuthorities() {
        Account acc = account(1L, "Lê Trung", "Đức",
                role("SUPERVISOR", "GRADE_PROGRESS"), role("EXAMINER", "GRADE_REVIEW"));

        String result = authenticationService.getRoleAndPermission(acc);

        assertThat(result.split(" "))
                .containsExactlyInAnyOrder("ROLE_SUPERVISOR", "GRADE_PROGRESS", "ROLE_EXAMINER", "GRADE_REVIEW");
    }

    // getRoleAndPermission(Account account)
    @Test
    @UnitTestCase(id = "UTC011", method = "getRoleAndPermission", type = Type.BOUNDARY,
            input = "account = {roles: [Sinh viên (STUDENT) without any permission]}",
            returns = "The authority list is \"ROLE_STUDENT\"")
    void UTC011_getRoleAndPermission_roleWithoutPermission_returnRoleOnly() {
        Account acc = account(1L, "Lê Trung", "Đức", role("STUDENT"));

        assertThat(authenticationService.getRoleAndPermission(acc)).isEqualTo("ROLE_STUDENT");
    }

    // getRoleAndPermission(Account account)
    @Test
    @UnitTestCase(id = "UTC012", method = "getRoleAndPermission", type = Type.BOUNDARY,
            input = "account = {roles: []}",
            returns = "The authority list is empty")
    void UTC012_getRoleAndPermission_noRole_returnEmpty() {
        Account acc = account(1L, "Lê Trung", "Đức");

        assertThat(authenticationService.getRoleAndPermission(acc)).isEmpty();
    }

    // ===== refreshToken =====

    // refreshToken(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "refreshToken", type = Type.NORMAL,
            precondition = "Account 1 (Lê Trung Đức) is active. Its token was issued by the system, has not been logged out, " +
                    "and is still valid for 30 minutes. The refresh window is 1 day after the token expires",
            input = "request = {token: valid token of account 1}",
            returns = "A new access token is issued for account 1 with a new token identifier. " +
                    "The old token is blocked until 1 day after its expiry time")
    void UTC013_refreshToken_validToken_returnNewTokenAndBlockOld() throws Exception {
        Instant exp = nowPlus(Duration.ofMinutes(30));
        String token = signedToken(SIGN_KEY, "1", "old-jti", exp);
        given(invalidateTokenRepository.existsById(eq("old-jti"))).willReturn(false);
        given(accountRepository.findByIdAndStatus(eq(1L)))
                .willReturn(Optional.of(account(1L, "Lê Trung", "Đức", role("STUDENT"))));

        IntrospectResponse response = authenticationService.refreshToken(new IntrospectRequest(token));

        assertThat(response.isAuthenticated()).isTrue();
        JWTClaimsSet newClaims = parseVerified(response.getToken()).getJWTClaimsSet();
        assertThat(newClaims.getSubject()).isEqualTo("1");
        assertThat(newClaims.getJWTID()).isNotEqualTo("old-jti");

        ArgumentCaptor<InvalidateToken> captor = ArgumentCaptor.forClass(InvalidateToken.class);
        verify(invalidateTokenRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo("old-jti");
        assertThat(captor.getValue().getExpirationTime()).isEqualTo(exp.plusMillis(TIME_REFRESH));
    }

    // refreshToken(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "refreshToken", type = Type.BOUNDARY,
            precondition = "Account 1 (Lê Trung Đức) is active. Its token expired 1 hour ago " +
                    "but is still inside the 1-day refresh window and has not been logged out",
            input = "request = {token: token of account 1 expired 1 hour ago}",
            returns = "A new access token is issued for account 1. The old token is blocked until 1 day after its expiry time")
    void UTC014_refreshToken_expiredInsideRefreshWindow_returnNewToken() throws Exception {
        Instant exp = nowPlus(Duration.ofHours(-1));
        String token = signedToken(SIGN_KEY, "1", "old-jti", exp);
        given(invalidateTokenRepository.existsById(eq("old-jti"))).willReturn(false);
        given(accountRepository.findByIdAndStatus(eq(1L)))
                .willReturn(Optional.of(account(1L, "Lê Trung", "Đức", role("STUDENT"))));

        IntrospectResponse response = authenticationService.refreshToken(new IntrospectRequest(token));

        assertThat(parseVerified(response.getToken()).getJWTClaimsSet().getSubject()).isEqualTo("1");
        ArgumentCaptor<InvalidateToken> captor = ArgumentCaptor.forClass(InvalidateToken.class);
        verify(invalidateTokenRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo("old-jti");
        assertThat(captor.getValue().getExpirationTime()).isEqualTo(exp.plusMillis(TIME_REFRESH));
    }

    // refreshToken(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "refreshToken", type = Type.ABNORMAL,
            precondition = "Account 1 (Lê Trung Đức) is active. Its token expired 2 days ago, " +
                    "outside the 1-day refresh window",
            input = "request = {token: token of account 1 expired 2 days ago}",
            returns = "No new token is issued and the old token is not added to the blocked list",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC015_refreshToken_outsideRefreshWindow_throwAppException() throws Exception {
        String token = signedToken(SIGN_KEY, "1", "old-jti", nowPlus(Duration.ofDays(-2)));
        given(invalidateTokenRepository.existsById(eq("old-jti"))).willReturn(false);
        given(accountRepository.findByIdAndStatus(eq(1L)))
                .willReturn(Optional.of(account(1L, "Lê Trung", "Đức", role("STUDENT"))));

        assertThatThrownBy(() -> authenticationService.refreshToken(new IntrospectRequest(token)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(invalidateTokenRepository, never()).save(any());
    }

    // refreshToken(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "refreshToken", type = Type.ABNORMAL,
            precondition = "The token of account 1 has already been logged out (it is in the blocked list)",
            input = "request = {token: logged-out token of account 1}",
            returns = "No new token is issued",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC016_refreshToken_blockedToken_throwAppException() throws Exception {
        String token = signedToken(SIGN_KEY, "1", "old-jti", nowPlus(Duration.ofMinutes(30)));
        given(invalidateTokenRepository.existsById(eq("old-jti"))).willReturn(true);

        assertThatThrownBy(() -> authenticationService.refreshToken(new IntrospectRequest(token)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(invalidateTokenRepository, never()).save(any());
        verifyNoInteractions(accountRepository);
    }

    // refreshToken(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "refreshToken", type = Type.ABNORMAL,
            precondition = "The token was signed with a key that is not the system key (forged token)",
            input = "request = {token: forged token of account 1}",
            returns = "No new token is issued",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC017_refreshToken_wrongSignature_throwAppException() throws Exception {
        String token = signedToken(OTHER_SIGN_KEY, "1", "old-jti", nowPlus(Duration.ofMinutes(30)));

        assertThatThrownBy(() -> authenticationService.refreshToken(new IntrospectRequest(token)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(invalidateTokenRepository, never()).save(any());
        verifyNoInteractions(accountRepository);
    }

    // refreshToken(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "refreshToken", type = Type.ABNORMAL,
            precondition = "The token of account 1 is still valid, but account 1 has been locked by the administrator",
            input = "request = {token: valid token of account 1}",
            returns = "No new token is issued",
            exception = "Tài khoản của bạn không tồn tại")
    void UTC018_refreshToken_accountLocked_throwAppException() throws Exception {
        String token = signedToken(SIGN_KEY, "1", "old-jti", nowPlus(Duration.ofMinutes(30)));
        given(invalidateTokenRepository.existsById(eq("old-jti"))).willReturn(false);
        given(accountRepository.findByIdAndStatus(eq(1L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.refreshToken(new IntrospectRequest(token)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
        verify(invalidateTokenRepository, never()).save(any());
    }

    // refreshToken(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "refreshToken", type = Type.ABNORMAL,
            precondition = "The token is signed with the system key but has no token identifier",
            input = "request = {token: token of account 1 without token identifier}",
            returns = "No new token is issued",
            exception = "Vui lòng xác minh danh tính")
    void UTC019_refreshToken_missingTokenId_throwAppException() throws Exception {
        String token = signedToken(SIGN_KEY, "1", null, nowPlus(Duration.ofMinutes(30)));

        assertThatThrownBy(() -> authenticationService.refreshToken(new IntrospectRequest(token)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_INVALID);
        verifyNoInteractions(invalidateTokenRepository, accountRepository);
    }

    // ===== logout =====

    // logout(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "logout", type = Type.NORMAL,
            precondition = "The token of account 1 was issued by the system, is valid for 30 more minutes and has not been logged out. " +
                    "The refresh window is 1 day after the token expires",
            input = "request = {token: valid token of account 1}",
            returns = "Logout succeeds. The token is blocked until 1 day after its expiry time")
    void UTC020_logout_validToken_blockToken() throws Exception {
        Instant exp = nowPlus(Duration.ofMinutes(30));
        String token = signedToken(SIGN_KEY, "1", "logout-jti", exp);
        given(invalidateTokenRepository.existsById(eq("logout-jti"))).willReturn(false);

        authenticationService.logout(new IntrospectRequest(token));

        ArgumentCaptor<InvalidateToken> captor = ArgumentCaptor.forClass(InvalidateToken.class);
        verify(invalidateTokenRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo("logout-jti");
        assertThat(captor.getValue().getExpirationTime()).isEqualTo(exp.plusMillis(TIME_REFRESH));
    }

    // logout(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "logout", type = Type.BOUNDARY,
            precondition = "The token of account 1 was issued by the system and expired 1 hour ago, but has not been logged out",
            input = "request = {token: token of account 1 expired 1 hour ago}",
            returns = "Logout still succeeds. The token is blocked until 1 day after its expiry time")
    void UTC021_logout_expiredToken_blockToken() throws Exception {
        Instant exp = nowPlus(Duration.ofHours(-1));
        String token = signedToken(SIGN_KEY, "1", "logout-jti", exp);
        given(invalidateTokenRepository.existsById(eq("logout-jti"))).willReturn(false);

        authenticationService.logout(new IntrospectRequest(token));

        ArgumentCaptor<InvalidateToken> captor = ArgumentCaptor.forClass(InvalidateToken.class);
        verify(invalidateTokenRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo("logout-jti");
        assertThat(captor.getValue().getExpirationTime()).isEqualTo(exp.plusMillis(TIME_REFRESH));
    }

    // logout(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "logout", type = Type.ABNORMAL,
            precondition = "The token of account 1 has already been logged out (it is in the blocked list)",
            input = "request = {token: logged-out token of account 1}",
            returns = "The token is not blocked a second time",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC022_logout_alreadyLoggedOut_throwAppException() throws Exception {
        String token = signedToken(SIGN_KEY, "1", "logout-jti", nowPlus(Duration.ofMinutes(30)));
        given(invalidateTokenRepository.existsById(eq("logout-jti"))).willReturn(true);

        assertThatThrownBy(() -> authenticationService.logout(new IntrospectRequest(token)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(invalidateTokenRepository, never()).save(any());
    }

    // logout(IntrospectRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "logout", type = Type.ABNORMAL,
            precondition = "The token was signed with a key that is not the system key (forged token)",
            input = "request = {token: forged token of account 1}",
            returns = "The token is not added to the blocked list",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC023_logout_wrongSignature_throwAppException() throws Exception {
        String token = signedToken(OTHER_SIGN_KEY, "1", "logout-jti", nowPlus(Duration.ofMinutes(30)));

        assertThatThrownBy(() -> authenticationService.logout(new IntrospectRequest(token)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(invalidateTokenRepository, never()).save(any());
    }

    // ===== outBoundUserResponse =====

    // outBoundUserResponse(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC024", method = "outBoundUserResponse", type = Type.NORMAL,
            precondition = "Google accepts the authorization code and returns the user duclt@tlu.edu.vn (Đức Lê Trung)",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = \"http://localhost:3000/authenticate\"",
            returns = "The Google user information with email duclt@tlu.edu.vn and name \"Đức Lê Trung\" is returned. " +
                    "Google is asked with the given code, redirect address, the system client id and grant type \"authorization_code\", " +
                    "then the user information is read in JSON format with the access token Google returned")
    void UTC024_outBoundUserResponse_googleAccepted_returnUserInfo() {
        stubGoogleSuccess();

        OutBoundUserResponse result = authenticationService.outBoundUserResponse(GOOGLE_CODE, DEFAULT_REDIRECT);

        assertThat(result.getEmail()).isEqualTo(EMAIL);
        assertThat(result.getName()).isEqualTo("Đức Lê Trung");
        ArgumentCaptor<ExchangeTokenRequest> captor = ArgumentCaptor.forClass(ExchangeTokenRequest.class);
        verify(outBoundIdentityClient).exchangeToken(captor.capture());
        assertThat(captor.getValue().getCode()).isEqualTo(GOOGLE_CODE);
        assertThat(captor.getValue().getRedirectUri()).isEqualTo(DEFAULT_REDIRECT);
        assertThat(captor.getValue().getClientId()).isEqualTo(CLIENT_ID);
        assertThat(captor.getValue().getClientSecret()).isEqualTo(CLIENT_SECRET);
        assertThat(captor.getValue().getGrantType()).isEqualTo(GRANT_TYPE);
        verify(outBoundUserClient).getUserInfo(eq("json"), eq(GOOGLE_ACCESS_TOKEN));
    }

    // outBoundUserResponse(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC025", method = "outBoundUserResponse", type = Type.ABNORMAL,
            precondition = "Google rejects the authorization code (expired, already used or redirect address mismatch)",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = \"http://localhost:3000/authenticate\"",
            returns = "The user information is not requested from Google",
            exception = "Đăng nhập Google thất bại, vui lòng thử lại")
    void UTC025_outBoundUserResponse_exchangeRejected_throwAppException() {
        given(outBoundIdentityClient.exchangeToken(any(ExchangeTokenRequest.class)))
                .willThrow(googleRejected("https://oauth2.googleapis.com/token"));

        assertThatThrownBy(() -> authenticationService.outBoundUserResponse(GOOGLE_CODE, DEFAULT_REDIRECT))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.GOOGLE_LOGIN_FAILED);
        verify(outBoundUserClient, never()).getUserInfo(anyString(), anyString());
    }

    // outBoundUserResponse(String code, String redirectUri)
    @Test
    @UnitTestCase(id = "UTC026", method = "outBoundUserResponse", type = Type.ABNORMAL,
            precondition = "Google accepts the authorization code but rejects the request for user information",
            input = "code = \"google-auth-code\"\n" +
                    "redirectUri = \"http://localhost:3000/authenticate\"",
            exception = "Đăng nhập Google thất bại, vui lòng thử lại")
    void UTC026_outBoundUserResponse_userInfoRejected_throwAppException() {
        given(outBoundIdentityClient.exchangeToken(any(ExchangeTokenRequest.class)))
                .willReturn(ExchangeTokenResponse.builder().accessToken(GOOGLE_ACCESS_TOKEN).build());
        given(outBoundUserClient.getUserInfo(eq("json"), eq(GOOGLE_ACCESS_TOKEN)))
                .willThrow(googleRejected("https://www.googleapis.com/oauth2/v1/userinfo"));

        assertThatThrownBy(() -> authenticationService.outBoundUserResponse(GOOGLE_CODE, DEFAULT_REDIRECT))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.GOOGLE_LOGIN_FAILED);
    }

    // ===== getAccountInfo =====

    // getAccountInfo()
    @Test
    @UnitTestCase(id = "UTC027", method = "getAccountInfo", type = Type.NORMAL,
            precondition = "User Lê Trung Đức (account 1) is logged in and the account is active",
            input = "N/A",
            returns = "The account of Lê Trung Đức (account 1) is returned")
    void UTC027_getAccountInfo_loggedInActiveAccount_returnAccount() {
        loginAs("1");
        Account acc = account(1L, "Lê Trung", "Đức", role("STUDENT"));
        given(accountRepository.findByIdAndStatus(eq(1L))).willReturn(Optional.of(acc));

        Account result = authenticationService.getAccountInfo();

        assertThat(result).isSameAs(acc);
        assertThat(result.getId()).isEqualTo(1L);
    }

    // getAccountInfo()
    @Test
    @UnitTestCase(id = "UTC028", method = "getAccountInfo", type = Type.ABNORMAL,
            precondition = "No user is logged in",
            input = "N/A",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC028_getAccountInfo_noAuthentication_throwAppException() {
        assertThatThrownBy(() -> authenticationService.getAccountInfo())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(accountRepository);
    }

    // getAccountInfo()
    @Test
    @UnitTestCase(id = "UTC029", method = "getAccountInfo", type = Type.ABNORMAL,
            precondition = "The request comes from an anonymous visitor",
            input = "N/A",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC029_getAccountInfo_anonymousUser_throwAppException() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "anonymous-key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

        assertThatThrownBy(() -> authenticationService.getAccountInfo())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(accountRepository);
    }

    // getAccountInfo()
    @Test
    @UnitTestCase(id = "UTC030", method = "getAccountInfo", type = Type.ABNORMAL,
            precondition = "The login information of account 1 exists but has not been verified",
            input = "N/A",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC030_getAccountInfo_notAuthenticated_throwAppException() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("1", null));

        assertThatThrownBy(() -> authenticationService.getAccountInfo())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(accountRepository);
    }

    // getAccountInfo()
    @Test
    @UnitTestCase(id = "UTC031", method = "getAccountInfo", type = Type.ABNORMAL,
            precondition = "User with account 1 is logged in, but the account has been locked or deleted",
            input = "N/A",
            exception = "Tài khoản của bạn không tồn tại")
    void UTC031_getAccountInfo_accountLocked_throwAppException() {
        loginAs("1");
        given(accountRepository.findByIdAndStatus(eq(1L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.getAccountInfo())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }

    // getAccountInfo()
    @Test
    @UnitTestCase(id = "UTC032", method = "getAccountInfo", type = Type.ABNORMAL,
            precondition = "The logged-in user identifier in the token is \"abc\" (not an account number)",
            input = "N/A",
            exception = "Vui lòng xác minh danh tính")
    void UTC032_getAccountInfo_nonNumericUserId_throwAppException() {
        loginAs("abc");

        assertThatThrownBy(() -> authenticationService.getAccountInfo())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOKEN_INVALID);
        verifyNoInteractions(accountRepository);
    }

    // ===== userInfo =====

    // userInfo()
    @Test
    @UnitTestCase(id = "UTC033", method = "userInfo", type = Type.NORMAL,
            precondition = "User Lê Trung Đức (account 1) is logged in, the account is active " +
                    "and has the roles Giáo viên hướng dẫn (SUPERVISOR) and Giáo viên phản biện (EXAMINER)",
            input = "N/A",
            returns = "The name \"Lê Trung Đức\" and the roles SUPERVISOR, EXAMINER are returned")
    void UTC033_userInfo_loggedInWithRoles_returnNameAndRoles() {
        loginAs("1");
        given(accountRepository.findByIdAndStatus(eq(1L)))
                .willReturn(Optional.of(account(1L, "Lê Trung", "Đức", role("SUPERVISOR"), role("EXAMINER"))));

        UserInfoResponse response = authenticationService.userInfo();

        assertThat(response.getName()).isEqualTo("Lê Trung Đức");
        assertThat(response.getRoles()).containsExactlyInAnyOrder("SUPERVISOR", "EXAMINER");
    }

    // userInfo()
    @Test
    @UnitTestCase(id = "UTC034", method = "userInfo", type = Type.BOUNDARY,
            precondition = "User Lê Trung Đức (account 1) is logged in, the account is active but has not been assigned any role",
            input = "N/A",
            returns = "The name \"Lê Trung Đức\" is returned with an empty role list")
    void UTC034_userInfo_noRole_returnEmptyRoles() {
        loginAs("1");
        given(accountRepository.findByIdAndStatus(eq(1L)))
                .willReturn(Optional.of(account(1L, "Lê Trung", "Đức")));

        UserInfoResponse response = authenticationService.userInfo();

        assertThat(response.getName()).isEqualTo("Lê Trung Đức");
        assertThat(response.getRoles()).isEmpty();
    }

    // userInfo()
    @Test
    @UnitTestCase(id = "UTC035", method = "userInfo", type = Type.ABNORMAL,
            precondition = "No user is logged in",
            input = "N/A",
            exception = "Phiên đăng nhập của bạn đã hết hạn")
    void UTC035_userInfo_notLoggedIn_throwAppException() {
        assertThatThrownBy(() -> authenticationService.userInfo())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(accountRepository);
    }

    // userInfo()
    @Test
    @UnitTestCase(id = "UTC036", method = "userInfo", type = Type.ABNORMAL,
            precondition = "User with account 1 is logged in, but the account has been locked or deleted",
            input = "N/A",
            exception = "Tài khoản của bạn không tồn tại")
    void UTC036_userInfo_accountLocked_throwAppException() {
        loginAs("1");
        given(accountRepository.findByIdAndStatus(eq(1L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.userInfo())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }
}
