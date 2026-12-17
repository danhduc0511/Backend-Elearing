package vn.elearning.backend_elearing.notification.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.MessageConverter;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.enums.NotificationType;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.elearning.backend_elearing.notification.config.RabbitMQConfiguration.*;

class RabbitMQConfigurationTest {

    final RabbitMQConfiguration config = new RabbitMQConfiguration();

    @Test
    void queuesAreDurableAndDeadLettered() {
        for (Queue q : new Queue[]{config.inAppQueue(), config.emailQueue()}) {
            assertThat(q.isDurable()).isTrue();
            assertThat(q.getArguments())
                    .containsEntry("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE)
                    .containsEntry("x-dead-letter-routing-key", DEAD_LETTER_ROUTING_KEY);
        }
        assertThat(config.inAppQueue().getName()).isEqualTo(INAPP_QUEUE);
        assertThat(config.emailQueue().getName()).isEqualTo(EMAIL_QUEUE);
        assertThat(config.deadLetterQueue().getArguments()).doesNotContainKey("x-dead-letter-exchange");
    }

    @Test
    void bindingsUseRoutingKeys() {
        Binding email = config.emailBinding(config.emailQueue(), config.notificationExchange());
        Binding inApp = config.inAppBinding(config.inAppQueue(), config.notificationExchange());
        Binding dead = config.deadLetterBinding(config.deadLetterQueue(), config.deadLetterExchange());

        assertThat(email.getExchange()).isEqualTo(NOTIFICATION_EXCHANGE);
        assertThat(email.getDestination()).isEqualTo(EMAIL_QUEUE);
        assertThat(email.getRoutingKey()).isEqualTo(EMAIL_ROUTING_KEY);
        assertThat(inApp.getDestination()).isEqualTo(INAPP_QUEUE);
        assertThat(inApp.getRoutingKey()).isEqualTo(INAPP_ROUTING_KEY);
        assertThat(dead.getExchange()).isEqualTo(DEAD_LETTER_EXCHANGE);
        assertThat(dead.getDestination()).isEqualTo(DEAD_LETTER_QUEUE);
    }

    @Test
    void converterRoundTripsNotificationMessageAsJson() {
        MessageConverter converter = config.notificationMessageConverter();
        NotificationMessage original = new NotificationMessage(NotificationType.COURSE_APPROVED, 7L,
                Map.of("courseTitle", "Lập trình Java"), Instant.parse("2026-12-17T07:30:00Z"));

        Message amqp = converter.toMessage(original, new MessageProperties());

        assertThat(amqp.getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(new String(amqp.getBody(), java.nio.charset.StandardCharsets.UTF_8)).contains("\"COURSE_APPROVED\"");
        assertThat(converter.fromMessage(amqp)).isEqualTo(original);
    }
}
