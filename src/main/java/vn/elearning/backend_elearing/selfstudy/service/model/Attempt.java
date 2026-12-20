package vn.elearning.backend_elearing.selfstudy.service.model;

import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.OptionalDouble;

// Một lượt nộp đã chấm
public record Attempt(Long exerciseId, Long lessonId, ExerciseType type,
                      BigDecimal score, BigDecimal maxScore, Instant submittedAt) {

    // Tỉ lệ điểm 0..1; điểm tối đa không hợp lệ thì không tính
    public OptionalDouble ratio() {
        if (score == null || maxScore == null || maxScore.signum() <= 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(Math.min(1.0, Math.max(0.0, score.doubleValue() / maxScore.doubleValue())));
    }
}
