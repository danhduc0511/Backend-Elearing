package vn.elearning.backend_elearing.course.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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
import vn.elearning.backend_elearing.course.dto.response.ChapterLessonsResponse;
import vn.elearning.backend_elearing.course.dto.request.CreateChapterRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateChapterRequest;
import vn.elearning.backend_elearing.course.dto.response.UpdateChapterResponse;
import vn.elearning.backend_elearing.course.dto.response.ChapterResponse;
import vn.elearning.backend_elearing.course.service.ChapterService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/chapters")
@RequiredArgsConstructor
@Tag(name = "Chapter", description = "Chapter management")
public class ChapterController {

    private final ChapterService chapterService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new chapter")
    public ApiResponse<ChapterResponse> createChapter(
            @Valid @RequestBody CreateChapterRequest request) {
        ChapterResponse response = chapterService.createChapter(request);
        return ApiResponse.<ChapterResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tạo chương học thành công")
                .data(response)
                .build();
    }

    @GetMapping
    @Operation(summary = "Giảng viên chủ khóa lấy chương kèm bài học của khóa học")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<ChapterLessonsResponse>> getChaptersWithLessons(
            @RequestParam("courseId") @Positive Long courseId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy danh sách chương kèm bài học thành công", chapterService.getChaptersWithLessons(courseId, getUserId(jwt)));
    }

    @PatchMapping
    @Operation(summary = "Update chapter information")
    public ApiResponse<UpdateChapterResponse> updateChapter(
            @Valid @RequestBody UpdateChapterRequest request) {
        return ApiResponse.success("Cập nhật chương học thành công", chapterService.updateChapter(request));
    }

    @DeleteMapping("/{chapterId}")
    @Operation(summary = "Delete a chapter")
    public ApiResponse<Void> deleteChapter(@PathVariable("chapterId") @Positive Long chapterId) {
        chapterService.deleteChapter(chapterId);
        return ApiResponse.success("Xóa chương học thành công", null);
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
