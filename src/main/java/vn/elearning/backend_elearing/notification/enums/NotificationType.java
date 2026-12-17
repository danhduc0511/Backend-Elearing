package vn.elearning.backend_elearing.notification.enums;

/** Loại thông báo và kênh gửi của từng loại (tài liệu mục 3.5). */
public enum NotificationType {
    COURSE_APPROVED(true, true),
    COURSE_REJECTED(true, true),
    COURSE_ENROLLED(true, true),
    NEW_STUDENT(true, false),
    COMMENT_REPLY(true, false),
    ACCOUNT_LOCKED(false, true),
    ROLE_CHANGED(true, true);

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
