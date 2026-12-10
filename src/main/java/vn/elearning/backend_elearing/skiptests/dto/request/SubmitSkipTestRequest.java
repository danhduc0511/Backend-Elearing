package vn.elearning.backend_elearing.skiptests.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;

import java.util.List;

// Nộp lượt kiểm tra vượt; câu bỏ trống tính sai
public record SubmitSkipTestRequest(
        @NotNull(message = "Thiếu danh sách câu trả lời")
        @Valid
        List<UserAnswer> answers
) {
}
