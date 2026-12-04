package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// Nối thêm câu ngân hàng vào cuối đề bản nháp
public record AddExerciseQuestionsRequest(
        @NotEmpty(message = "Phải chọn ít nhất một câu hỏi")
        @Size(max = 100, message = "Đề tối đa 100 câu hỏi")
        List<@NotNull(message = "Câu hỏi không được để trống") @Valid ExerciseBankQuestionRequest> bankQuestions
) {
}
