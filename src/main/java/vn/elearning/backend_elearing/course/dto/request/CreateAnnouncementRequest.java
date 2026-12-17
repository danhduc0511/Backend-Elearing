package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Thông báo giảng viên gửi cho học viên khóa học. Nội dung là văn bản thường, giữ xuống dòng. */
public record CreateAnnouncementRequest(
        @NotBlank(message = "Tiêu đề không được để trống")
        @Size(max = 200, message = "Tiêu đề tối đa 200 ký tự")
        String title,

        @NotBlank(message = "Nội dung không được để trống")
        @Size(max = 5000, message = "Nội dung tối đa 5000 ký tự")
        String content
) {
}
