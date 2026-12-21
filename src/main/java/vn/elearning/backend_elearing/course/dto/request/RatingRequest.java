package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Viết hoặc sửa đánh giá: số sao bắt buộc, nhận xét tùy chọn. */
public record RatingRequest(
        @NotNull(message = "Vui lòng chọn số sao")
        @Min(value = 1, message = "Số sao từ 1 đến 5")
        @Max(value = 5, message = "Số sao từ 1 đến 5")
        Integer stars,

        @Size(max = 1000, message = "Nhận xét tối đa 1000 ký tự")
        String comment
) {
}
