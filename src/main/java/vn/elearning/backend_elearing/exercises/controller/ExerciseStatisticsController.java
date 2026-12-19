package vn.elearning.backend_elearing.exercises.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.exercises.dto.response.CourseExerciseStatsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsRowResponse;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.service.ExerciseStatisticsService;

@RestController
@RequestMapping("/api/v1/exercise-statistics")
@RequiredArgsConstructor
@Tag(name = "Exercise statistics", description = "Thống kê câu hỏi, bài kiểm tra theo khóa cho giảng viên")
public class ExerciseStatisticsController {
    private final ExerciseStatisticsService statisticsService;

    @GetMapping("/courses/{courseId}")
    @Operation(summary = "Tổng quan câu hỏi, đề và kết quả làm bài của khóa")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<CourseExerciseStatsResponse> getCourseStats(
            @PathVariable("courseId") @Positive Long courseId, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy thống kê khóa học thành công",
                statisticsService.getCourseStats(courseId, JwtUser.userId(jwt)));
    }

    @GetMapping("/courses/{courseId}/exercises")
    @Operation(summary = "Bảng thống kê từng đề của khóa, phân trang")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResponse<ExerciseStatsRowResponse>> getExerciseRows(
            @PathVariable("courseId") @Positive Long courseId,
            @RequestParam(required = false) ExerciseStatus status,
            @RequestParam(required = false) @Positive Long lessonId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy thống kê các bài kiểm tra thành công",
                statisticsService.getExerciseRows(courseId, status, lessonId, page, size, JwtUser.userId(jwt)));
    }

    @GetMapping("/exercises/{exerciseId}")
    @Operation(summary = "Thống kê chi tiết một đề: phân bố điểm, từng câu, từng đáp án")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseStatsDetailResponse> getExerciseDetail(
            @PathVariable("exerciseId") @Positive Long exerciseId, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy thống kê bài kiểm tra thành công",
                statisticsService.getExerciseDetail(exerciseId, JwtUser.userId(jwt)));
    }
}
