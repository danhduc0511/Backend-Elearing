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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateLessonRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateLessonRequest;
import vn.elearning.backend_elearing.course.dto.response.CreateLessonResponse;
import vn.elearning.backend_elearing.course.dto.response.LessonDetailResponse;
import vn.elearning.backend_elearing.course.service.LessonService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/lessons")
@RequiredArgsConstructor
@Tag(name = "Lesson", description = "Lesson management")
public class LessonController {
    private final LessonService lessonService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new lesson")
    public ApiResponse<CreateLessonResponse> createLesson(
            @Valid @RequestBody CreateLessonRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.<CreateLessonResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tạo bài học thành công")
                .data(lessonService.createLesson(request, getUserId(jwt)))
                .build();
    }

    @GetMapping
    @Operation(summary = "Get all lessons in a chapter")
    public ApiResponse<List<LessonDetailResponse>> getAllLessonByChapterId(
            @RequestParam("chapterId") @Positive Long chapterId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy danh sách bài học thành công",
                lessonService.getAllLessonByChapterId(chapterId, getUserId(jwt)));
    }

    @GetMapping("/{lessonId}")
    @Operation(summary = "Get lesson details")
    public ApiResponse<LessonDetailResponse> getLessonById(
            @PathVariable("lessonId") @Positive Long lessonId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy chi tiết bài học thành công",
                lessonService.getLessonById(lessonId, getUserId(jwt)));
    }

    @PatchMapping
    @Operation(summary = "Update lesson information")
    public ApiResponse<LessonDetailResponse> updateLesson(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateLessonRequest request) {
        return ApiResponse.success("Cập nhật bài học thành công", lessonService.updateLesson(request, getUserId(jwt)));
    }

    @DeleteMapping("/{lessonId}")
    @Operation(summary = "Delete a lesson")
    public ApiResponse<Void> deleteLesson(
            @PathVariable("lessonId") @Positive Long lessonId,
            @AuthenticationPrincipal Jwt jwt) {
        lessonService.deleteLesson(lessonId, getUserId(jwt));
        return ApiResponse.success("Xóa bài học thành công", null);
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
