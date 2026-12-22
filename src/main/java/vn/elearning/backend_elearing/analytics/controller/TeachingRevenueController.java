package vn.elearning.backend_elearing.analytics.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.analytics.dto.response.CourseRevenueResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PaidOrderResponse;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueTrendResponse;
import vn.elearning.backend_elearing.analytics.service.RevenueStatisticsService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;

/**
 * Doanh thu các khóa của giảng viên đang đăng nhập.
 */
@RestController
@RequestMapping("/api/v1/teaching-statistics/revenue")
@RequiredArgsConstructor
@PreAuthorize("hasRole('TEACHER')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Teaching revenue", description = "Doanh thu các khóa của giảng viên")
public class TeachingRevenueController {

    private final RevenueStatisticsService revenueService;

    @GetMapping("/overview")
    @Operation(summary = "Doanh thu, số đơn của kỳ so với kỳ trước và tổng từ trước đến nay")
    public ApiResponse<RevenueOverviewResponse> getOverview(
            @RequestParam(defaultValue = "30") int days, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy tổng quan doanh thu thành công",
                revenueService.teachingOverview(JwtUser.userId(jwt), days));
    }

    @GetMapping("/trend")
    @Operation(summary = "Doanh thu, số đơn theo từng ngày, lọc theo khóa")
    public ApiResponse<RevenueTrendResponse> getTrend(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(required = false) @Positive Long courseId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy doanh thu theo ngày thành công",
                revenueService.teachingTrend(JwtUser.userId(jwt), days, courseId));
    }

    @GetMapping("/courses")
    @Operation(summary = "Khóa của tôi có doanh thu trong kỳ, cao trước")
    public ApiResponse<PageResponse<CourseRevenueResponse>> getCourses(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy doanh thu theo khóa thành công",
                revenueService.teachingCourses(JwtUser.userId(jwt), days, page, size));
    }

    @GetMapping("/orders")
    @Operation(summary = "Đơn đã thanh toán của khóa mình trong kỳ, mới trước")
    public ApiResponse<PageResponse<PaidOrderResponse>> getOrders(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(required = false) @Positive Long courseId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy đơn đã thanh toán thành công",
                revenueService.teachingOrders(JwtUser.userId(jwt), days, courseId, page, size));
    }
}
