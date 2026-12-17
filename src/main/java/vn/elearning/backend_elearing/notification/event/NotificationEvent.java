package vn.elearning.backend_elearing.notification.event;

import vn.elearning.backend_elearing.notification.dto.NotificationMessage;

/** Sự kiện Spring nội bộ; được đẩy lên RabbitMQ sau khi transaction commit. */
public record NotificationEvent(NotificationMessage message) {
}
