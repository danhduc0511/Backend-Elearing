package vn.elearning.backend_elearing.course.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.course.dto.request.CreateChapterRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateChapterRequest;
import vn.elearning.backend_elearing.course.dto.response.UpdateChapterResponse;
import vn.elearning.backend_elearing.course.dto.response.ChapterResponse;
import vn.elearning.backend_elearing.course.service.ChapterService;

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

    @PatchMapping
    @Operation(summary = "Update chapter information")
    public ApiResponse<UpdateChapterResponse> updateChapter(
            @Valid @RequestBody UpdateChapterRequest request) {
        return ApiResponse.success(chapterService.updateChapter(request));
    }

    @DeleteMapping("/{chapterId}")
    @Operation(summary = "Delete a chapter")
    public ApiResponse<Void> deleteChapter(@PathVariable("chapterId") @Positive Long chapterId) {
        chapterService.deleteChapter(chapterId);
        return ApiResponse.success("Xóa chương học thành công", null);
    }
}
