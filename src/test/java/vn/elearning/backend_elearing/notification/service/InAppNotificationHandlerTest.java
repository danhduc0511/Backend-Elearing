package vn.elearning.backend_elearing.notification.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.entity.Notification;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.repository.NotificationRepository;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class InAppNotificationHandlerTest {

    private NotificationRepository notificationRepository;
    private UserRepository userRepository;
    private InAppNotificationHandler handler;

    @BeforeEach
    void setUp() {
        notificationRepository = mock(NotificationRepository.class);
        userRepository = mock(UserRepository.class);
        handler = new InAppNotificationHandler(notificationRepository, userRepository, new InAppNotificationComposer());
        when(userRepository.existsById(7L)).thenReturn(true);
    }

    private static NotificationMessage message(NotificationType type, Map<String, String> params) {
        return new NotificationMessage(type, 7L, params, null);
    }

    private Notification saved() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void savesUnreadNotificationForRecipient() {
        handler.handle(message(NotificationType.COURSE_APPROVED,
                Map.of("courseId", "30", "courseSlug", "java", "courseTitle", "Java")));

        Notification n = saved();
        assertThat(n.getUserId()).isEqualTo(7L);
        assertThat(n.getType()).isEqualTo(NotificationType.COURSE_APPROVED);
        assertThat(n.getTitle()).isEqualTo("Khóa học đã được duyệt");
        assertThat(n.getLink()).isEqualTo("/courses/java");
        assertThat(n.isRead()).isFalse();
    }

    @Test
    void longContentIsCut() {
        handler.handle(message(NotificationType.COURSE_REJECTED,
                Map.of("courseId", "30", "courseTitle", "Java", "reason", "x".repeat(2000))));

        Notification n = saved();
        assertThat(n.getContent()).hasSize(InAppNotificationHandler.CONTENT_MAX).endsWith("…");
    }

    @Test
    void tooLongLinkIsDropped() {
        handler.handle(message(NotificationType.COURSE_APPROVED, Map.of("courseSlug", "a".repeat(600))));

        assertThat(saved().getLink()).isNull();
    }

    @Test
    void missingRecipientIsSkipped() {
        when(userRepository.existsById(7L)).thenReturn(false);

        handler.handle(message(NotificationType.COURSE_APPROVED, Map.of()));

        verify(notificationRepository, never()).save(any());
    }

    @Test
    void emailOnlyTypeIsSkipped() {
        handler.handle(message(NotificationType.ACCOUNT_LOCKED, Map.of()));

        verifyNoInteractions(notificationRepository, userRepository);
    }

    @Test
    void databaseErrorPropagatesForRetry() {
        when(notificationRepository.save(any())).thenThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> handler.handle(message(NotificationType.COURSE_APPROVED, Map.of())))
                .isInstanceOf(IllegalStateException.class);
    }
}
