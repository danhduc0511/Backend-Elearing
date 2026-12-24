package vn.elearning.backend_elearing.auth.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.thymeleaf.context.Context;
import vn.elearning.backend_elearing.notification.config.EmailTemplateConfig;
import vn.elearning.backend_elearing.notification.exception.EmailSendException;
import vn.elearning.backend_elearing.notification.service.EmailService;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

class PasswordResetMailerTest {

    private final EmailService emailService = mock(EmailService.class);
    private final PasswordResetMailer mailer = new PasswordResetMailer(emailService);

    @Test
    @SuppressWarnings("unchecked")
    void mailsOtpWithRenderedTemplate() {
        mailer.sendOtpAsync("a@example.com", "Nguyễn <Văn> A", "012345");

        ArgumentCaptor<Map<String, Object>> variables = ArgumentCaptor.forClass(Map.class);
        verify(emailService, timeout(2000)).sendHtmlEmail(eq("a@example.com"), eq(PasswordResetMailer.SUBJECT),
                eq(PasswordResetMailer.TEMPLATE), variables.capture());
        Context context = new Context();
        context.setVariables(variables.getValue());
        String html = new EmailTemplateConfig().emailTemplateEngine().process(PasswordResetMailer.TEMPLATE, context);

        assertThat(html).startsWith("<!DOCTYPE html>").contains("012345").contains("<span>5</span> phút")
                .contains("Nguyễn &lt;Văn&gt; A")
                .doesNotContain("[Mã OTP]").doesNotContainPattern("\\sth:\\w");
    }

    @Test
    void mailFailureIsLoggedNotThrown() {
        doThrow(new EmailSendException("SMTP lỗi", new RuntimeException()))
                .when(emailService).sendHtmlEmail(any(), any(), any(), any());

        assertThatCode(() -> mailer.sendOtp("a@example.com", "A", "012345")).doesNotThrowAnyException();
    }
}
