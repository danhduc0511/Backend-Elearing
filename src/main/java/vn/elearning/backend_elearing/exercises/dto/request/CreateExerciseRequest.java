package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.util.List;

// maxScore và orderIndex do backend tính. Cần tổng 1–100 câu: soạn tay (questions) xếp trước, câu ngân hàng (bankQuestions) xếp sau
public record CreateExerciseRequest(
        @NotNull(message = "Bài học không được để trống")
        Long lessonId,

        @NotBlank(message = "Tên bài tập không được để trống")
        @Size(max = 255, message = "Tên bài tập tối đa 255 ký tự")
        String title,

        @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự")
        String description,

        @NotNull(message = "Hình thức bài tập không được để trống")
        ExerciseType exerciseType,

        @NotNull(message = "Độ khó không được để trống")
        Difficulty difficulty,

        @NotNull(message = "Thời gian làm bài không được để trống")
        @Min(value = 1, message = "Thời gian làm bài phải lớn hơn 0")
        @Max(value = 600, message = "Thời gian làm bài tối đa 600 phút")
        Integer timeLimit,

        // Câu soạn tay: tự lưu vào ngân hàng của khóa rồi nối vào đề
        @Size(max = 100, message = "Bài tập tối đa 100 câu hỏi")
        List<@NotNull(message = "Câu hỏi không được để trống") @Valid QuestionRequest> questions,

        // Câu chọn từ ngân hàng của khóa, có thể đặt điểm riêng cho đề này
        @Size(max = 100, message = "Bài tập tối đa 100 câu hỏi")
        List<@NotNull(message = "Câu hỏi không được để trống") @Valid ExerciseBankQuestionRequest> bankQuestions
) {
}
