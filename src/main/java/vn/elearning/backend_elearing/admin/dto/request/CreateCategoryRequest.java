package vn.elearning.backend_elearing.admin.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.course.enums.CategoryType;

// Tạo danh mục; categoryType mặc định COURSE, featured mặc định false
public record CreateCategoryRequest(
        @NotBlank(message = "Tên danh mục không được để trống")
        @Size(max = 255, message = "Tên danh mục tối đa 255 ký tự")
        String title,
        @Size(max = 255, message = "Mô tả danh mục tối đa 255 ký tự")
        String description,
        CategoryType categoryType,
        Boolean featured
) {
}
