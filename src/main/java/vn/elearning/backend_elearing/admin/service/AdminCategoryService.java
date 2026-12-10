package vn.elearning.backend_elearing.admin.service;

import vn.elearning.backend_elearing.admin.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.request.UpdateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.response.AdminCategoryResponse;
import vn.elearning.backend_elearing.course.enums.CategoryType;

import java.util.List;

public interface AdminCategoryService {

    // Toàn bộ danh mục (lọc theo loại nếu có), theo tên A→Z
    List<AdminCategoryResponse> getCategories(CategoryType type);

    // Tạo danh mục mới (loại mặc định COURSE, không nổi bật)
    AdminCategoryResponse create(CreateCategoryRequest request);

    // Sửa tên, mô tả, nổi bật
    AdminCategoryResponse update(Long categoryId, UpdateCategoryRequest request);

    // Xóa; chặn nếu còn khóa học hoặc bài viết, gỡ khỏi sở thích học tập của học viên
    void delete(Long categoryId);
}
