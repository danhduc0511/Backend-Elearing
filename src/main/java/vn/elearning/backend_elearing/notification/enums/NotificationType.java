package vn.elearning.backend_elearing.notification.enums;

/** Loại thông báo và kênh gửi của từng loại (tài liệu mục 3.5). */
public enum NotificationType {
    COURSE_APPROVED(true, true),
    COURSE_REJECTED(true, true),
    COURSE_ENROLLED(true, true),
    NEW_STUDENT(true, false),
    COMMENT_REPLY(true, false),
    ACCOUNT_LOCKED(false, true),
    ROLE_CHANGED(true, true),
    /** Giảng viên gửi thông báo cho học viên đang học khóa. */
    COURSE_ANNOUNCEMENT(true, true),
    /** Khóa đã xuất bản có bài học mới; chỉ báo trên chuông. */
    LESSON_ADDED(true, false),
    /** Học viên vừa đánh giá khóa của giảng viên; chỉ báo trên chuông. */
    COURSE_RATED(true, false),
    /** Khóa của giảng viên có bài thảo luận mới; chỉ báo trên chuông. */
    COMMUNITY_POST(true, false),
    /** Giảng viên nhắc riêng một học viên học tiếp khóa; chỉ báo trên chuông. */
    STUDY_REMINDER(true, false);

    private final boolean inApp;
    private final boolean email;

    NotificationType(boolean inApp, boolean email) {
        this.inApp = inApp;
        this.email = email;
    }

    /** Lưu thành thông báo trong app (chuông). */
    public boolean inApp() {
        return inApp;
    }

    /** Gửi email. */
    public boolean email() {
        return email;
    }
}
