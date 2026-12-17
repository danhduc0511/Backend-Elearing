package vn.elearning.backend_elearing.notification.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import vn.elearning.backend_elearing.notification.config.EmailTemplateConfig;
import vn.elearning.backend_elearing.notification.config.NotificationProperties;
import vn.elearning.backend_elearing.notification.dto.EmailContent;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.user.entity.User;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.elearning.backend_elearing.notification.dto.NotificationParams.*;

/**
 * Dựng thật 5 template email bằng Thymeleaf. Bản HTML ghi ra target/email-preview/ để mở xem bằng trình duyệt.
 */
class EmailTemplatesTest {

    final TemplateEngine engine = new EmailTemplateConfig().emailTemplateEngine();
    final NotificationEmailComposer composer = new NotificationEmailComposer(
            new NotificationProperties("x", "http://localhost:5173", "support@eduzone.local"));
    final User user = User.builder().id(7L).fullName("Nguyễn <Văn> A").email("a@example.com").build();
    final Map<String, String> params = Map.of(
            COURSE_ID, "12", COURSE_SLUG, "lap-trinh-java-co-ban", COURSE_TITLE, "Lập trình Java cơ bản",
            INSTRUCTOR_NAME, "Trần Thị B", PRICE, "499000", OLD_ROLE, "STUDENT", NEW_ROLE, "TEACHER",
            REASON, "Video bài 2 bị lỗi âm thanh.\nThiếu mô tả cho chương 3.",
            TITLE, "Lịch thi cuối khóa", CONTENT, "Thi vào thứ Bảy.\nMang <laptop> & sạc.");

    @ParameterizedTest
    @EnumSource(value = NotificationType.class, names = {"COURSE_APPROVED", "COURSE_REJECTED", "COURSE_ENROLLED", "ROLE_CHANGED", "ACCOUNT_LOCKED", "COURSE_ANNOUNCEMENT"})
    void rendersWithoutLeftoverPlaceholders(NotificationType type) throws Exception {
        EmailContent c = composer.compose(new NotificationMessage(type, 7L, params, null), user).orElseThrow();
        Context ctx = new Context();
        ctx.setVariables(c.variables());

        String html = engine.process(c.templateName(), ctx);

        Path out = Path.of("target", "email-preview", c.templateName() + ".html");
        Files.createDirectories(out.getParent());
        Files.writeString(out, html, StandardCharsets.UTF_8);

        assertThat(html).startsWith("<!DOCTYPE html>").contains("EduZone").contains("<h1");
        // Tên người nhận được escape, không chèn được HTML
        assertThat(html).contains("Nguyễn &lt;Văn&gt; A").doesNotContain("Nguyễn <Văn> A");
        // Không còn thuộc tính Thymeleaf hay chữ mẫu trong ngoặc vuông
        assertThat(html).doesNotContainPattern("\\sth:\\w").doesNotContain("[Tên").doesNotContain("[Lý do]").doesNotContain("[email hỗ trợ]");
        assertThat(html).doesNotContain("Nhãn").doesNotContain("Giá trị").doesNotContain(">Nút<");
        if (c.variables().containsKey("actionUrl")) {
            assertThat(html).contains("href=\"" + c.variables().get("actionUrl") + "\"");
        } else {
            assertThat(html).doesNotContain("Nếu nút bấm trên không hoạt động");
        }
        if (type != NotificationType.ROLE_CHANGED && type != NotificationType.ACCOUNT_LOCKED) {
            assertThat(html).contains("Lập trình Java cơ bản");
        }
        if (type == NotificationType.COURSE_ANNOUNCEMENT) {
            // Nội dung giảng viên nhập được escape, giữ xuống dòng bằng pre-line
            assertThat(c.subject()).isEqualTo("[Lập trình Java cơ bản] Lịch thi cuối khóa");
            assertThat(html).contains("Lịch thi cuối khóa").contains("Trần Thị B")
                    .contains("Mang &lt;laptop&gt; &amp; sạc.").doesNotContain("<laptop>")
                    .contains("white-space:pre-line");
        }
    }
}
