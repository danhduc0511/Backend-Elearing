package vn.elearning.backend_elearing.notification.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.notification.config.NotificationProperties;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.exception.EmailSendException;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static vn.elearning.backend_elearing.notification.dto.NotificationParams.*;

class EmailNotificationHandlerTest {

    UserRepository userRepository;
    EmailService emailService;
    EmailNotificationHandler handler;
    final User user = User.builder().id(7L).fullName("A").email("a@example.com").build();

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        emailService = mock(EmailService.class);
        NotificationEmailComposer composer = new NotificationEmailComposer(new NotificationProperties("x", null, null));
        handler = new EmailNotificationHandler(userRepository, composer, emailService);
    }

    @Test
    void sendsEmailToRecipient() {
        when(userRepository.findUserById(7L)).thenReturn(Optional.of(user));

        handler.handle(new NotificationMessage(NotificationType.COURSE_APPROVED, 7L,
                Map.of(COURSE_SLUG, "java", COURSE_TITLE, "Java"), null));

        verify(emailService).sendHtmlEmail(eq("a@example.com"), eq("Khóa học \"Java\" đã được duyệt"),
                eq("course-approved"), argThat(v -> "http://localhost:5173/courses/java".equals(v.get("actionUrl"))));
    }

    @Test
    void missingRecipient_skips() {
        when(userRepository.findUserById(7L)).thenReturn(Optional.empty());

        handler.handle(new NotificationMessage(NotificationType.COURSE_APPROVED, 7L, Map.of(), null));

        verifyNoInteractions(emailService);
    }

    @Test
    void inAppOnlyType_skips() {
        when(userRepository.findUserById(7L)).thenReturn(Optional.of(user));

        handler.handle(new NotificationMessage(NotificationType.NEW_STUDENT, 7L, Map.of(), null));

        verifyNoInteractions(emailService);
    }

    @Test
    void sendFailure_propagatesForRetry() {
        when(userRepository.findUserById(7L)).thenReturn(Optional.of(user));
        doThrow(new EmailSendException("down", null)).when(emailService).sendHtmlEmail(any(), any(), any(), any());

        assertThatThrownBy(() -> handler.handle(new NotificationMessage(NotificationType.ACCOUNT_LOCKED, 7L, Map.of(), null)))
                .isInstanceOf(EmailSendException.class);
    }
}
