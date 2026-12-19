package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.Map;

// Tổng quan câu hỏi, đề và kết quả làm bài của một khóa (giảng viên)
@Builder
public record CourseExerciseStatsResponse(
        String courseId,
        String courseTitle,
        QuestionStats questions,
        ExerciseStats exercises,
        SubmissionStats submissions
) {

    // Map luôn đủ mọi giá trị enum, giá trị không có câu là 0
    public record QuestionStats(long total, Map<QuestionType, Long> byType, Map<Difficulty, Long> byDifficulty) {
    }

    public record ExerciseStats(long total, Map<ExerciseStatus, Long> byStatus) {
    }

    // avgScore, passRate null khi chưa có lượt nào
    @Builder
    public record SubmissionStats(long attempts, long students, BigDecimal avgScore, BigDecimal passRate,
                                  long pendingGrading) {
    }
}
