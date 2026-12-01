package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.math.BigDecimal;

// Một đề trong danh sách đề của bài học, phía học viên
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LearnerExerciseItemResponse(
        String id,
        String title,
        String description,
        ExerciseType exerciseType,
        Difficulty difficulty,
        Integer timeLimit,
        int questionCount,
        BigDecimal maxScore,
        boolean attempted,              // đã có ít nhất một lượt COMPLETED
        String inProgressSubmissionId   // còn lượt đang làm thì FE hiện "Làm tiếp"
) {
}
