package vn.elearning.backend_elearing.auth.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.elearning.backend_elearing.auth.dto.ChangePasswordRequest;
import vn.elearning.backend_elearing.auth.dto.LogoutRequest;
import vn.elearning.backend_elearing.auth.entity.Token;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.auth.service.JwtService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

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
    private AuthServiceImpl service;
    private User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        tokenRepository = mock(TokenRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        service = new AuthServiceImpl(userRepository, tokenRepository,
                mock(AuthenticationManager.class), mock(JwtService.class), passwordEncoder);
        user = User.builder().id(42L).password(passwordEncoder.encode(OLD_PASSWORD)).build();
    }

    @Test
    void logoutRevokesStoredRefreshToken() {
        Token token = Token.builder().token("refresh-token").user(user).build();
        when(tokenRepository.findByToken("refresh-token")).thenReturn(Optional.of(token));

        service.logout(new LogoutRequest("refresh-token"));

        assertTrue(token.getRevoked());
        verify(tokenRepository).save(token);
        verifyNoInteractions(userRepository);
    }

    @Test
    void logoutRejectsUnknownRefreshToken() {
        when(tokenRepository.findByToken("missing-token")).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class,
                () -> service.logout(new LogoutRequest("missing-token")));

        assertEquals(ErrorCode.REFRESH_TOKEN_NOT_FOUND, exception.getErrorCode());
        verify(tokenRepository, never()).save(any(Token.class));
    }

    @Test
    void logoutAcceptsAlreadyRevokedToken() {
        Token token = Token.builder().token("refresh-token").user(user).revoked(true).build();
        when(tokenRepository.findByToken("refresh-token")).thenReturn(Optional.of(token));

        service.logout(new LogoutRequest("refresh-token"));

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
}
