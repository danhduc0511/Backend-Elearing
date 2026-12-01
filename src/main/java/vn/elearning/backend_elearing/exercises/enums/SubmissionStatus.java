package vn.elearning.backend_elearing.exercises.enums;

// Trạng thái của một lượt làm bài
public enum SubmissionStatus {
    IN_PROGRESS, // Đã bắt đầu, chưa nộp
    COMPLETED,   // Đã nộp đúng hạn
    TIMEOUT,     // Hết giờ mà chưa nộp
    ABANDONED    // Dự phòng, V1 chưa dùng
}
