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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.analytics.dto.response.CourseLessonStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.CourseStudentStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingCourseStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingTrendResponse;
import vn.elearning.backend_elearing.analytics.enums.ProgressStatus;
import vn.elearning.backend_elearing.analytics.service.TeachingStatisticsService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;

/**
 * Thống kê trên các khóa của giảng viên đang đăng nhập.
 */
@RestController
@RequestMapping("/api/v1/teaching-statistics")
@RequiredArgsConstructor
@PreAuthorize("hasRole('TEACHER')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Teaching statistics", description = "Học viên, tiến độ, bài học trong các khóa của giảng viên")
public class TeachingStatisticsController {

    private final TeachingStatisticsService statisticsService;

    @GetMapping("/overview")
    @Operation(summary = "Khóa theo trạng thái, học viên, ghi danh mới, bài hoàn thành, lượt chờ chấm")
    public ApiResponse<TeachingOverviewResponse> getOverview(
            @RequestParam(defaultValue = "30") int days, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy tổng quan giảng dạy thành công",
                statisticsService.getOverview(JwtUser.userId(jwt), days));
    }

    @GetMapping("/trend")
    @Operation(summary = "Ghi danh mới và bài hoàn thành theo ngày, lọc theo khóa")
    public ApiResponse<TeachingTrendResponse> getTrend(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(required = false) @Positive Long courseId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy số liệu theo ngày thành công",
                statisticsService.getTrend(JwtUser.userId(jwt), days, courseId));
    }

    @GetMapping("/courses")
    @Operation(summary = "Bảng khóa của tôi: học viên, tiến độ trung bình, điểm trung bình")
    public ApiResponse<PageResponse<TeachingCourseStatsResponse>> getCourses(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy thống kê khóa học thành công",
                statisticsService.getCourses(JwtUser.userId(jwt), page, size));
    }

    @GetMapping("/courses/{courseId}/students")
    @Operation(summary = "Học viên của khóa: tiến độ, hoạt động gần nhất, điểm trung bình")
    public ApiResponse<PageResponse<CourseStudentStatsResponse>> getStudents(
            @PathVariable("courseId") @Positive Long courseId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) ProgressStatus progress,
            @RequestParam(defaultValue = "enrolledAt") String sort,
            @RequestParam(defaultValue = "desc") String direction,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy danh sách học viên thành công",
                statisticsService.getStudents(JwtUser.userId(jwt), courseId, keyword, progress, sort, direction,
                        page, size));
    }

    @GetMapping("/courses/{courseId}/lessons")
    @Operation(summary = "Tỉ lệ học viên hoàn thành từng bài của khóa")
    public ApiResponse<CourseLessonStatsResponse> getLessons(
            @PathVariable("courseId") @Positive Long courseId, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy thống kê bài học thành công",
                statisticsService.getLessons(JwtUser.userId(jwt), courseId));
    }
}
