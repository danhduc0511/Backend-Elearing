package vn.elearning.backend_elearing.course.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.UpdateProgressRequest;
import vn.elearning.backend_elearing.course.dto.response.CourseProgressResponse;
import vn.elearning.backend_elearing.course.service.LessonProgressService;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Lesson Progress", description = "Lesson and course learning progress")
public class LessonProgressController {
    private final LessonProgressService lessonProgressService;

    @PutMapping("/lessons/{lessonId}/progress")
    @Operation(summary = "Create or update the authenticated user's lesson progress")
    public ApiResponse<Void> updateProgress(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("lessonId") @Positive Long lessonId,
            @Valid @RequestBody UpdateProgressRequest request
    ) {
        Long userId = getUserId(jwt);
        lessonProgressService.upsertProgress(userId, lessonId, request);
        return ApiResponse.success("Cập nhật tiến độ bài học thành công", null);
    }

    @GetMapping("/courses/{courseId}/progress")
    @Operation(summary = "Get the authenticated user's course progress")
    public ApiResponse<CourseProgressResponse> getCourseProgress(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") Long courseId
    ) {
        Long userId = getUserId(jwt);
        CourseProgressResponse response = lessonProgressService.getCourseProgress(userId, courseId);
        return ApiResponse.success("Lấy tiến độ khóa học thành công", response);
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
