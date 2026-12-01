package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

// Thống kê các lượt đã nộp và đã chấm của chính học viên
@Builder
public record ExerciseSubmissionStatisticsResponse(
        long totalSubmissions,
        long totalQuestions,   // tổng câu trắc nghiệm đã làm
        long totalCorrect,
        long totalWrong,
        BigDecimal avgScore,   // trung bình score/maxScore quy về thang 10
        BigDecimal accuracy,   // totalCorrect / totalQuestions × 100
        long perfectScores     // số lượt đạt điểm tối đa
) {
}
