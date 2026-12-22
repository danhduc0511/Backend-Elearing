package vn.elearning.backend_elearing.analytics.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.analytics.dto.response.CourseRevenueResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PaidOrderResponse;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueTrendResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeacherRevenueResponse;
import vn.elearning.backend_elearing.analytics.service.RevenueStatisticsService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;

/**
 * Doanh thu toàn hệ thống. Quyền ADMIN được chặn ở SecurityConfig (/api/v1/admin/**).
 */
@RestController
@RequestMapping("/api/v1/admin/statistics/revenue")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin - Revenue", description = "Doanh thu từ đơn đã thanh toán (chỉ ADMIN)")
public class AdminRevenueController {

    private final RevenueStatisticsService revenueService;

    @GetMapping("/overview")
    @Operation(summary = "Doanh thu, số đơn của kỳ so với kỳ trước và tổng từ trước đến nay")
    public ApiResponse<RevenueOverviewResponse> getOverview(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.success("Lấy tổng quan doanh thu thành công", revenueService.getOverview(days));
    }

    @GetMapping("/trend")
    @Operation(summary = "Doanh thu, số đơn theo từng ngày của kỳ")
    public ApiResponse<RevenueTrendResponse> getTrend(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.success("Lấy doanh thu theo ngày thành công", revenueService.getTrend(days));
    }

    @GetMapping("/courses")
    @Operation(summary = "Khóa có doanh thu trong kỳ, cao trước; lọc theo tên khóa, giảng viên")
    public ApiResponse<PageResponse<CourseRevenueResponse>> getCourses(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @Positive Long teacherId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success("Lấy doanh thu theo khóa thành công",
                revenueService.getCourses(days, keyword, teacherId, page, size));
    }

    @GetMapping("/teachers")
    @Operation(summary = "Giảng viên có doanh thu trong kỳ, cao trước; tìm theo tên, email")
    public ApiResponse<PageResponse<TeacherRevenueResponse>> getTeachers(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success("Lấy doanh thu theo giảng viên thành công",
                revenueService.getTeachers(days, keyword, page, size));
    }

    @GetMapping("/orders")
    @Operation(summary = "Đơn đã thanh toán trong kỳ, mới trước; tìm theo mã đơn, học viên")
    public ApiResponse<PageResponse<PaidOrderResponse>> getOrders(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @Positive Long courseId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success("Lấy đơn đã thanh toán thành công",
                revenueService.getOrders(days, keyword, courseId, page, size));
    }
}
