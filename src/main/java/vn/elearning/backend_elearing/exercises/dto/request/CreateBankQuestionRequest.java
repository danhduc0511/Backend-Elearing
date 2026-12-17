package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;

// Thêm một câu vào ngân hàng của khóa; nội dung câu dùng chung QuestionRequest với tạo đề
public record CreateBankQuestionRequest(
        @NotNull(message = "Khóa học không được để trống")
        Long courseId,

        // Bài học trong khóa, null là chưa gắn bài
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
