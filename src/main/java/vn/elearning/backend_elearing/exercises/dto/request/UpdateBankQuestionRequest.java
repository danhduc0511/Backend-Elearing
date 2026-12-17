package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;

// Sửa toàn bộ câu ngân hàng; không đổi được khóa học, đổi được bài trong khóa
public record UpdateBankQuestionRequest(
        // Bài học trong khóa của câu, null là bỏ gắn bài
        Long lessonId,

        @NotNull(message = "Độ khó không được để trống")
        Difficulty difficulty,

        @Size(max = 100, message = "Chủ đề tối đa 100 ký tự")
        String tag,

        @NotNull(message = "Câu hỏi không được để trống")
        @Valid
        QuestionRequest question
) {
}
