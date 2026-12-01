package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// Chi tiết đề cho giảng viên
@Builder
public record ExerciseDetailResponse(
        String id,
        String lessonId,
        String title,
        String description,
        ExerciseType exerciseType,
        Difficulty difficulty,
        Integer timeLimit,
        BigDecimal maxScore,
        ExerciseStatus status,
        Instant createdAt,
        Instant updatedAt,
        List<QuestionDetail> questions
) {
}
