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

    private NotificationParams() {
    }
}
