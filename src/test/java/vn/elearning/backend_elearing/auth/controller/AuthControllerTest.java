package vn.elearning.backend_elearing.auth.controller;

import vn.elearning.backend_elearing.audit.service.AuditLogService;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import vn.elearning.backend_elearing.auth.dto.LoginResponse;
import vn.elearning.backend_elearing.auth.entity.Token;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpRequest;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpResponse;
import vn.elearning.backend_elearing.auth.service.PasswordResetService;
import vn.elearning.backend_elearing.auth.service.impl.AuthServiceImpl;
import vn.elearning.backend_elearing.auth.service.impl.JwtServiceImpl;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.security.CustomAccessDeniedHandler;
import vn.elearning.backend_elearing.security.AllowAllUserAccessChecker;
import vn.elearning.backend_elearing.security.CustomAuthenticationEntryPoint;
import vn.elearning.backend_elearing.security.SecurityConfig;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.user.service.impl.UserDetailServiceImpl;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest {
    private static final String SECRET = "test-only-secret-".repeat(4);
    private static final String REFRESH_COOKIE = "refreshToken";
    private static final String EMAIL = "student@example.com";
    private static final String PASSWORD = "Test-password-123!";
    private static final String LOGIN_BODY = "{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}";
    private static final String NEW_PASSWORD = "New-password-456!";
    private static final String CHANGE_PASSWORD_BODY = "{\"oldPassword\":\"" + PASSWORD
            + "\",\"newPassword\":\"" + NEW_PASSWORD + "\"}";

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mockMvc;
    private UserRepository userRepository;
    private TokenRepository tokenRepository;
    private User user;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("testJwt", Map.of(
                "jwt.secret", SECRET,
                "jwt.access-token-expiration", "3600",
                "jwt.refresh-token-expiration", "14",
                "jwt.refresh-token-cookie-secure", "false")));
        context.register(SecurityConfig.class, CustomAccessDeniedHandler.class,
                CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class, UserDetailServiceImpl.class,
                AuthServiceImpl.class, JwtServiceImpl.class, AuthController.class,
                GlobalExceptionHandler.class, MvcConfiguration.class, ProtectedController.class);
        context.refresh();
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
        userRepository = context.getBean(UserRepository.class);
        tokenRepository = context.getBean(TokenRepository.class);
        user = User.builder()
                .id(42L)
                .email(EMAIL)
                .password(context.getBean(PasswordEncoder.class).encode(PASSWORD))
                .status(UserStatus.ACTIVE)
                .build();
        when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
    }

    @AfterEach
    void tearDown() {
        if (context != null) context.close();
    }

    @Test
    void passwordResetFlowWorksWithoutAccessToken() throws Exception {
        PasswordResetService service = context.getBean(PasswordResetService.class);
        when(service.verifyOtp(new VerifyOtpRequest(EMAIL, "012345")))
                .thenReturn(new VerifyOtpResponse("reset-token", 600));

        mockMvc.perform(post("/api/v1/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/verify-otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"otp\":\"012345\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resetToken").value("reset-token"))
                .andExpect(jsonPath("$.data.expiresInSeconds").value(600));
        mockMvc.perform(post("/api/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resetToken\":\"reset-token\",\"newPassword\":\"" + NEW_PASSWORD
                                + "\",\"confirmPassword\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
    }

    @Test
    void passwordResetRejectsInvalidInput() throws Exception {
        Map<String, String> requests = Map.of(
                "forgot-password", "{\"email\":\"not-an-email\"}",
                "verify-otp", "{\"email\":\"" + EMAIL + "\",\"otp\":\"12a\"}",
                "reset-password", "{\"resetToken\":\"t\",\"newPassword\":\"12345\",\"confirmPassword\":\"12345\"}");
        for (Map.Entry<String, String> request : requests.entrySet()) {
            mockMvc.perform(post("/api/v1/auth/" + request.getKey()).contentType(MediaType.APPLICATION_JSON)
                    .content(request.getValue())).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(context.getBean(PasswordResetService.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:3000", "http://localhost:5173", "https://elearning.vn"})
    void corsPreflightAllowsConfiguredOriginsWithoutAuthentication(String origin) throws Exception {
        mockMvc.perform(options("/test/auth/identity")
                        .header("Origin", origin)
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", origin))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andExpect(header().string("Access-Control-Max-Age", "3600"));
    }

    @Test
    void corsPreflightRejectsUnlistedOrigin() throws Exception {
        mockMvc.perform(options("/test/auth/identity")
                        .header("Origin", "https://untrusted.example")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void anonymousLoginReturnsSignedTokensAndPersistsRefreshTokenWithFourteenDayExpiry() throws Exception {
        Instant before = Instant.now();
        LoginResponse response = login();
        Instant after = Instant.now();
        JWTClaimsSet access = SignedJWT.parse(response.accessToken()).getJWTClaimsSet();
        JWTClaimsSet refresh = SignedJWT.parse(response.refreshToken()).getJWTClaimsSet();

        assertEquals("STUDENT", response.role());
        assertEquals("42", access.getSubject());
        assertEquals("ACCESS_TOKEN", access.getStringClaim("tokenType"));
        assertEquals("STUDENT", access.getStringClaim("authorities"));
        assertEquals("REFRESH_TOKEN", refresh.getStringClaim("tokenType"));
        assertNotEquals(access.getJWTID(), refresh.getJWTID());
        assertDuration(access, 3600);
        assertDuration(refresh, Duration.ofDays(14).getSeconds());
        assertEquals("42", context.getBean(JwtDecoder.class).decode(response.accessToken()).getSubject());

        ArgumentCaptor<Token> tokenCaptor = ArgumentCaptor.forClass(Token.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        Token stored = tokenCaptor.getValue();
        assertEquals(response.refreshToken(), stored.getToken());
        assertEquals(user, stored.getUser());
        assertFalse(stored.getRevoked());
        assertFalse(stored.getExpiryDate().isBefore(before.plus(Duration.ofDays(14))));
        assertFalse(stored.getExpiryDate().isAfter(after.plus(Duration.ofDays(14))));
    }

    @Test
    void accessTokenAuthenticatesProtectedRequestAndMapsRole() throws Exception {
        LoginResponse response = login();

        mockMvc.perform(get("/test/auth/identity")
                        .header("Authorization", "Bearer " + response.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("42"))
                .andExpect(jsonPath("$.authorities").value(hasItem("ROLE_STUDENT")));
    }

    @Test
    void refreshTokenCannotAuthenticateProtectedRequest() throws Exception {
        LoginResponse response = login();

        mockMvc.perform(get("/test/auth/identity")
                        .header("Authorization", "Bearer " + response.refreshToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordReturnsGenericUnauthorizedErrorWithoutSavingTokens() throws Exception {
        assertLoginFailure(LOGIN_BODY.replace(PASSWORD, "incorrect-password"));
    }

    @Test
    void unknownAccountReturnsSameUnauthorizedErrorWithoutSavingTokens() throws Exception {
        assertLoginFailure(LOGIN_BODY.replace(EMAIL, "unknown@example.com"));
    }

    @Test
    void inactiveAccountReturnsSameUnauthorizedErrorWithoutSavingTokens() throws Exception {
        user.setStatus(UserStatus.INACTIVE);
        assertLoginFailure(LOGIN_BODY);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"email\":\"not-an-email\",\"password\":\"password\"}",
            "{\"email\":\"student@example.com\",\"password\":\"\"}",
            "{\"email\":\"\",\"password\":\"password\"}"
    })
    void invalidFieldsReturnBadRequestBeforeAuthentication(String body) throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        verifyNoInteractions(userRepository, tokenRepository);
    }

    @Test
    void malformedJsonReturnsBadRequestBeforeAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userRepository, tokenRepository);
    }

    @Test
    void protectedRequestWithoutTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/test/auth/identity"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredAccessTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/test/auth/identity")
                        .header("Authorization", "Bearer " + signedToken("ACCESS_TOKEN", Instant.now().minusSeconds(600))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void signedTokenWithoutTypeCannotAuthenticateProtectedRequest() throws Exception {
        mockMvc.perform(get("/test/auth/identity")
                        .header("Authorization", "Bearer " + signedToken(null, Instant.now().plusSeconds(3600))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithCookieReturnsNewAccessTokenAndKeepsCookie() throws Exception {
        LoginResponse loginResponse = login();
        ArgumentCaptor<Token> tokenCaptor = ArgumentCaptor.forClass(Token.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        when(tokenRepository.findByToken(loginResponse.refreshToken())).thenReturn(Optional.of(tokenCaptor.getValue()));

        MvcResult result = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE, loginResponse.refreshToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Làm mới token thành công"))
                .andExpect(jsonPath("$.data.role").value("STUDENT"))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn();

        String accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.data.accessToken");
        JWTClaimsSet claims = SignedJWT.parse(accessToken).getJWTClaimsSet();
        assertEquals("42", claims.getSubject());
        assertEquals("ACCESS_TOKEN", claims.getStringClaim("tokenType"));
        mockMvc.perform(get("/test/auth/identity").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());
    }

    @Test
    void refreshWithoutCookieReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REFRESH_TOKEN.getCode()));

        verifyNoInteractions(tokenRepository);
    }

    @Test
    void refreshWithAccessTokenInCookieReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE, accessToken())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REFRESH_TOKEN.getCode()));
    }

    @Test
    void logoutRevokesRefreshTokenAndClearsCookie() throws Exception {
        Token token = Token.builder().token("stored-refresh-token").user(user).build();
        when(tokenRepository.findByToken("stored-refresh-token")).thenReturn(Optional.of(token));

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + accessToken())
                        .cookie(new Cookie(REFRESH_COOKIE, "stored-refresh-token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Đăng xuất thành công"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(header().string("Set-Cookie", containsString(REFRESH_COOKIE + "=;")))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        assertTrue(token.getRevoked());
        verify(tokenRepository).save(token);
        verifyNoInteractions(userRepository);
    }

    @Test
    void logoutWithUnknownRefreshTokenReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + accessToken())
                        .cookie(new Cookie(REFRESH_COOKIE, "missing-token")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.REFRESH_TOKEN_NOT_FOUND.getCode()));

        verify(tokenRepository, never()).save(any(Token.class));
    }

    @Test
    void logoutWithoutCookieReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + accessToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.REFRESH_TOKEN_NOT_FOUND.getCode()));

        verifyNoInteractions(userRepository, tokenRepository);
    }

    @Test
    void logoutWithoutAccessTokenReturnsUnauthorizedAndKeepsRefreshToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(new Cookie(REFRESH_COOKIE, "stored-refresh-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));

        verifyNoInteractions(userRepository, tokenRepository);
    }

    @Test
    void changePasswordUsesJwtSubjectAndReturnsSuccess() throws Exception {
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + accessToken())
                        .contentType(MediaType.APPLICATION_JSON).content(CHANGE_PASSWORD_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Đổi mật khẩu thành công. Vui lòng đăng nhập lại!"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        assertTrue(context.getBean(PasswordEncoder.class).matches(NEW_PASSWORD, user.getPassword()));
        verify(userRepository).findById(42L);
        verify(userRepository).save(user);
        verify(tokenRepository).deleteByUser(user);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"oldPassword\":\"\",\"newPassword\":\"valid-password\"}",
            "{\"oldPassword\":\"old-password\",\"newPassword\":\"\"}",
            "{\"oldPassword\":\"old-password\",\"newPassword\":\"12345\"}"
    })
    void changePasswordRejectsInvalidFields(String body) throws Exception {
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + accessToken())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        verifyNoInteractions(userRepository, tokenRepository);
    }

    @Test
    void changePasswordWithWrongOldPasswordReturnsBadRequest() throws Exception {
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CHANGE_PASSWORD_BODY.replace(PASSWORD, "wrong-password")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PASSWORD_NOT_MATCH.getCode()));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(tokenRepository);
    }

    @Test
    void changePasswordWithSamePasswordReturnsBadRequest() throws Exception {
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CHANGE_PASSWORD_BODY.replace(NEW_PASSWORD, PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.SAME_OLD_PASSWORD.getCode()));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(tokenRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", CHANGE_PASSWORD_BODY})
    void anonymousChangePasswordReturnsUnauthenticated(String body) throws Exception {
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/change-password"));

        verifyNoInteractions(userRepository, tokenRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "GET /api/v1/courses",
            "GET /api/v1/courses/slug/java-basic",
            "GET /api/v1/lessons/1",
            "GET /api/v1/comments/posts/1",
            "GET /api/v1/users/1",
            "POST /api/v1/auth/logout",
            "POST /api/v1/files/upload/image"
    })
    void everyApiExceptLoginRegisterAndRefreshRequiresAccessToken(String request) throws Exception {
        String[] parts = request.split(" ");
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .request(org.springframework.http.HttpMethod.valueOf(parts[0]), parts[1]))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/auth/logout", "/api/v1/auth/change-password"})
    void accountEndpointsRejectRefreshTokenAsBearer(String path) throws Exception {
        String refreshToken = context.getBean(JwtServiceImpl.class).generateRefreshToken(42L);

        mockMvc.perform(post(path)
                        .header("Authorization", "Bearer " + refreshToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userRepository, tokenRepository);
    }

    private String accessToken() {
        return context.getBean(JwtServiceImpl.class).generateAccessToken(42L, "STUDENT");
    }

    private LoginResponse login() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.role").value("STUDENT"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/v1/auth")))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=" + Duration.ofDays(14).getSeconds())))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        Cookie refreshCookie = result.getResponse().getCookie(REFRESH_COOKIE);
        assertNotNull(refreshCookie);
        return new LoginResponse(JsonPath.read(body, "$.data.accessToken"),
                refreshCookie.getValue(), JsonPath.read(body, "$.data.role"));
    }

    private void assertLoginFailure(String body) throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.AUTHENTICATION_FAILED.getCode()))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/login"))
                .andExpect(jsonPath("$.data").doesNotExist());

        verifyNoInteractions(tokenRepository);
    }

    private void assertDuration(JWTClaimsSet claims, long expectedSeconds) {
        long seconds = Duration.between(claims.getIssueTime().toInstant(), claims.getExpirationTime().toInstant()).getSeconds();
        assertTrue(seconds >= expectedSeconds && seconds <= expectedSeconds + 1);
    }

    private String signedToken(String type, Instant expiration) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("42").expirationTime(Date.from(expiration))
                .claim("tokenType", type).claim("authorities", "STUDENT").build();
        JWSObject token = new JWSObject(new JWSHeader(JWSAlgorithm.HS512), new Payload(claims.toJSONObject()));
        token.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return token.serialize();
    }

    @RestController
    static class ProtectedController {
        @GetMapping("/test/auth/identity")
        Map<String, Object> identity(Authentication authentication) {
            return Map.of("userId", authentication.getName(), "authorities",
                    authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class MvcConfiguration {
        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }

        @Bean
        TokenRepository tokenRepository() {
            return mock(TokenRepository.class);
        }

        @Bean
        PasswordResetService passwordResetService() {
            return mock(PasswordResetService.class);
        }

        @Bean
        AuditLogService auditLogService() {
            return mock(AuditLogService.class);
        }
    }
}
