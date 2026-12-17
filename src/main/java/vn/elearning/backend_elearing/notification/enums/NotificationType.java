package vn.elearning.backend_elearing.notification.enums;

/** Loại thông báo. Kênh gửi (trong app / email) của từng loại: xem tài liệu mục 3.5. */
public enum NotificationType {
    COURSE_APPROVED,
    COURSE_REJECTED,
    COURSE_ENROLLED,
    NEW_STUDENT,
    COMMENT_REPLY,
    ACCOUNT_LOCKED,
    ROLE_CHANGED
}
