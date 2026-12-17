package vn.elearning.backend_elearing.notification.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.notification.dto.response.NotificationResponse;
import vn.elearning.backend_elearing.notification.dto.response.ReadAllResponse;
import vn.elearning.backend_elearing.notification.dto.response.UnreadCountResponse;

/** Đọc và đánh dấu thông báo trong app; chỉ trên thông báo của chính người dùng. */
public interface NotificationService {

    PageResponse<NotificationResponse> getMyNotifications(Long userId, int page, int size);

    UnreadCountResponse countUnread(Long userId);

    NotificationResponse markRead(Long userId, Long notificationId);

    ReadAllResponse markAllRead(Long userId);
}
