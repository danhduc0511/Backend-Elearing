package vn.elearning.backend_elearing.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.notification.dto.InAppContent;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.entity.Notification;
import vn.elearning.backend_elearing.notification.repository.NotificationRepository;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Optional;

/**
 * Lưu một message từ queue in-app thành bản ghi notifications.
 * Người nhận không còn tồn tại thì bỏ qua (không thử lại). Lỗi DB ném ra → RabbitMQ thử lại → DLQ.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InAppNotificationHandler {

    static final int TITLE_MAX = 200;
    static final int CONTENT_MAX = 1000;
    static final int LINK_MAX = 500;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final InAppNotificationComposer composer;

    @Transactional
    public void handle(NotificationMessage message) {
        Optional<InAppContent> content = composer.compose(message);
        if (content.isEmpty()) {
            return;
        }
        if (message.recipientId() == null || !userRepository.existsById(message.recipientId())) {
            log.warn("Bỏ qua thông báo {}: không tìm thấy người nhận {}", message.type(), message.recipientId());
            return;
        }
        InAppContent c = content.get();
        Notification notification = Notification.builder()
                .userId(message.recipientId())
                .type(message.type())
                .title(cut(c.title(), TITLE_MAX))
                .content(cut(c.content(), CONTENT_MAX))
                .link(c.link() == null || c.link().length() > LINK_MAX ? null : c.link())
                .build();
        notificationRepository.save(notification);
    }

    private static String cut(String value, int max) {
        if (value == null || value.length() <= max) return value;
        return value.substring(0, max - 1) + "…";
    }
}
