package vn.elearning.backend_elearing.notification.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.elearning.backend_elearing.notification.config.RabbitMQConfiguration;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;

/**
 * Đẩy thông báo lên RabbitMQ sau khi transaction nghiệp vụ commit (rollback thì không gửi).
 * Mỗi kênh của loại thông báo là một routing key. RabbitMQ lỗi chỉ ghi WARN, API vẫn thành công.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "notification", name = "enabled", havingValue = "true", matchIfMissing = true)
public class NotificationEventListener {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotification(NotificationEvent event) {
        NotificationMessage message = event.message();
        if (message.type().inApp()) {
            send(RabbitMQConfiguration.INAPP_ROUTING_KEY, message);
        }
        if (message.type().email()) {
            send(RabbitMQConfiguration.EMAIL_ROUTING_KEY, message);
        }
    }

    private void send(String routingKey, NotificationMessage message) {
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfiguration.NOTIFICATION_EXCHANGE, routingKey, message);
        } catch (RuntimeException e) {
            log.warn("Không gửi được thông báo {} (người nhận {}) lên RabbitMQ [{}]: {}",
                    message.type(), message.recipientId(), routingKey, e.getMessage());
        }
    }
}
