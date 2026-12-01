package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;

// Nộp bài cho một lượt đã bắt đầu; câu bỏ trống được tính 0 điểm
// Id dạng chuỗi số, khớp với id String trả về từ API start
public record ExerciseSubmissionRequest(
        @NotBlank(message = "Mã lượt làm bài không được để trống")
        @Pattern(regexp = "[0-9]{1,18}", message = "Mã lượt làm bài không hợp lệ")
        String submissionId,

        @NotNull(message = "Thiếu danh sách câu trả lời")
        @Valid
        List<UserAnswer> answers
) {
}
