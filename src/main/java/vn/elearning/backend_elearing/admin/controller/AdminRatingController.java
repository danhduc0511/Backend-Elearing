package vn.elearning.backend_elearing.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.elearning.backend_elearing.admin.dto.request.UpdateRatingVisibilityRequest;
import vn.elearning.backend_elearing.admin.dto.response.AdminRatingResponse;
import vn.elearning.backend_elearing.admin.service.AdminRatingService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

/**
 * Kiểm duyệt đánh giá khóa học. Quyền ADMIN được chặn ở SecurityConfig (/api/v1/admin/**).
 */
@RestController
@RequestMapping("/api/v1/admin/ratings")
@RequiredArgsConstructor
@Validated
@Tag(name = "Admin - Ratings", description = "Ẩn / hiện đánh giá khóa học (chỉ ADMIN)")
public class AdminRatingController {

    private final AdminRatingService adminRatingService;

    @GetMapping
    @Operation(summary = "Mọi đánh giá kèm tên khóa, mới nhất trước; lọc hidden, courseId")
    public ApiResponse<PageResponse<AdminRatingResponse>> getRatings(
            @RequestParam(value = "hidden", required = false) Boolean hidden,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        return ApiResponse.success("Lấy danh sách đánh giá thành công",
                adminRatingService.getRatings(hidden, courseId, page, size));
    }

    @PatchMapping("/{ratingId}/visibility")
    @Operation(summary = "Ẩn hoặc hiện lại đánh giá; đánh giá bị ẩn không tính vào điểm khóa")
    public ApiResponse<AdminRatingResponse> setVisibility(
            @PathVariable("ratingId") @Positive Long ratingId,
            @Valid @RequestBody UpdateRatingVisibilityRequest request
    ) {
        AdminRatingResponse response = adminRatingService.setHidden(ratingId, request.hidden());
        return ApiResponse.success(response.hidden() ? "Đã ẩn đánh giá" : "Đã hiện lại đánh giá", response);
    }
}
