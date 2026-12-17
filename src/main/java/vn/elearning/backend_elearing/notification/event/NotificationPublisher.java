package vn.elearning.backend_elearing.notification.event;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.enums.NotificationType;

import java.util.HashMap;
import java.util.Map;

/**
 * Điểm duy nhất service nghiệp vụ gọi để báo một thông báo.
 * Chỉ phát sự kiện Spring; việc gửi RabbitMQ diễn ra sau khi transaction commit
 * ({@link NotificationEventListener}).
 */
@Component
@RequiredArgsConstructor
public class NotificationPublisher {

    private final ApplicationEventPublisher eventPublisher;

    /** Giá trị null trong params bị bỏ qua. Không có người nhận thì không làm gì. */
    public void publish(NotificationType type, Long recipientId, Map<String, String> params) {
        if (type == null || recipientId == null) {
            return;
        }
        Map<String, String> clean = new HashMap<>();
        if (params != null) {
            params.forEach((k, v) -> {
                if (k != null && v != null) clean.put(k, v);
            });
        }
        eventPublisher.publishEvent(new NotificationEvent(new NotificationMessage(type, recipientId, clean, null)));
    }
}
