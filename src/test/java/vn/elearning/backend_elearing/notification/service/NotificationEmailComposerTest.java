package vn.elearning.backend_elearing.notification.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.notification.config.NotificationProperties;
import vn.elearning.backend_elearing.notification.dto.EmailContent;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.user.entity.User;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.elearning.backend_elearing.notification.dto.NotificationParams.*;

class NotificationEmailComposerTest {

    // 07:30 UTC = 14:30 giờ Việt Nam
    static final Instant AT = Instant.parse("2026-12-17T07:30:00Z");

    final NotificationEmailComposer composer = new NotificationEmailComposer(
            new NotificationProperties("EduZone <no-reply@eduzone.local>", "http://fe.test/", "help@eduzone.test"));
    final User user = User.builder().id(7L).fullName("Nguyễn Văn A").email("a@example.com").build();

    EmailContent compose(NotificationType type, Map<String, String> params) {
        return composer.compose(new NotificationMessage(type, 7L, params, AT), user).orElseThrow();
    }

    @Test
    void courseApproved() {
        EmailContent c = compose(NotificationType.COURSE_APPROVED,
                Map.of(COURSE_ID, "12", COURSE_SLUG, "lap-trinh-java", COURSE_TITLE, "Lập trình Java"));

        assertThat(c.subject()).isEqualTo("Khóa học \"Lập trình Java\" đã được duyệt");
        assertThat(c.templateName()).isEqualTo("course-approved");
        assertThat(c.variables())
                .containsEntry("name", "Nguyễn Văn A")
                .containsEntry("courseTitle", "Lập trình Java")
                .containsEntry("occurredAt", "14:30 · 17/12/2026")
                .containsEntry("actionUrl", "http://fe.test/courses/lap-trinh-java");
    }

    @Test
    void courseRejected_hasReasonAndEditorLink() {
        EmailContent c = compose(NotificationType.COURSE_REJECTED,
                Map.of(COURSE_ID, "12", COURSE_TITLE, "Java", REASON, "Thiếu video bài 2"));

        assertThat(c.templateName()).isEqualTo("course-rejected");
        assertThat(c.subject()).contains("chưa được duyệt");
        assertThat(c.variables())
                .containsEntry("reason", "Thiếu video bài 2")
                .containsEntry("actionUrl", "http://fe.test/teacher/courses/12/editor");
    }

    @Test
    void courseEnrolled_formatsPriceAndLearnLink() {
        EmailContent c = compose(NotificationType.COURSE_ENROLLED,
                Map.of(COURSE_ID, "12", COURSE_TITLE, "Java", INSTRUCTOR_NAME, "Trần B", PRICE, "499000.00"));

        assertThat(c.templateName()).isEqualTo("course-enrolled");
        assertThat(c.variables())
                .containsEntry("instructorName", "Trần B")
                .containsEntry("price", "499.000 ₫")
                .containsEntry("actionUrl", "http://fe.test/learn/12");
    }

    @Test
    void roleChanged_usesVietnameseLabels() {
        EmailContent c = compose(NotificationType.ROLE_CHANGED, Map.of(OLD_ROLE, "STUDENT", NEW_ROLE, "TEACHER"));

        assertThat(c.templateName()).isEqualTo("role-changed");
        assertThat(c.variables())
                .containsEntry("oldRole", "Học viên")
                .containsEntry("newRole", "Giảng viên")
                .containsEntry("actionUrl", "http://fe.test/login")
                .containsEntry("supportEmail", "help@eduzone.test");
    }

    @Test
    void accountLocked_hasNoButton() {
        EmailContent c = compose(NotificationType.ACCOUNT_LOCKED, Map.of());

        assertThat(c.templateName()).isEqualTo("account-locked");
        assertThat(c.variables()).containsEntry("email", "a@example.com").doesNotContainKey("actionUrl");
    }

    @Test
    void inAppOnlyTypes_haveNoEmail() {
        assertThat(composer.compose(new NotificationMessage(NotificationType.NEW_STUDENT, 7L, Map.of(), AT), user)).isEmpty();
        assertThat(composer.compose(new NotificationMessage(NotificationType.COMMENT_REPLY, 7L, Map.of(), AT), user)).isEmpty();
    }

    @Test
    void slugIsEncodedInLink() {
        EmailContent c = compose(NotificationType.COURSE_APPROVED, Map.of(COURSE_SLUG, "a b/c", COURSE_TITLE, "X"));
        assertThat(c.variables()).containsEntry("actionUrl", "http://fe.test/courses/a%20b%2Fc");
    }

    @Test
    void formatPrice() {
        assertThat(NotificationEmailComposer.formatPrice(null)).isEqualTo("Miễn phí");
        assertThat(NotificationEmailComposer.formatPrice("0")).isEqualTo("Miễn phí");
        assertThat(NotificationEmailComposer.formatPrice("1250000")).isEqualTo("1.250.000 ₫");
        assertThat(NotificationEmailComposer.formatPrice("abc")).isEqualTo("abc");
    }

    @Test
    void roleLabel_unknownKeepsRaw() {
        assertThat(NotificationEmailComposer.roleLabel("ADMIN")).isEqualTo("Quản trị viên");
        assertThat(NotificationEmailComposer.roleLabel("OTHER")).isEqualTo("OTHER");
    }
}
