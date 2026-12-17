package vn.elearning.backend_elearing.notification.dto;

import vn.elearning.backend_elearing.notification.enums.NotificationType;

import java.time.Instant;
import java.util.Map;

/**
 * Message gửi qua RabbitMQ cho một thông báo.
 *
 * @param type        loại thông báo
 * @param recipientId id người nhận
 * @param params      dữ liệu kèm theo, khóa xem {@link NotificationParams}
 * @param occurredAt  lúc sự kiện xảy ra
 */
public record NotificationMessage(
        NotificationType type,
        Long recipientId,
        Map<String, String> params,
        Instant occurredAt
) {
    public NotificationMessage {
        params = params == null ? Map.of() : Map.copyOf(params);
        if (occurredAt == null) occurredAt = Instant.now();
    }

    public String param(String key) {
        return params.get(key);
    }
}
