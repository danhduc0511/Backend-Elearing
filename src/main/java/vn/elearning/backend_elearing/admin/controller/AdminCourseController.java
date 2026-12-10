package vn.elearning.backend_elearing.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.admin.dto.request.RejectCourseRequest;
import vn.elearning.backend_elearing.admin.dto.response.AdminCourseApprovalResponse;
import vn.elearning.backend_elearing.admin.service.AdminCourseReviewService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.course.dto.response.CourseReviewResponse;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.util.List;

/**
 * Duyệt khóa học cho admin. Quyền ADMIN được chặn ở SecurityConfig (/api/v1/admin/**).
 */
@RestController
@RequestMapping("/api/v1/admin/courses")
@RequiredArgsConstructor
@Tag(name = "Admin - Course approvals", description = "Duyệt khóa học (chỉ ADMIN)")
public class AdminCourseController {

    private final AdminCourseReviewService adminCourseReviewService;

    @GetMapping("/approvals")
    @Operation(summary = "Danh sách khóa theo trạng thái (mặc định PENDING), kèm lần gửi duyệt gần nhất")
    public ApiResponse<PageResponse<AdminCourseApprovalResponse>> getApprovals(
            @RequestParam(value = "status", required = false) CourseStaus status,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size
    ) {
        return ApiResponse.success("Lấy danh sách khóa học cần duyệt thành công",
                adminCourseReviewService.getApprovals(status, page, size));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Duyệt khóa đang chờ: PENDING -> PUBLISHED")
    public ApiResponse<CourseReviewResponse> approve(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id
    ) {
        return ApiResponse.success("Duyệt khóa học thành công",
                adminCourseReviewService.approve(JwtUser.userId(jwt), id));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Từ chối khóa đang chờ kèm lý do: PENDING -> DRAFT")
    public ApiResponse<CourseReviewResponse> reject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id,
            @Valid @RequestBody RejectCourseRequest request
    ) {
        return ApiResponse.success("Từ chối khóa học thành công",
                adminCourseReviewService.reject(JwtUser.userId(jwt), id, request.reason()));
    }

    @GetMapping("/{id}/reviews")
    @Operation(summary = "Lịch sử gửi/duyệt/từ chối của khóa, mới nhất trước")
    public ApiResponse<List<CourseReviewResponse>> getReviews(@PathVariable("id") @Positive Long id) {
        return ApiResponse.success("Lấy lịch sử duyệt khóa học thành công",
                adminCourseReviewService.getReviews(id));
    }
}
