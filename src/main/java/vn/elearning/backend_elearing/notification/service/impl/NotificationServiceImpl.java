package vn.elearning.backend_elearing.notification.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.notification.dto.response.NotificationResponse;
import vn.elearning.backend_elearing.notification.dto.response.ReadAllResponse;
import vn.elearning.backend_elearing.notification.dto.response.UnreadCountResponse;
import vn.elearning.backend_elearing.notification.entity.Notification;
import vn.elearning.backend_elearing.notification.repository.NotificationRepository;
import vn.elearning.backend_elearing.notification.service.NotificationService;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    static final int MAX_PAGE_SIZE = 50;

    private final NotificationRepository notificationRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getMyNotifications(Long userId, int page, int size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        // Mới nhất trước; id làm khóa phụ để thứ tự ổn định khi trùng thời gian
        PageRequest pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.from(notificationRepository.findByUserId(userId, pageable)
                .map(NotificationResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCountResponse countUnread(Long userId) {
        return new UnreadCountResponse(notificationRepository.countByUserIdAndReadFalse(userId));
    }

    // Đã đọc rồi thì giữ nguyên readAt (gọi lại không lỗi)
    @Override
    @Transactional
    public NotificationResponse markRead(Long userId, Long notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.NOTIFICATION_NOT_FOUND));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
        }
        return NotificationResponse.from(notification);
    }

    @Override
    @Transactional
    public ReadAllResponse markAllRead(Long userId) {
        return new ReadAllResponse(notificationRepository.markAllRead(userId, Instant.now()));
    }
}
