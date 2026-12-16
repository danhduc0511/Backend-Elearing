package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

// API 120: chạy lời giải mẫu của câu đang soạn với mọi test, chưa cần lưu
public record VerifyCodeRequest(
        @NotNull(message = "Câu lập trình không được để trống")
        @Valid
        CodeQuestionRequest code
) {
}
