package vn.elearning.backend_elearing.auth.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.auth.dto.ForgotPasswordRequest;
import vn.elearning.backend_elearing.auth.dto.ResetPasswordRequest;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpRequest;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpResponse;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.auth.service.PasswordResetMailer;
import vn.elearning.backend_elearing.auth.service.PasswordResetStore;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PasswordResetServiceImplTest {
    private static final String EMAIL = "student@example.com";
    private static final String OTP = "012345";

    private final UserRepository userRepository = mock(UserRepository.class);
    private final TokenRepository tokenRepository = mock(TokenRepository.class);
    private final AuditLogService auditLogService = mock(AuditLogService.class);
    private final PasswordResetStore store = mock(PasswordResetStore.class);
    private final PasswordResetMailer mailer = mock(PasswordResetMailer.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final PasswordResetServiceImpl service = new PasswordResetServiceImpl(
            userRepository, tokenRepository, passwordEncoder, auditLogService, store, mailer);
    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder().id(42L).email(EMAIL).fullName("Nguyễn A")
                .password(passwordEncoder.encode("old-password")).status(UserStatus.ACTIVE).build();
        when(userRepository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        when(store.tryAcquireSend(EMAIL)).thenReturn(true);
    }

    @Test
    void sendOtpStoresHashAndMailsSixDigits() {
        service.sendOtp(new ForgotPasswordRequest(EMAIL));

        ArgumentCaptor<String> otp = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(mailer).sendOtpAsync(eq(EMAIL), eq("Nguyễn A"), otp.capture());
        verify(store).saveOtp(eq(EMAIL), hash.capture());
        assertThat(otp.getValue()).matches("[0-9]{6}");
        assertThat(hash.getValue()).isNotEqualTo(otp.getValue());
        assertThat(passwordEncoder.matches(otp.getValue(), hash.getValue())).isTrue();
    }

    @Test
    void sendOtpForUnknownOrLockedAccountLooksTheSameButSendsNothing() {
        when(store.tryAcquireSend("unknown@example.com")).thenReturn(true);
        user.setStatus(lockedStatus());

        service.sendOtp(new ForgotPasswordRequest("unknown@example.com"));
        service.sendOtp(new ForgotPasswordRequest(EMAIL));

        verify(store).saveOtp(eq("unknown@example.com"), anyString());
        verify(store).saveOtp(eq(EMAIL), anyString());
        verifyNoInteractions(mailer);
    }

    @Test
    void sendOtpRejectsWhenRequestedTooSoon() {
        when(store.tryAcquireSend(EMAIL)).thenReturn(false);

        assertError(() -> service.sendOtp(new ForgotPasswordRequest(EMAIL)), ErrorCode.OTP_REQUEST_TOO_SOON);
        verify(store, never()).saveOtp(any(), any());
        verifyNoInteractions(mailer);
    }

    @Test
    void verifyOtpReturnsResetTokenBoundToUser() {
        when(store.startOtpAttempt(EMAIL)).thenReturn(Optional.of(passwordEncoder.encode(OTP)));
        when(store.consumeOtp(EMAIL)).thenReturn(true);

        VerifyOtpResponse response = service.verifyOtp(new VerifyOtpRequest(EMAIL, OTP));

        assertThat(response.resetToken()).hasSizeGreaterThanOrEqualTo(43);
        assertThat(response.expiresInSeconds()).isEqualTo(600);
        verify(store).saveResetToken(response.resetToken(), 42L);
    }

    @Test
    void verifyOtpRejectsWrongExpiredOrAlreadyUsedOtp() {
        VerifyOtpRequest request = new VerifyOtpRequest(EMAIL, OTP);

        when(store.startOtpAttempt(EMAIL)).thenReturn(Optional.empty());
        assertError(() -> service.verifyOtp(request), ErrorCode.INVALID_OTP);

        when(store.startOtpAttempt(EMAIL)).thenReturn(Optional.of(passwordEncoder.encode("999999")));
        assertError(() -> service.verifyOtp(request), ErrorCode.INVALID_OTP);
        verify(store, never()).consumeOtp(any());

        // Request song song khác đã dùng OTP trước
        when(store.startOtpAttempt(EMAIL)).thenReturn(Optional.of(passwordEncoder.encode(OTP)));
        when(store.consumeOtp(EMAIL)).thenReturn(false);
        assertError(() -> service.verifyOtp(request), ErrorCode.INVALID_OTP);

        verify(store, never()).saveResetToken(any(), any());
    }

    @Test
    void verifyOtpRejectsUnknownAccountEvenWithMatchingOtp() {
        String unknown = "unknown@example.com";
        when(store.startOtpAttempt(unknown)).thenReturn(Optional.of(passwordEncoder.encode(OTP)));
        when(store.consumeOtp(unknown)).thenReturn(true);

        assertError(() -> service.verifyOtp(new VerifyOtpRequest(unknown, OTP)), ErrorCode.INVALID_OTP);
        verify(store, never()).saveResetToken(any(), any());
    }

    @Test
    void resetPasswordStoresHashDeletesSessionsAndAudits() {
        when(store.consumeResetToken("token")).thenReturn(Optional.of(42L));

        service.resetPassword(new ResetPasswordRequest("token", "new-password", "new-password"));

        assertThat(passwordEncoder.matches("new-password", user.getPassword())).isTrue();
        verify(userRepository).save(user);
        verify(tokenRepository).deleteByUser(user);
        verify(auditLogService).record(user, AuditAction.PASSWORD_CHANGED, AuditTargetType.USER, 42L, null);
    }

    @Test
    void resetPasswordMismatchKeepsResetToken() {
        assertError(() -> service.resetPassword(new ResetPasswordRequest("token", "new-password", "other")),
                ErrorCode.PASSWORD_CONFIRM_NOT_MATCH);
        verifyNoInteractions(store);
    }

    @Test
    void resetPasswordRejectsInvalidTokenAndLockedAccount() {
        ResetPasswordRequest request = new ResetPasswordRequest("token", "new-password", "new-password");
        when(store.consumeResetToken("token")).thenReturn(Optional.empty());
        assertError(() -> service.resetPassword(request), ErrorCode.INVALID_RESET_TOKEN);

        when(store.consumeResetToken("token")).thenReturn(Optional.of(42L));
        user.setStatus(lockedStatus());
        assertError(() -> service.resetPassword(request), ErrorCode.INVALID_RESET_TOKEN);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(tokenRepository, auditLogService);
    }

    private static UserStatus lockedStatus() {
        for (UserStatus status : UserStatus.values()) {
            if (status != UserStatus.ACTIVE) return status;
        }
        throw new IllegalStateException();
    }

    private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }
}
