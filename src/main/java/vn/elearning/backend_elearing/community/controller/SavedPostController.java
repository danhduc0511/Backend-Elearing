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
import vn.elearning.backend_elearing.community.dto.response.SavedPostResponse;
import vn.elearning.backend_elearing.community.service.SavedPostService;

@RestController
@RequestMapping("/api/v1/posts/{postId}/save")
@RequiredArgsConstructor
@Tag(name = "Saved Post", description = "Saved post management")
public class SavedPostController {
    private final SavedPostService savedPostService;

    @PostMapping
    @Operation(summary = "Save a post for the authenticated user")
    public ApiResponse<SavedPostResponse> savePost(
            @PathVariable("postId") @Positive Long postId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lưu bài viết thành công",
                savedPostService.savePost(getUserId(jwt), postId));
    }

    @DeleteMapping
    @Operation(summary = "Remove a saved post for the authenticated user")
    public ApiResponse<Void> unsavePost(
            @PathVariable("postId") @Positive Long postId,
            @AuthenticationPrincipal Jwt jwt) {
        savedPostService.unsavePost(getUserId(jwt), postId);
        return ApiResponse.success("Bỏ lưu bài viết thành công", null);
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
