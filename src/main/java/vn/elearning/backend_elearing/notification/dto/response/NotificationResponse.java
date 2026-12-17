package vn.elearning.backend_elearing.notification.dto.response;

import vn.elearning.backend_elearing.notification.entity.Notification;
import vn.elearning.backend_elearing.notification.enums.NotificationType;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String title,
        String content,
        String link,
        boolean read,
        Instant createdAt,
        Instant readAt
) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getContent(), n.getLink(),
                n.isRead(), n.getCreatedAt(), n.getReadAt());
    }
}
