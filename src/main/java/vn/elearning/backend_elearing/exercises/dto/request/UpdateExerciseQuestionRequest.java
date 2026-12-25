package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

// Một câu soạn trong đề khi sửa: có id là câu đang nằm trong đề, không có id là câu mới
public record UpdateExerciseQuestionRequest(
        Long id,

        @NotNull(message = "Câu hỏi không được để trống")
        @Valid
        QuestionRequest question
) {
}
