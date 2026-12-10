package vn.elearning.backend_elearing.admin.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Ghi đè toàn bộ: tên, mô tả (null = xóa mô tả), nổi bật
public record UpdateCategoryRequest(
        @NotBlank(message = "Tên danh mục không được để trống")
        @Size(max = 255, message = "Tên danh mục tối đa 255 ký tự")
        String title,
        @Size(max = 255, message = "Mô tả danh mục tối đa 255 ký tự")
        String description,
        @NotNull(message = "Trạng thái nổi bật không được để trống")
        Boolean featured
) {
}
