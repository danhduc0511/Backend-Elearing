package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

// Câu trắc nghiệm gửi selectedOptionIds, câu tự luận gửi answerText
// Id dạng chuỗi số, khớp với id String trả về từ API start
public record UserAnswer(
        @NotBlank(message = "Mã câu hỏi không được để trống")
        @Pattern(regexp = "[0-9]{1,18}", message = "Mã câu hỏi không hợp lệ")
        String questionId,

        List<@NotNull(message = "Mã lựa chọn không được để trống")
        @Pattern(regexp = "[0-9]{1,18}", message = "Mã lựa chọn không hợp lệ") String> selectedOptionIds,

        @Size(max = 5000, message = "Câu trả lời tối đa 5000 ký tự")
        String answerText
) {
}
