package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

// Giảng viên làm thử đề; câu bỏ trống thì không gửi, được tính 0 điểm
public record PreviewExerciseRequest(
        @NotNull(message = "Thiếu danh sách câu trả lời")
        @Valid
        List<UserAnswer> answers
) {
}
