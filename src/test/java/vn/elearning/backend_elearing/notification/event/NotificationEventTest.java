package vn.elearning.backend_elearing.notification.event;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.ApplicationEventPublisher;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.enums.NotificationType;

import java.net.ConnectException;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static vn.elearning.backend_elearing.notification.config.RabbitMQConfiguration.*;

class NotificationEventTest {

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final NotificationEventListener listener = new NotificationEventListener(rabbitTemplate);

    private static NotificationEvent event(NotificationType type) {
        return new NotificationEvent(new NotificationMessage(type, 7L, Map.of(), null));
    }

    @Test
    void publisherDropsNullValuesAndWrapsInEvent() {
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        Map<String, String> params = new HashMap<>();
        params.put("courseTitle", "Java");
        params.put("reason", null);

        new NotificationPublisher(events).publish(NotificationType.COURSE_APPROVED, 7L, params);

        ArgumentCaptor<NotificationEvent> captor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(events).publishEvent(captor.capture());
        NotificationMessage message = captor.getValue().message();
        assertThat(message.type()).isEqualTo(NotificationType.COURSE_APPROVED);
        assertThat(message.recipientId()).isEqualTo(7L);
        assertThat(message.params()).containsExactly(Map.entry("courseTitle", "Java"));
        assertThat(message.occurredAt()).isNotNull();
    }

    @Test
    void publisherIgnoresMissingRecipient() {
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);

        new NotificationPublisher(events).publish(NotificationType.COURSE_APPROVED, null, Map.of());

        verifyNoInteractions(events);
    }

    @Test
    void bothChannels_sendsToInAppAndEmail() {
        NotificationEvent e = event(NotificationType.COURSE_APPROVED);

        listener.onNotification(e);

        verify(rabbitTemplate).convertAndSend(NOTIFICATION_EXCHANGE, INAPP_ROUTING_KEY, e.message());
        verify(rabbitTemplate).convertAndSend(NOTIFICATION_EXCHANGE, EMAIL_ROUTING_KEY, e.message());
    }

    @Test
    void inAppOnly_sendsOnlyInApp() {
        listener.onNotification(event(NotificationType.NEW_STUDENT));
        listener.onNotification(event(NotificationType.COMMENT_REPLY));

        verify(rabbitTemplate, times(2)).convertAndSend(eq(NOTIFICATION_EXCHANGE), eq(INAPP_ROUTING_KEY), any(Object.class));
        verify(rabbitTemplate, never()).convertAndSend(anyString(), eq(EMAIL_ROUTING_KEY), any(Object.class));
    }

    @Test
    void emailOnly_sendsOnlyEmail() {
        listener.onNotification(event(NotificationType.ACCOUNT_LOCKED));

        verify(rabbitTemplate).convertAndSend(eq(NOTIFICATION_EXCHANGE), eq(EMAIL_ROUTING_KEY), any(Object.class));
        verify(rabbitTemplate, never()).convertAndSend(anyString(), eq(INAPP_ROUTING_KEY), any(Object.class));
    }

    @Test
    void brokerDown_doesNotThrowAndStillTriesOtherChannel() {
        doThrow(new AmqpConnectException(new ConnectException("refused")))
                .when(rabbitTemplate).convertAndSend(eq(NOTIFICATION_EXCHANGE), eq(INAPP_ROUTING_KEY), any(Object.class));

        assertThatCode(() -> listener.onNotification(event(NotificationType.COURSE_APPROVED))).doesNotThrowAnyException();
        verify(rabbitTemplate).convertAndSend(eq(NOTIFICATION_EXCHANGE), eq(EMAIL_ROUTING_KEY), any(Object.class));
    }
}
