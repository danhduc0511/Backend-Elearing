package vn.elearning.backend_elearing.notification.service;

import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;
import vn.elearning.backend_elearing.notification.dto.InAppContent;
import vn.elearning.backend_elearing.notification.dto.NotificationMessage;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Dựng tiêu đề, nội dung, đường dẫn FE cho thông báo trong app.
 * Loại không có kênh trong app (ACCOUNT_LOCKED) trả về rỗng.
 */
@Component
public class InAppNotificationComposer {

    public Optional<InAppContent> compose(NotificationMessage m) {
        String course = quoted(m.param(NotificationParams.COURSE_TITLE));
        String courseId = m.param(NotificationParams.COURSE_ID);
        return switch (m.type()) {
            case COURSE_APPROVED -> of("Khóa học đã được duyệt",
                    "Khóa " + course + " đã hiển thị công khai, học viên có thể đăng ký.",
                    path("/courses/", m.param(NotificationParams.COURSE_SLUG)));
            case COURSE_REJECTED -> {
                String reason = m.param(NotificationParams.REASON);
                yield of("Khóa học chưa được duyệt",
                        "Khóa " + course + " cần chỉnh sửa." + (isBlank(reason) ? "" : " Lý do: " + reason.strip()),
                        courseId == null ? null : path("/teacher/courses/", courseId) + "/editor");
            }
            case COURSE_ENROLLED -> of("Đăng ký khóa học thành công",
                    "Bạn đã đăng ký khóa " + course + ". Bắt đầu học ngay.",
                    path("/learn/", courseId));
            case NEW_STUDENT -> of("Có học viên mới",
                    orDefault(m.param(NotificationParams.STUDENT_NAME), "Một học viên") + " vừa đăng ký khóa " + course + ".",
                    courseId == null ? null : path("/teacher/courses/", courseId) + "/students");
            case COMMENT_REPLY -> of("Có phản hồi mới",
                    orDefault(m.param(NotificationParams.ACTOR_NAME), "Ai đó") + " đã trả lời: \""
                            + orDefault(m.param(NotificationParams.SNIPPET), "") + "\"",
                    commentLink(m));
            case ROLE_CHANGED -> of("Vai trò tài khoản đã thay đổi",
                    "Vai trò của bạn đổi từ " + NotificationEmailComposer.roleLabel(m.param(NotificationParams.OLD_ROLE))
                            + " sang " + NotificationEmailComposer.roleLabel(m.param(NotificationParams.NEW_ROLE))
                            + ". Đăng nhập lại để dùng quyền mới.",
                    "/login");
            case COURSE_ANNOUNCEMENT -> of(orDefault(m.param(NotificationParams.COURSE_TITLE), "Khóa học")
                            + ": " + orDefault(m.param(NotificationParams.TITLE), "Thông báo mới"),
                    orDefault(m.param(NotificationParams.CONTENT), ""),
                    path("/learn/", courseId));
            case LESSON_ADDED -> of("Bài học mới",
                    "Khóa " + course + " vừa có bài " + quoted(m.param(NotificationParams.LESSON_NAME)) + ".",
                    lessonLink(m));
            case COURSE_RATED -> of("Đánh giá mới",
                    orDefault(m.param(NotificationParams.STUDENT_NAME), "Một học viên") + " đánh giá "
                            + orDefault(m.param(NotificationParams.STARS), "") + " sao khóa " + course + ".",
                    courseId == null ? null : path("/teacher/courses/", courseId) + "/reviews");
            case COMMUNITY_POST -> of("Bài thảo luận mới",
                    orDefault(m.param(NotificationParams.ACTOR_NAME), "Một học viên") + " đăng trong khóa " + course
                            + ": " + orDefault(m.param(NotificationParams.SNIPPET), ""),
                    postLink(m.param(NotificationParams.POST_ID), true));
            case STUDY_REMINDER -> of("Giảng viên nhắc bạn học tiếp",
                    orDefault(m.param(NotificationParams.INSTRUCTOR_NAME), "Giảng viên") + " nhắc bạn học tiếp khóa "
                            + course + ".",
                    path("/learn/", courseId));
            case ACCOUNT_LOCKED -> Optional.empty();
        };
    }

    // Bài viết cộng đồng mở dạng modal nên dùng query; bình luận bài học mở trang học
    private static String commentLink(NotificationMessage m) {
        String postId = m.param(NotificationParams.POST_ID);
        if (postId != null) {
            return postLink(postId, "TEACHER".equals(m.param(NotificationParams.RECIPIENT_ROLE)));
        }
        String lessonId = m.param(NotificationParams.LESSON_ID);
        String courseId = m.param(NotificationParams.COURSE_ID);
        if (lessonId != null && courseId != null) {
            return "/learn/" + encode(courseId) + "/" + encode(lessonId);
        }
        return null;
    }

    // Giảng viên mở trang Cộng đồng trong khu Giảng viên
    private static String postLink(String postId, boolean teacher) {
        return postId == null ? null : (teacher ? "/teacher" : "") + "/community?postId=" + encode(postId);
    }

    // Thiếu lessonId thì mở trang học của khóa
    private static String lessonLink(NotificationMessage m) {
        String lessonId = m.param(NotificationParams.LESSON_ID);
        String courseId = m.param(NotificationParams.COURSE_ID);
        if (lessonId != null && courseId != null) {
            return "/learn/" + encode(courseId) + "/" + encode(lessonId);
        }
        return path("/learn/", courseId);
    }

    private static Optional<InAppContent> of(String title, String content, String link) {
        return Optional.of(new InAppContent(title, content, link));
    }

    private static String path(String prefix, String segment) {
        return segment == null ? null : prefix + encode(segment);
    }

    private static String encode(String segment) {
        return UriUtils.encodePathSegment(segment, StandardCharsets.UTF_8);
    }

    private static String quoted(String title) {
        return "\"" + orDefault(title, "") + "\"";
    }

    private static String orDefault(String value, String fallback) {
        return isBlank(value) ? fallback : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
