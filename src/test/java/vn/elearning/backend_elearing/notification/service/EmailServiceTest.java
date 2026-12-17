package vn.elearning.backend_elearing.notification.service;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import vn.elearning.backend_elearing.notification.config.EmailTemplateConfig;
import vn.elearning.backend_elearing.notification.exception.EmailSendException;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EmailServiceTest {

    private static final String FROM = "EduZone <no-reply@eduzone.local>";

    private JavaMailSender mailSender;
    private EmailService emailService;

    @BeforeEach
    void setUp() {
        mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
        emailService = new EmailService(mailSender, new EmailTemplateConfig().emailTemplateEngine(), FROM);
    }

    @Test
    void sendHtmlEmail_rendersTemplateAndSendsUtf8Html() throws Exception {
        emailService.sendHtmlEmail("hv@example.com", "Khóa học đã được duyệt", "test-email",
                Map.of("name", "Nguyễn Văn A", "courseTitle", "Lập trình Java <cơ bản>"));

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage sent = captor.getValue();
        sent.saveChanges();

        assertThat(sent.getSubject()).isEqualTo("Khóa học đã được duyệt");
        assertThat(sent.getFrom()[0].toString()).contains("no-reply@eduzone.local");
        assertThat(sent.getAllRecipients()[0].toString()).isEqualTo("hv@example.com");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        sent.writeTo(out);
        String raw = out.toString(StandardCharsets.UTF_8);
        assertThat(raw).contains("text/html").contains("UTF-8");
        assertThat(sent.getContent()).isInstanceOf(MimeMultipart.class);

        String html = htmlOf((MimeMultipart) sent.getContent());
        assertThat(html).contains("Chào <span>Nguyễn Văn A</span>,");
        // th:text phải escape HTML trong dữ liệu
        assertThat(html).contains("Lập trình Java &lt;cơ bản&gt;");
    }

    @Test
    void sendHtmlEmail_wrapsSmtpFailure() {
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(MimeMessage.class));

        assertThatThrownBy(() -> emailService.sendHtmlEmail("hv@example.com", "S", "test-email", Map.of()))
                .isInstanceOf(EmailSendException.class)
                .hasMessageContaining("hv@example.com")
                .hasCauseInstanceOf(MailSendException.class);
    }

    @Test
    void sendHtmlEmail_missingTemplateThrows() {
        assertThatThrownBy(() -> emailService.sendHtmlEmail("hv@example.com", "S", "khong-ton-tai", Map.of()))
                .isInstanceOf(EmailSendException.class);
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void sendSimpleEmail_sendsTextMessage() {
        emailService.sendSimpleEmail("hv@example.com", "Tiêu đề", "Nội dung");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage msg = captor.getValue();
        assertThat(msg.getFrom()).isEqualTo(FROM);
        assertThat(msg.getTo()).containsExactly("hv@example.com");
        assertThat(msg.getSubject()).isEqualTo("Tiêu đề");
        assertThat(msg.getText()).isEqualTo("Nội dung");
    }

    @Test
    void sendSimpleEmail_wrapsSmtpFailure() {
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> emailService.sendSimpleEmail("hv@example.com", "S", "C"))
                .isInstanceOf(EmailSendException.class);
    }

    private static String htmlOf(MimeMultipart multipart) throws Exception {
        for (int i = 0; i < multipart.getCount(); i++) {
            Object part = multipart.getBodyPart(i).getContent();
            if (part instanceof MimeMultipart nested) {
                String found = htmlOf(nested);
                if (found != null) return found;
            } else if (multipart.getBodyPart(i).isMimeType("text/html")) {
                return (String) part;
            }
        }
        return null;
    }
}
