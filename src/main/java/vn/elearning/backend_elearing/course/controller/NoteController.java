package vn.elearning.backend_elearing.course.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.course.dto.request.CreateNoteRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateNoteRequest;
import vn.elearning.backend_elearing.course.dto.response.NoteResponse;
import vn.elearning.backend_elearing.course.service.NoteService;

import java.util.List;

/** Ghi chú cá nhân theo bài học. */
@RestController
@RequestMapping("/api/v1/notes")
@RequiredArgsConstructor
@Tag(name = "Notes", description = "Ghi chú cá nhân theo bài học")
public class NoteController {

    private final NoteService noteService;

    @GetMapping
    @Operation(summary = "Ghi chú của tôi, mới nhất trước; lọc theo khóa, giới hạn số lượng")
    public ApiResponse<List<NoteResponse>> getMine(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId,
            @RequestParam(value = "limit", required = false) @Min(1) @Max(100) Integer limit
    ) {
        return ApiResponse.success("Lấy danh sách ghi chú thành công",
                noteService.getMine(JwtUser.userId(jwt), courseId, limit));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Tạo ghi chú tại một mốc của bài học; cần xem được nội dung bài")
    public ApiResponse<NoteResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateNoteRequest request
    ) {
        return ApiResponse.<NoteResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Đã lưu ghi chú")
                .data(noteService.create(JwtUser.userId(jwt), request))
                .build();
    }

    @PutMapping("/{id}")
    @Operation(summary = "Sửa nội dung và nhãn ghi chú của tôi")
    public ApiResponse<NoteResponse> update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id,
            @Valid @RequestBody UpdateNoteRequest request
    ) {
        return ApiResponse.success("Đã cập nhật ghi chú", noteService.update(JwtUser.userId(jwt), id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa ghi chú của tôi")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id
    ) {
        noteService.delete(JwtUser.userId(jwt), id);
        return ApiResponse.success("Đã xóa ghi chú", null);
    }
}
