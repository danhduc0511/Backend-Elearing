package vn.elearning.backend_elearing.exercises.enums;

// Trạng thái chấm điểm của một lượt đã nộp
public enum GradingStatus {
    PENDING, // Đang chờ AI chấm tự luận
    GRADED,  // Đã có điểm
    FAILED   // AI chấm lỗi, cho phép chấm lại
}
