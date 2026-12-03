package vn.elearning.backend_elearing.community.controller;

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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.community.dto.request.CreateCommentRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdateCommentRequest;
import vn.elearning.backend_elearing.community.dto.response.CommentResponse;
import vn.elearning.backend_elearing.community.service.CommentService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.util.List;

@RestController
@RequestMapping("/api/v1/comments")
@RequiredArgsConstructor
@Tag(name = "Comment", description = "Comment management")
public class CommentController {
    private final CommentService commentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create a comment or reply")
    public ApiResponse<CommentResponse> createComment(
            @Valid @RequestBody CreateCommentRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        CommentResponse response = commentService.createComment(request, getUserId(jwt));
        return ApiResponse.<CommentResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tạo bình luận thành công")
                .data(response)
                .build();
    }

    @GetMapping("/posts/{postId}")
    @Operation(summary = "Get comments by post")
    public ApiResponse<List<CommentResponse>> getCommentsByPostId(
            @PathVariable("postId") @Positive Long postId) {
        return ApiResponse.success("Lấy bình luận theo bài viết thành công",
                commentService.getCommentsByPostId(postId));
    }

    @GetMapping("/lessons/{lessonId}")
    @Operation(summary = "Get comments by lesson")
    public ApiResponse<List<CommentResponse>> getCommentsByLessonId(
            @PathVariable("lessonId") @Positive Long lessonId) {
        return ApiResponse.success("Lấy bình luận theo bài học thành công",
                commentService.getCommentsByLessonId(lessonId));
    }

    @GetMapping("/{parentId}/replies")
    @Operation(summary = "Get direct replies to a comment")
    public ApiResponse<List<CommentResponse>> getCommentsByParentId(
            @PathVariable("parentId") @Positive Long parentId) {
        return ApiResponse.success("Lấy phản hồi của bình luận thành công",
                commentService.getCommentsByParentId(parentId));
    }

    @PutMapping("/{commentId}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update a comment")
    public ApiResponse<CommentResponse> updateComment(
            @PathVariable("commentId") @Positive Long commentId,
            @Valid @RequestBody UpdateCommentRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật bình luận thành công",
                commentService.updateComment(getUserId(jwt), commentId, request));
    }

    @DeleteMapping("/{commentId}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Delete a comment")
    public ApiResponse<Void> deleteComment(
            @PathVariable("commentId") @Positive Long commentId,
            @AuthenticationPrincipal Jwt jwt) {
        commentService.deleteComment(getUserId(jwt), commentId);
        return ApiResponse.success("Xóa bình luận thành công", null);
    }

    // Không có JWT hoặc subject không phải userId dương -> 401
    private Long getUserId(Jwt jwt) {
        if (jwt == null) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        try {
            long userId = Long.parseLong(jwt.getSubject());
            if (userId <= 0) {
                throw new AppException(ErrorCode.UNAUTHENTICATED);
            }
            return userId;
        } catch (NumberFormatException exception) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
    }
}
