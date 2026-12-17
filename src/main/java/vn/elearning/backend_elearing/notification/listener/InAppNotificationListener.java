package vn.elearning.backend_elearing.notification.listener;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.notification.config.RabbitMQConfiguration;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.service.InAppNotificationHandler;

/** Nhận message từ queue in-app và lưu thành thông báo. Lỗi → thử lại 3 lần → DLQ. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "notification", name = "enabled", havingValue = "true", matchIfMissing = true)
public class InAppNotificationListener {

    private final InAppNotificationHandler handler;

    @RabbitListener(queues = RabbitMQConfiguration.INAPP_QUEUE)
    public void onMessage(NotificationMessage message) {
        handler.handle(message);
    }
}
