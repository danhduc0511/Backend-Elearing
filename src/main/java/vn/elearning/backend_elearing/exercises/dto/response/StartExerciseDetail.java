package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.math.BigDecimal;
import java.util.List;

// Đề khi làm bài, dựng từ snapshot của lượt làm
@Builder
public record StartExerciseDetail(
        String id,
        String title,
        String description,
        ExerciseType exerciseType,
        Difficulty difficulty,
        Integer timeLimit,
        BigDecimal maxScore,
        List<StartExerciseQuestion> questions
) {
}
