package vn.elearning.backend_elearing.personalization.enums;

// Trạng thái một bài tập của người học trên lộ trình
public enum ExerciseState {
    // Chưa có lượt nộp
    NOT_STARTED,
    // Đã nộp, đang chờ chấm
    PENDING,
    // Đã chấm, điểm cao nhất dưới ngưỡng đạt
    ATTEMPTED,
    // Có lượt đạt ngưỡng
    PASSED
}
