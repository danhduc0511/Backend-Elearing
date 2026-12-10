package vn.elearning.backend_elearing.mistakes.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;

import java.util.List;

// Nộp lượt ôn tập; câu bỏ trống tính sai
public record SubmitPracticeRequest(
        @NotNull(message = "Thiếu danh sách câu trả lời")
        @Valid
        List<UserAnswer> answers
) {
}
