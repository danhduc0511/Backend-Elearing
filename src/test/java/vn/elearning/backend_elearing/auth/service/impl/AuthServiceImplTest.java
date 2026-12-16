package vn.elearning.backend_elearing.auth.service.impl;

import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import vn.elearning.backend_elearing.auth.dto.LoginRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.elearning.backend_elearing.auth.dto.ChangePasswordRequest;
import vn.elearning.backend_elearing.auth.dto.LoginResponse;
import vn.elearning.backend_elearing.auth.entity.Token;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.auth.service.JwtService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceImplTest {
    private static final String OLD_PASSWORD = "Old-password-123!";
    private static final String NEW_PASSWORD = "New-password-456!";

    private UserRepository userRepository;
    private TokenRepository tokenRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthServiceImpl service;
    private AuthenticationManager authenticationManager;
    private AuditLogService auditLogService;
    private User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        tokenRepository = mock(TokenRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = mock(JwtService.class);
        authenticationManager = mock(AuthenticationManager.class);
        auditLogService = mock(AuditLogService.class);
        service = new AuthServiceImpl(userRepository, tokenRepository,
                authenticationManager, jwtService, passwordEncoder, auditLogService);
        user = User.builder().id(42L).role(UserRole.STUDENT)
                .password(passwordEncoder.encode(OLD_PASSWORD)).build();
    }

    @Test
    void refreshTokenIssuesNewAccessTokenAndKeepsRefreshToken() {
        Token token = Token.builder().token("refresh-token").user(user)
                .expiryDate(Instant.now().plus(1, ChronoUnit.DAYS)).build();
        when(tokenRepository.findByToken("refresh-token")).thenReturn(Optional.of(token));
        when(jwtService.generateAccessToken(42L, "STUDENT")).thenReturn("new-access-token");

        LoginResponse response = service.refreshToken("refresh-token");

        assertEquals("new-access-token", response.accessToken());
        assertEquals("refresh-token", response.refreshToken());
        assertEquals("STUDENT", response.role());
        verify(tokenRepository, never()).save(any(Token.class));
        verify(jwtService, never()).generateRefreshToken(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void refreshTokenRejectsMissingCookie(String refreshToken) {
        AppException exception = assertThrows(AppException.class, () -> service.refreshToken(refreshToken));

        assertEquals(ErrorCode.INVALID_REFRESH_TOKEN, exception.getErrorCode());
        verifyNoInteractions(tokenRepository, jwtService);
    }

    @Test
    void refreshTokenRejectsUnknownToken() {
        when(tokenRepository.findByToken("missing-token")).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.refreshToken("missing-token"));

        assertEquals(ErrorCode.INVALID_REFRESH_TOKEN, exception.getErrorCode());
        verifyNoInteractions(jwtService);
    }

    @Test
    void refreshTokenRejectsRevokedToken() {
        Token token = Token.builder().token("refresh-token").user(user).revoked(true)
                .expiryDate(Instant.now().plus(1, ChronoUnit.DAYS)).build();
        when(tokenRepository.findByToken("refresh-token")).thenReturn(Optional.of(token));

        AppException exception = assertThrows(AppException.class, () -> service.refreshToken("refresh-token"));

        assertEquals(ErrorCode.INVALID_REFRESH_TOKEN, exception.getErrorCode());
        verifyNoInteractions(jwtService);
    }

    @Test
    void refreshTokenRejectsExpiredToken() {
        Token token = Token.builder().token("refresh-token").user(user)
                .expiryDate(Instant.now().minusSeconds(1)).build();
        when(tokenRepository.findByToken("refresh-token")).thenReturn(Optional.of(token));

        AppException exception = assertThrows(AppException.class, () -> service.refreshToken("refresh-token"));

        assertEquals(ErrorCode.INVALID_REFRESH_TOKEN, exception.getErrorCode());
        verifyNoInteractions(jwtService);
    }

    @Test
    void refreshTokenRejectsInactiveUser() {
        user.setStatus(UserStatus.INACTIVE);
        Token token = Token.builder().token("refresh-token").user(user)
                .expiryDate(Instant.now().plus(1, ChronoUnit.DAYS)).build();
        when(tokenRepository.findByToken("refresh-token")).thenReturn(Optional.of(token));

        AppException exception = assertThrows(AppException.class, () -> service.refreshToken("refresh-token"));

        assertEquals(ErrorCode.AUTHENTICATION_FAILED, exception.getErrorCode());
        verifyNoInteractions(jwtService);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void logoutRejectsMissingCookie(String refreshToken) {
        AppException exception = assertThrows(AppException.class, () -> service.logout(refreshToken));

        assertEquals(ErrorCode.REFRESH_TOKEN_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(tokenRepository);
    }

    @Test
    void logoutRevokesStoredRefreshToken() {
        Token token = Token.builder().token("refresh-token").user(user).build();
        when(tokenRepository.findByToken("refresh-token")).thenReturn(Optional.of(token));

        service.logout("refresh-token");

        assertTrue(token.getRevoked());
        verify(tokenRepository).save(token);
        verifyNoInteractions(userRepository);
    }

    @Test
    void logoutRejectsUnknownRefreshToken() {
        when(tokenRepository.findByToken("missing-token")).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class,
                () -> service.logout("missing-token"));

        assertEquals(ErrorCode.REFRESH_TOKEN_NOT_FOUND, exception.getErrorCode());
        verify(tokenRepository, never()).save(any(Token.class));
    }

    @Test
    void logoutAcceptsAlreadyRevokedToken() {
        Token token = Token.builder().token("refresh-token").user(user).revoked(true).build();
        when(tokenRepository.findByToken("refresh-token")).thenReturn(Optional.of(token));

        service.logout("refresh-token");

        assertTrue(token.getRevoked());
        verify(tokenRepository).save(token);
    }

    @Test
    void changePasswordStoresHashAndDeletesAllUserRefreshTokens() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        String oldHash = user.getPassword();

        service.changePassword(42L, new ChangePasswordRequest(OLD_PASSWORD, NEW_PASSWORD));

        assertNotEquals(NEW_PASSWORD, user.getPassword());
        assertNotEquals(oldHash, user.getPassword());
        assertTrue(passwordEncoder.matches(NEW_PASSWORD, user.getPassword()));
        assertFalse(passwordEncoder.matches(OLD_PASSWORD, user.getPassword()));
        verify(userRepository).save(user);
        verify(tokenRepository).deleteByUser(user);
    }

    @Test
    void changePasswordRejectsUnknownUser() {
        when(userRepository.findById(42L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class,
                () -> service.changePassword(42L, new ChangePasswordRequest(OLD_PASSWORD, NEW_PASSWORD)));

        assertEquals(ErrorCode.USER_NOT_FOUND, exception.getErrorCode());
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(tokenRepository);
    }

    @Test
    void changePasswordRejectsWrongOldPasswordWithoutModifyingUserOrTokens() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        String oldHash = user.getPassword();

        AppException exception = assertThrows(AppException.class,
                () -> service.changePassword(42L, new ChangePasswordRequest("wrong-password", NEW_PASSWORD)));

        assertEquals(ErrorCode.PASSWORD_NOT_MATCH, exception.getErrorCode());
        assertEquals(oldHash, user.getPassword());
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(tokenRepository);
    }

    @Test
    void changePasswordRejectsSamePasswordWithoutModifyingUserOrTokens() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        String oldHash = user.getPassword();

        AppException exception = assertThrows(AppException.class,
                () -> service.changePassword(42L, new ChangePasswordRequest(OLD_PASSWORD, OLD_PASSWORD)));

        assertEquals(ErrorCode.SAME_OLD_PASSWORD, exception.getErrorCode());
        assertEquals(oldHash, user.getPassword());
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(tokenRepository);
    }

    @Test
    void loginSuccessIsAudited() {
        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        when(jwtService.generateAccessToken(42L, "STUDENT")).thenReturn("access");
        when(jwtService.generateRefreshToken(42L)).thenReturn("refresh");

        service.login(new LoginRequest("s@x.vn", OLD_PASSWORD));

        verify(auditLogService).record(user, AuditAction.LOGIN_SUCCESS, AuditTargetType.USER, 42L, null);
    }

    @Test
    void wrongPasswordIsAuditedAndStillFails() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("s@x.vn", "wrong-pass")));

        verify(auditLogService).recordLoginFailed("s@x.vn", "Sai email hoặc mật khẩu");
        verify(tokenRepository, never()).save(any());
    }

    @Test
    void lockedAccountLoginIsAuditedWithReason() {
        when(authenticationManager.authenticate(any())).thenThrow(new DisabledException("disabled"));

        assertThrows(DisabledException.class,
                () -> service.login(new LoginRequest("s@x.vn", OLD_PASSWORD)));

        verify(auditLogService).recordLoginFailed("s@x.vn", "Tài khoản không còn hoạt động");
    }
}
