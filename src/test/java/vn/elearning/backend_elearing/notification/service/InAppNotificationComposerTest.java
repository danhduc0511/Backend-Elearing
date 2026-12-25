package vn.elearning.backend_elearing.notification.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.notification.dto.InAppContent;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.enums.NotificationType;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InAppNotificationComposerTest {

    private final InAppNotificationComposer composer = new InAppNotificationComposer();

    private InAppContent compose(NotificationType type, Map<String, String> params) {
        return composer.compose(new NotificationMessage(type, 7L, params, null)).orElseThrow();
    }

    @Test
    void courseApproved() {
        InAppContent c = compose(NotificationType.COURSE_APPROVED,
                Map.of("courseId", "30", "courseSlug", "lap trinh", "courseTitle", "Java"));
        assertThat(c.title()).isEqualTo("Khóa học đã được duyệt");
        assertThat(c.content()).isEqualTo("Khóa \"Java\" đã hiển thị công khai, học viên có thể đăng ký.");
        assertThat(c.link()).isEqualTo("/courses/lap%20trinh");
    }

    @Test
    void courseRejected_withAndWithoutReason() {
        InAppContent withReason = compose(NotificationType.COURSE_REJECTED,
                Map.of("courseId", "30", "courseTitle", "Java", "reason", " Thiếu mô tả "));
        assertThat(withReason.content()).isEqualTo("Khóa \"Java\" cần chỉnh sửa. Lý do: Thiếu mô tả");
        assertThat(withReason.link()).isEqualTo("/teacher/courses/30/editor");

        InAppContent noReason = compose(NotificationType.COURSE_REJECTED, Map.of("courseId", "30", "courseTitle", "Java"));
        assertThat(noReason.content()).isEqualTo("Khóa \"Java\" cần chỉnh sửa.");
    }

    @Test
    void enrolledAndNewStudent() {
        Map<String, String> p = Map.of("courseId", "3", "courseTitle", "Java", "studentName", "Hoc Vien");
        assertThat(compose(NotificationType.COURSE_ENROLLED, p).link()).isEqualTo("/learn/3");
        InAppContent teacher = compose(NotificationType.NEW_STUDENT, p);
        assertThat(teacher.content()).isEqualTo("Hoc Vien vừa đăng ký khóa \"Java\".");
        assertThat(teacher.link()).isEqualTo("/teacher/courses/3/students");
    }

    @Test
    void commentReply_postAndLessonLinks() {
        InAppContent post = compose(NotificationType.COMMENT_REPLY,
                Map.of("actorName", "An", "snippet", "Hay quá", "postId", "50", "commentId", "9"));
        assertThat(post.content()).isEqualTo("An đã trả lời: \"Hay quá\"");
        assertThat(post.link()).isEqualTo("/community?postId=50");

        InAppContent lesson = compose(NotificationType.COMMENT_REPLY,
                Map.of("actorName", "An", "snippet", "x", "lessonId", "8", "courseId", "3"));
        assertThat(lesson.link()).isEqualTo("/learn/3/8");

        assertThat(compose(NotificationType.COMMENT_REPLY, Map.of("lessonId", "8")).link()).isNull();
    }

    @Test
    void teacherLinksOpenTeacherCommunity() {
        assertThat(compose(NotificationType.COMMENT_REPLY, Map.of("postId", "50", "recipientRole", "TEACHER")).link())
                .isEqualTo("/teacher/community?postId=50");

        InAppContent post = compose(NotificationType.COMMUNITY_POST,
                Map.of("actorName", "An", "courseTitle", "Java", "snippet", "Lỗi null", "postId", "50"));
        assertThat(post.content()).isEqualTo("An đăng trong khóa \"Java\": Lỗi null");
        assertThat(post.link()).isEqualTo("/teacher/community?postId=50");
    }

    @Test
    void roleChanged() {
        InAppContent c = compose(NotificationType.ROLE_CHANGED, Map.of("oldRole", "STUDENT", "newRole", "TEACHER"));
        assertThat(c.content()).isEqualTo("Vai trò của bạn đổi từ Học viên sang Giảng viên. Đăng nhập lại để dùng quyền mới.");
        assertThat(c.link()).isEqualTo("/login");
    }

    @Test
    void missingParamsDoNotBreak() {
        assertThat(compose(NotificationType.COURSE_APPROVED, Map.of()).link()).isNull();
        assertThat(compose(NotificationType.NEW_STUDENT, Map.of()).content()).startsWith("Một học viên");
    }

    @Test
    void accountLockedHasNoInAppContent() {
        assertThat(composer.compose(new NotificationMessage(NotificationType.ACCOUNT_LOCKED, 7L, Map.of(), null))).isEmpty();
    }

    @Test
    void courseAnnouncement() {
        InAppContent c = compose(NotificationType.COURSE_ANNOUNCEMENT,
                Map.of("courseId", "30", "courseTitle", "Java", "title", "Lịch thi", "content", "Thi thứ Bảy.\nMang laptop."));
        assertThat(c.title()).isEqualTo("Java: Lịch thi");
        assertThat(c.content()).isEqualTo("Thi thứ Bảy.\nMang laptop.");
        assertThat(c.link()).isEqualTo("/learn/30");
    }

    @Test
    void studyReminder() {
        InAppContent c = compose(NotificationType.STUDY_REMINDER,
                Map.of("courseId", "13", "courseTitle", "SQL", "instructorName", "Cô Lan"));
        assertThat(c.title()).isEqualTo("Giảng viên nhắc bạn học tiếp");
        assertThat(c.content()).isEqualTo("Cô Lan nhắc bạn học tiếp khóa \"SQL\".");
        assertThat(c.link()).isEqualTo("/learn/13");
        assertThat(NotificationType.STUDY_REMINDER.inApp()).isTrue();
        assertThat(NotificationType.STUDY_REMINDER.email()).isFalse();
    }

    @Test
    void lessonAdded() {
        InAppContent c = compose(NotificationType.LESSON_ADDED,
                Map.of("courseId", "13", "courseTitle", "SQL", "lessonId", "77", "lessonName", "Chỉ mục & tối ưu"));
        assertThat(c.title()).isEqualTo("Bài học mới");
        assertThat(c.content()).isEqualTo("Khóa \"SQL\" vừa có bài \"Chỉ mục & tối ưu\".");
        assertThat(c.link()).isEqualTo("/learn/13/77");
    }
}
