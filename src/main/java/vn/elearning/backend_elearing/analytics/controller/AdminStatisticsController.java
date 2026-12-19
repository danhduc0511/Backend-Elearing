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
import vn.elearning.backend_elearing.analytics.dto.response.AdminCourseStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.AdminStatsOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.AdminStatsTrendResponse;
import vn.elearning.backend_elearing.analytics.dto.response.CategoryStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeacherStatsResponse;
import vn.elearning.backend_elearing.analytics.service.AdminStatisticsService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.util.List;

/**
 * Thống kê toàn hệ thống. Quyền ADMIN được chặn ở SecurityConfig (/api/v1/admin/**).
 */
@RestController
@RequestMapping("/api/v1/admin/statistics")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin - Statistics", description = "Thống kê người dùng, danh mục, khóa học, giảng viên (chỉ ADMIN)")
public class AdminStatisticsController {

    private final AdminStatisticsService statisticsService;

    @GetMapping("/overview")
    @Operation(summary = "Người dùng hoạt động, người dùng mới, ghi danh mới, bài hoàn thành; so với kỳ trước")
    public ApiResponse<AdminStatsOverviewResponse> getOverview(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.success("Lấy tổng quan thành công", statisticsService.getOverview(days));
    }

    @GetMapping("/trend")
    @Operation(summary = "Số liệu theo từng ngày của kỳ")
    public ApiResponse<AdminStatsTrendResponse> getTrend(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.success("Lấy số liệu theo ngày thành công", statisticsService.getTrend(days));
    }

    @GetMapping("/categories")
    @Operation(summary = "Thống kê từng danh mục khóa học")
    public ApiResponse<List<CategoryStatsResponse>> getCategories() {
        return ApiResponse.success("Lấy thống kê danh mục thành công", statisticsService.getCategories());
    }

    @GetMapping("/courses")
    @Operation(summary = "Bảng khóa học: ghi danh, tỉ lệ hoàn thành; lọc và sắp xếp")
    public ApiResponse<PageResponse<AdminCourseStatsResponse>> getCourses(
            @RequestParam(required = false) @Positive Long categoryId,
            @RequestParam(required = false) CourseStaus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "enrollments") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success("Lấy thống kê khóa học thành công",
                statisticsService.getCourses(categoryId, status, keyword, sort, page, size));
    }

    @GetMapping("/teachers")
    @Operation(summary = "Bảng giảng viên: số khóa, học viên, tỉ lệ hoàn thành")
    public ApiResponse<PageResponse<TeacherStatsResponse>> getTeachers(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success("Lấy thống kê giảng viên thành công",
                statisticsService.getTeachers(keyword, page, size));
    }
}
