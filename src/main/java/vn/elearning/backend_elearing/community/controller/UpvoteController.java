package vn.elearning.backend_elearing.community.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.community.dto.response.VoteResponse;
import vn.elearning.backend_elearing.community.service.UpvoteService;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Upvote", description = "Post and comment upvotes")
public class UpvoteController {
    private final UpvoteService upvoteService;

    @PostMapping("/posts/{postId}/upvote")
    @Operation(summary = "Upvote a post")
    public ApiResponse<VoteResponse> upvotePost(
            @PathVariable("postId") @Positive Long postId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Thích bài viết thành công",
                upvoteService.upvotePost(getUserId(jwt), postId));
    }

    @PostMapping("/comments/{commentId}/upvote")
    @Operation(summary = "Upvote a comment")
    public ApiResponse<VoteResponse> upvoteComment(
            @PathVariable("commentId") @Positive Long commentId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Thích bình luận thành công",
                upvoteService.upvoteComment(getUserId(jwt), commentId));
    }

    @DeleteMapping("/posts/{postId}/upvote")
    @Operation(summary = "Remove a post upvote")
    public ApiResponse<Void> downvotePost(
            @PathVariable("postId") @Positive Long postId,
            @AuthenticationPrincipal Jwt jwt) {
        upvoteService.downvotePost(getUserId(jwt), postId);
        return ApiResponse.success("Bỏ thích bài viết thành công", null);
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
