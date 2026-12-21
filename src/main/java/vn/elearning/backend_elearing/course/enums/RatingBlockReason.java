package vn.elearning.backend_elearing.course.enums;

// Lý do người dùng chưa được viết đánh giá cho khóa
public enum RatingBlockReason {
    NOT_ENROLLED, // Chưa mua khóa hoặc ghi danh đã hủy
    OWN_COURSE    // Là giảng viên của khóa
}
