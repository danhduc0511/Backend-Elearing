package vn.elearning.backend_elearing.admin.dto.request;

import jakarta.validation.constraints.NotNull;

/** Ẩn (true) hoặc hiện lại (false) một đánh giá khóa học. */
public record UpdateRatingVisibilityRequest(
        @NotNull(message = "Thiếu trạng thái ẩn")
        Boolean hidden
) {
}
