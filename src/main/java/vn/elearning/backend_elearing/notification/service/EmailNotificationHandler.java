package vn.elearning.backend_elearing.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import vn.elearning.backend_elearing.notification.dto.EmailContent;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Optional;

/**
 * Xử lý 1 message của kênh email: tìm người nhận, dựng email, gửi.
 * {@code @RabbitListener} của queue email gọi {@link #handle} (gắn ở task 1.3).
 * Lỗi gửi mail ném {@code EmailSendException} ra ngoài để RabbitMQ thử lại rồi đưa vào DLQ.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailNotificationHandler {

    private final UserRepository userRepository;
    private final NotificationEmailComposer composer;
    private final EmailService emailService;

    public void handle(NotificationMessage message) {
        Optional<User> recipient = userRepository.findUserById(message.recipientId());
        if (recipient.isEmpty()) {
            log.warn("Bỏ qua email {}: không tìm thấy người nhận id={}", message.type(), message.recipientId());
            return;
        }
        Optional<EmailContent> content = composer.compose(message, recipient.get());
        if (content.isEmpty()) {
            log.debug("Loại {} không gửi email", message.type());
            return;
        }
        EmailContent email = content.get();
        emailService.sendHtmlEmail(recipient.get().getEmail(), email.subject(), email.templateName(), email.variables());
    }
}
