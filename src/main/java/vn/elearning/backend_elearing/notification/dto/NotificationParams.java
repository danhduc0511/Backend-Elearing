package vn.elearning.backend_elearing.notification.dto;

/** Khóa trong {@link NotificationMessage#params()}. */
public final class NotificationParams {
    public static final String COURSE_ID = "courseId";
    public static final String COURSE_SLUG = "courseSlug";
    public static final String COURSE_TITLE = "courseTitle";
    public static final String REASON = "reason";
    public static final String INSTRUCTOR_NAME = "instructorName";
    /** Học phí, số dạng chuỗi (BigDecimal.toPlainString), đơn vị đồng. */
    public static final String PRICE = "price";
    /** Tên enum UserRole. */
    public static final String OLD_ROLE = "oldRole";
    public static final String NEW_ROLE = "newRole";
    /** Tên học viên vừa đăng ký (NEW_STUDENT). */
    public static final String STUDENT_NAME = "studentName";
    /** Tên người vừa bình luận (COMMENT_REPLY). */
    public static final String ACTOR_NAME = "actorName";
    public static final String POST_ID = "postId";
    public static final String LESSON_ID = "lessonId";
    public static final String COMMENT_ID = "commentId";
    /** Đoạn đầu nội dung bình luận hoặc tiêu đề bài viết, tối đa 100 ký tự. */
    public static final String SNIPPET = "snippet";
    /** Tiêu đề, nội dung thông báo giảng viên gửi (COURSE_ANNOUNCEMENT). */
    public static final String TITLE = "title";
    public static final String CONTENT = "content";
    /** Tên bài học vừa thêm (LESSON_ADDED). */
    public static final String LESSON_NAME = "lessonName";
    /** Số sao học viên vừa đánh giá, 1–5 (COURSE_RATED). */
    public static final String STARS = "stars";

    /** Tên enum UserRole của người nhận, để chọn đường dẫn FE đúng khu vực (COMMENT_REPLY). */
    public static final String RECIPIENT_ROLE = "recipientRole";

    private NotificationParams() {
    }

    /** Rút gọn nội dung về một dòng, tối đa 100 ký tự. */
    public static String snippet(String content) {
        if (content == null) return null;
        String s = content.strip().replaceAll("\\s+", " ");
        return s.length() <= 100 ? s : s.substring(0, 99) + "…";
    }
}
