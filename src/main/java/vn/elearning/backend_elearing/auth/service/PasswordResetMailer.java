package vn.elearning.backend_elearing.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.notification.exception.EmailSendException;
import vn.elearning.backend_elearing.notification.service.EmailService;

import java.util.Map;

/**
 * Gửi OTP ở luồng nền: API trả lời ngay, thời gian phản hồi không cho biết email có tồn tại.
 * Không qua RabbitMQ để OTP không nằm lại trong hàng đợi lỗi.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PasswordResetMailer {

    static final String SUBJECT = "Mã OTP đặt lại mật khẩu EduZone";
    static final String TEMPLATE = "password-reset-otp";

    private final EmailService emailService;

    public void sendOtpAsync(String email, String fullName, String otp) {
        Thread.ofVirtual().name("password-reset-mail").start(() -> sendOtp(email, fullName, otp));
    }

    void sendOtp(String email, String fullName, String otp) {
        try {
            emailService.sendHtmlEmail(email, SUBJECT, TEMPLATE, Map.of(
                    "name", fullName,
                    "otp", otp,
                    "expiresInMinutes", PasswordResetStore.OTP_TTL.toMinutes()));
        } catch (EmailSendException e) {
            // Người dùng xin lại mã sau 60 giây
            log.error("Không gửi được OTP đặt lại mật khẩu", e);
        }
    }
}
