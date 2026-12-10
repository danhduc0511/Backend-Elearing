package vn.elearning.backend_elearing.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.admin.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.request.UpdateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.response.AdminCategoryResponse;
import vn.elearning.backend_elearing.admin.service.AdminCategoryService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.course.enums.CategoryType;

import java.util.List;

/**
 * Quản lý danh mục cho admin. Quyền ADMIN được chặn ở SecurityConfig (/api/v1/admin/**).
 */
@RestController
@RequestMapping("/api/v1/admin/categories")
@RequiredArgsConstructor
@Tag(name = "Admin - Categories", description = "Quản lý danh mục (chỉ ADMIN)")
public class AdminCategoryController {

    private final AdminCategoryService adminCategoryService;

    @GetMapping
    @Operation(summary = "Danh sách danh mục (lọc theo loại nếu có), kèm số khóa học và bài viết")
    public ApiResponse<List<AdminCategoryResponse>> getCategories(
            @RequestParam(value = "type", required = false) CategoryType type) {
        return ApiResponse.success("Lấy danh sách danh mục thành công", adminCategoryService.getCategories(type));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Tạo danh mục; loại mặc định COURSE, nổi bật mặc định false")
    public ApiResponse<AdminCategoryResponse> create(@Valid @RequestBody CreateCategoryRequest request) {
        return ApiResponse.<AdminCategoryResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tạo danh mục thành công")
                .data(adminCategoryService.create(request))
                .build();
    }

    @PutMapping("/{id}")
    @Operation(summary = "Sửa tên, mô tả, nổi bật của danh mục")
    public ApiResponse<AdminCategoryResponse> update(
            @PathVariable("id") @Positive Long id,
            @Valid @RequestBody UpdateCategoryRequest request) {
        return ApiResponse.success("Cập nhật danh mục thành công", adminCategoryService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa danh mục; bị chặn nếu còn khóa học hoặc bài viết")
    public ApiResponse<Void> delete(@PathVariable("id") @Positive Long id) {
        adminCategoryService.delete(id);
        return ApiResponse.success("Xóa danh mục thành công", null);
    }
}
