package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Câu trả lời của giảng viên cho một đánh giá. */
public record RatingReplyRequest(
        @NotBlank(message = "Nội dung trả lời không được để trống")
        @Size(max = 1000, message = "Nội dung trả lời tối đa 1000 ký tự")
        String content
) {
}
