package vn.elearning.backend_elearing.course.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateCourseRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.CourseDetailResponse;
import vn.elearning.backend_elearing.course.dto.response.CourseReviewResponse;
import vn.elearning.backend_elearing.course.dto.response.CreateCourseResponse;
import vn.elearning.backend_elearing.course.dto.response.TeacherCourseSummaryResponse;
import vn.elearning.backend_elearing.course.service.CourseReviewService;
import vn.elearning.backend_elearing.course.service.CourseService;

@RestController
@RequestMapping("/api/v1/courses")
@RequiredArgsConstructor
@Tag(name = "Course", description = "Course management")
public class CourseController {
    private final CourseService courseService;
    private final CourseReviewService courseReviewService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new course")
    public ApiResponse<CreateCourseResponse> createCourse(
            @Valid @RequestBody CreateCourseRequest request, @AuthenticationPrincipal Jwt jwt) {
        Long userId = getUserId(jwt);
        CreateCourseResponse response = courseService.createCourse(request, userId);
        return ApiResponse.<CreateCourseResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tạo khóa học thành công")
                .data(response)
                .build();
    }

    @GetMapping
    @Operation(summary = "Get a paginated list of published courses")
    public ApiResponse<PageResponse<CourseDetailResponse>> getAllCourse(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction
    ) {
        return ApiResponse.success("Lấy danh sách khóa học thành công", courseService.getAllCourse(page, size, sortBy, direction));
    }

    @GetMapping("/me")
    @Operation(summary = "Get courses created by the authenticated teacher")
    public ApiResponse<PageResponse<TeacherCourseSummaryResponse>> getMyCourses(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction
    ) {
        Long userId = getUserId(jwt);
        return ApiResponse.success("Lấy danh sách khóa học của giảng viên thành công", courseService.getMyCourses(userId, page, size, sortBy, direction));
    }

    @GetMapping("/slug/{slug}")
    @Operation(summary = "Get published course details by slug")
    public ApiResponse<CourseDetailResponse> getCourseBySlug(@PathVariable("slug") String slug) {
        return ApiResponse.success("Lấy chi tiết khóa học thành công", courseService.getCourseBySlug(slug));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get details of a course owned by the authenticated teacher, in any status")
    public ApiResponse<CourseDetailResponse> getMyCourse(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id
    ) {
        Long userId = getUserId(jwt);
        return ApiResponse.success("Lấy khóa học của giảng viên thành công", courseService.getMyCourse(id, userId));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a course owned by the authenticated user")
    public ApiResponse<CourseDetailResponse> updateCourse(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id,
            @Valid @RequestBody UpdateCourseRequest request
    ) {
        Long userId = getUserId(jwt);
        return ApiResponse.success("Cập nhật khóa học thành công", courseService.updateCourse(id, request, userId));
    }

    @DeleteMapping("/{courseId}")
    @Operation(summary = "Unpublish a course owned by the authenticated user")
    public ApiResponse<Void> softDeleteCourse(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId
    ) {
        Long userId = getUserId(jwt);
        String message = courseService.softDeleteCourse(courseId, userId);
        return ApiResponse.success(message, null);
    }

    @PostMapping("/{id}/submit-review")
    @Operation(summary = "Submit a course owned by the authenticated teacher for admin review")
    public ApiResponse<CourseReviewResponse> submitForReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id
    ) {
        Long userId = getUserId(jwt);
        return ApiResponse.success("Gửi duyệt khóa học thành công", courseReviewService.submitForReview(id, userId));
    }

    @GetMapping("/{id}/reviews/latest")
    @Operation(summary = "Get the latest review step of a course owned by the authenticated teacher")
    public ApiResponse<CourseReviewResponse> getLatestReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id
    ) {
        Long userId = getUserId(jwt);
        return ApiResponse.success("Lấy kết quả duyệt gần nhất thành công", courseReviewService.getLatestReview(id, userId));
    }

    private Long getUserId(Jwt jwt) {
        if (jwt == null) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
    }
}
