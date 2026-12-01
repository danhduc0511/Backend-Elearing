package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.math.BigDecimal;
import java.time.Instant;

// Một dòng trong danh sách đề của giảng viên
@Builder
public record ExerciseSummaryResponse(
        String id,
        String title,
        String lessonId,
        String lessonName,
        String courseId,
        String courseTitle,
        ExerciseType exerciseType,
        Difficulty difficulty,
        Integer timeLimit,
        ExerciseStatus status,
        int questionCount,
        BigDecimal maxScore,
        Instant updatedAt
) {
}
