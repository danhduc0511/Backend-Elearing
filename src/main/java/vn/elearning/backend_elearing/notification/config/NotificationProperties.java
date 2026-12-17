package vn.elearning.backend_elearing.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình notification.* trong application.yaml.
 *
 * @param mailFrom     địa chỉ gửi email
 * @param frontendUrl  gốc URL FE, dùng dựng link trong email
 * @param supportEmail email hỗ trợ ghi trong email
 */
@ConfigurationProperties(prefix = "notification")
public record NotificationProperties(String mailFrom, String frontendUrl, String supportEmail) {

    public NotificationProperties {
        if (frontendUrl == null || frontendUrl.isBlank()) frontendUrl = "http://localhost:5173";
        frontendUrl = frontendUrl.replaceAll("/+$", "");
        if (supportEmail == null || supportEmail.isBlank()) supportEmail = "support@eduzone.local";
    }
}
