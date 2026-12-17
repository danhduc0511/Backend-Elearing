package vn.elearning.backend_elearing.notification.listener;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.notification.config.RabbitMQConfiguration;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.service.EmailNotificationHandler;

/**
 * Nhận message từ queue email và gửi mail. Lỗi ném ra ngoài → RabbitMQ thử lại 3 lần → DLQ.
 * Tắt bằng notification.enabled=false.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "notification", name = "enabled", havingValue = "true", matchIfMissing = true)
public class EmailNotificationListener {

    private final EmailNotificationHandler handler;

    @RabbitListener(queues = RabbitMQConfiguration.EMAIL_QUEUE)
    public void onMessage(NotificationMessage message) {
        handler.handle(message);
    }
}
