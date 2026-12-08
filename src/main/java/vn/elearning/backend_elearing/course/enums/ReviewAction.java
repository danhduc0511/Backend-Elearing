package vn.elearning.backend_elearing.course.enums;

/**
 * Hành động trong lịch sử duyệt khóa học (bảng course_reviews).
 */
public enum ReviewAction {
    /** Giảng viên gửi khóa học để duyệt */
    SUBMIT,
    /** Admin duyệt, khóa học được xuất bản */
    APPROVE,
    /** Admin từ chối, bắt buộc có lý do */
    REJECT
}
