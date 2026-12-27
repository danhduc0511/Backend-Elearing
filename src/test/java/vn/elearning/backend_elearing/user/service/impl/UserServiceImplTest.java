package vn.elearning.backend_elearing.user.service.impl;

import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.security.UserAccessChecker;
import vn.elearning.backend_elearing.user.dto.request.UpdateUserRequest;
import vn.elearning.backend_elearing.user.dto.response.UserResponse;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserServiceImplTest {
    private static final String AVATAR = "https://res.cloudinary.com/demo/image/upload/elearing/images/a.jpg";

    private UserRepository userRepository;
    private FileService fileService;
    private TokenRepository tokenRepository;
    private UserAccessChecker userAccessChecker;
    private AuditLogService auditLogService;
    private UserServiceImpl userService;
    private User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        fileService = mock(FileService.class);
        tokenRepository = mock(TokenRepository.class);
        userAccessChecker = mock(UserAccessChecker.class);
        auditLogService = mock(AuditLogService.class);
        userService = new UserServiceImpl(mock(PasswordEncoder.class), userRepository, fileService,
                tokenRepository, userAccessChecker, auditLogService);
        user = User.builder().id(7L).email("me@example.com").fullName("Me").build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private UpdateUserRequest request(String email, String avatarUrl) {
        return new UpdateUserRequest(null, email, null, null, null, avatarUrl);
    }

    @Test
    void updatesOnlyAvatarOfCurrentUser() {
        UserResponse response = userService.updateUser(7L, request(null, AVATAR));

        assertEquals(AVATAR, user.getAvatarUrl());
        assertEquals(AVATAR, response.avatarUrl());
        assertEquals("me@example.com", response.email());
        verify(userRepository).save(user);
    }

    @Test
    void keepsAvatarWhenNotSent() {
        user.setAvatarUrl(AVATAR);

        UserResponse response = userService.updateUser(7L, request(null, null));

        assertEquals(AVATAR, response.avatarUrl());
    }

    @Test
    void acceptsOwnCurrentEmail() {
        userService.updateUser(7L, request("me@example.com", AVATAR));

        verify(userRepository, never()).existsByEmail(any());
        assertEquals(AVATAR, user.getAvatarUrl());
    }

    @Test
    void rejectsEmailOfAnotherUser() {
        when(userRepository.existsByEmail("other@example.com")).thenReturn(true);

        AppException exception = assertThrows(AppException.class,
                () -> userService.updateUser(7L, request("other@example.com", AVATAR)));

        assertEquals(ErrorCode.USER_EXSITED, exception.getErrorCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void rejectsUnknownUser() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class,
                () -> userService.updateUser(99L, request(null, AVATAR)));

        assertEquals(ErrorCode.USER_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    void rejectsInactiveUser() {
        user.setStatus(UserStatus.INACTIVE);

        AppException exception = assertThrows(AppException.class,
                () -> userService.updateUser(7L, request(null, AVATAR)));

        assertEquals(ErrorCode.USER_NOT_FOUND, exception.getErrorCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void getMeRejectsInactiveUser() {
        user.setStatus(UserStatus.INACTIVE);

        AppException exception = assertThrows(AppException.class, () -> userService.getMe(7L));

        assertEquals(ErrorCode.USER_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    void deletesOldAvatarOnCloudinaryWhenAvatarChanges() {
        String oldAvatar = "https://res.cloudinary.com/demo/image/upload/v1700000000/elearing/images/old.png";
        user.setAvatarUrl(oldAvatar);

        userService.updateUser(7L, request(null, "  " + AVATAR + "  "));

        assertEquals(AVATAR, user.getAvatarUrl());
        verify(fileService).deleteByUrl(oldAvatar);
    }

    @Test
    void keepsOldAvatarWhenSameUrlIsSent() {
        user.setAvatarUrl(AVATAR);

        userService.updateUser(7L, request(null, AVATAR));

        verifyNoInteractions(fileService);
    }

    @Test
    void deleteUserRevokesTokensAndEvictsAccessCache() {
        when(userRepository.findUserById(7L)).thenReturn(Optional.of(user));

        UserResponse response = userService.deleteUser(7L);

        assertEquals("INACTIVE", response.userStatus());
        verify(tokenRepository).deleteByUser(user);
        verify(userAccessChecker).evict(7L);
        verify(auditLogService).record(AuditAction.USER_DELETED, AuditTargetType.USER, 7L, "me@example.com");
    }
}
