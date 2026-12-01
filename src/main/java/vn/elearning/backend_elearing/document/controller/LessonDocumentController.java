package vn.elearning.backend_elearing.document.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.document.dto.request.UpdateLessonDocumentRequest;
import vn.elearning.backend_elearing.document.dto.response.DocumentDownloadResponse;
import vn.elearning.backend_elearing.document.dto.response.LessonDocumentResponse;
import vn.elearning.backend_elearing.document.dto.response.LessonDocumentStatsResponse;
import vn.elearning.backend_elearing.document.enums.DocumentFileType;
import vn.elearning.backend_elearing.document.service.LessonDocumentService;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Lesson Document", description = "Tài liệu đính kèm theo bài học")
@SecurityRequirement(name = "bearerAuth")
public class LessonDocumentController {
    private final LessonDocumentService documentService;

    @PostMapping(value = "/lessons/{lessonId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a document to a lesson (course teacher/admin)")
    public ApiResponse<LessonDocumentResponse> uploadDocument(
            @PathVariable @Positive Long lessonId,
            @RequestPart("file") MultipartFile file,
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.<LessonDocumentResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tải lên tài liệu thành công")
                .data(documentService.uploadDocument(lessonId, file, title, description, getUserId(jwt)))
                .build();
    }

    @GetMapping("/lessons/{lessonId}/documents")
    @Operation(summary = "Get documents of a lesson")
    public ApiResponse<List<LessonDocumentResponse>> getLessonDocuments(
            @PathVariable @Positive Long lessonId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy danh sách tài liệu của bài học thành công",
                documentService.getLessonDocuments(lessonId, getUserId(jwt)));
    }

    @PatchMapping("/lesson-documents/{documentId}")
    @Operation(summary = "Update title and description of a document")
    public ApiResponse<LessonDocumentResponse> updateDocument(
            @PathVariable @Positive Long documentId,
            @Valid @RequestBody UpdateLessonDocumentRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật tài liệu thành công",
                documentService.updateDocument(documentId, request, getUserId(jwt)));
    }

    @DeleteMapping("/lesson-documents/{documentId}")
    @Operation(summary = "Delete a document")
    public ApiResponse<Void> deleteDocument(
            @PathVariable @Positive Long documentId,
            @AuthenticationPrincipal Jwt jwt) {
        documentService.deleteDocument(documentId, getUserId(jwt));
        return ApiResponse.success("Xóa tài liệu thành công", null);
    }

    @GetMapping("/lesson-documents/me")
    @Operation(summary = "Get documents in courses taught by the authenticated teacher")
    public ApiResponse<PageResponse<LessonDocumentResponse>> getMyDocuments(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @Positive Long courseId,
            @RequestParam(required = false) @Positive Long lessonId,
            @RequestParam(required = false) DocumentFileType fileType,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Positive int size) {
        return ApiResponse.success("Lấy danh sách tài liệu thành công",
                documentService.getMyDocuments(getUserId(jwt), courseId, lessonId, fileType, keyword, page, size));
    }

    @GetMapping("/lesson-documents/me/stats")
    @Operation(summary = "Count documents of the authenticated teacher by file type")
    public ApiResponse<LessonDocumentStatsResponse> getMyStats(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy thống kê tài liệu thành công", documentService.getMyStats(getUserId(jwt)));
    }

    @PostMapping("/lesson-documents/{documentId}/download")
    @Operation(summary = "Record a download and return the file link")
    public ApiResponse<DocumentDownloadResponse> downloadDocument(
            @PathVariable @Positive Long documentId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy link tải tài liệu thành công",
                documentService.downloadDocument(documentId, getUserId(jwt)));
    }

    private Long getUserId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
