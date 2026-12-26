package vn.elearning.backend_elearing.audit.enums;

// Các thao tác được ghi nhật ký; tên lưu thẳng vào cột action
public enum AuditAction {
    // Tài khoản
    REGISTER,
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    LOGOUT,
    PASSWORD_CHANGED,
    // Quản trị tài khoản
    USER_LOCKED,
    USER_UNLOCKED,
    USER_ROLE_CHANGED,
    USER_DELETED,
    // Duyệt khóa học
    COURSE_APPROVED,
    COURSE_REJECTED,
    // Danh mục
    CATEGORY_CREATED,
    CATEGORY_UPDATED,
    CATEGORY_DELETED,
    // Nội dung
    ARTICLE_DELETED_BY_ADMIN,
    POST_DELETED_BY_TEACHER,
    COMMENT_DELETED_BY_TEACHER,
    // Không còn được ghi, giữ để đọc nhật ký cũ
    POST_DELETED_BY_ADMIN,
    COMMENT_DELETED_BY_ADMIN,
    // Đánh giá khóa học
    RATING_HIDDEN,
    RATING_SHOWN
}
