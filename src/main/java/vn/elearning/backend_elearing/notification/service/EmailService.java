package vn.elearning.backend_elearing.notification.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import vn.elearning.backend_elearing.notification.exception.EmailSendException;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Gửi email chữ thường và email HTML dựng từ template Thymeleaf (templates/email/*.html).
 * <p>
 * Không dùng {@code @Async}: được gọi từ consumer RabbitMQ vốn đã chạy nền.
 * Lỗi thì ném {@link EmailSendException} để RabbitMQ thử lại rồi đưa vào DLQ, không nuốt lỗi.
 */
@Service
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine emailTemplateEngine;
    private final String fromEmail;

    public EmailService(JavaMailSender mailSender,
                        @Qualifier("emailTemplateEngine") TemplateEngine emailTemplateEngine,
                        @Value("${notification.mail-from}") String fromEmail) {
        this.mailSender = mailSender;
        this.emailTemplateEngine = emailTemplateEngine;
        this.fromEmail = fromEmail;
    }

    public void sendSimpleEmail(String to, String subject, String content) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(content);

            mailSender.send(message);
            log.info("Gửi email text thành công tới {}", to);
        } catch (Exception e) {
            log.error("Lỗi gửi email text tới {}: {}", to, e.getMessage());
            throw new EmailSendException("Gửi email text thất bại tới " + to, e);
        }
    }

    public void sendHtmlEmail(String to, String subject, String templateName, Map<String, Object> variables) {
        log.info("Bắt đầu gửi email HTML template {} tới {}", templateName, to);
        try {
            // 1. Ngữ cảnh dữ liệu cho template
            Context context = new Context();
            context.setVariables(variables);

            // 2. Dựng template thành HTML đã điền dữ liệu
            String htmlContent = emailTemplateEngine.process(templateName, context);

            // 3. Đóng gói MimeMessage UTF-8, nội dung HTML
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);

            // 4. Gửi qua SMTP
            mailSender.send(mimeMessage);
            log.info("Gửi email HTML thành công tới {}", to);
        } catch (Exception e) {
            log.error("Lỗi gửi email HTML template {} tới {}: {}", templateName, to, e.getMessage());
            throw new EmailSendException("Gửi email HTML thất bại tới " + to, e);
        }
    }
}
