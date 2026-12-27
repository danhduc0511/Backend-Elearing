package vn.elearning.backend_elearing.community.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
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
import vn.elearning.backend_elearing.community.dto.request.CreatePostRequest;
import vn.elearning.backend_elearing.community.dto.request.PinPostRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdatePostRequest;
import vn.elearning.backend_elearing.community.dto.response.PostResponse;
import vn.elearning.backend_elearing.community.service.PostService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
@Tag(name = "Post", description = "Post management")
public class PostController {
    private final PostService postService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new post")
    public ApiResponse<PostResponse> createPost(
            @Valid @RequestBody CreatePostRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        PostResponse response = postService.createPost(request, getUserId(jwt));
        return ApiResponse.<PostResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tạo bài viết thành công")
                .data(response)
                .build();
    }

    @GetMapping("/courses/{courseId}")
    @Operation(summary = "Get a paginated list of posts by course")
    public ApiResponse<PageResponse<PostResponse>> getPostsByCourseId(
            @PathVariable("courseId") @Positive Long courseId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Positive int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        return ApiResponse.success("Lấy danh sách bài viết theo khóa học thành công",
                postService.getPostsByCourseId(courseId, getViewerId(jwt), page, size, sortBy, direction));
    }

    @GetMapping("/teaching")
    @Operation(summary = "Get posts in courses taught by the authenticated teacher")
    public ApiResponse<PageResponse<PostResponse>> getTeachingPosts(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @Positive Long courseId,
            @RequestParam(defaultValue = "false") boolean needsAnswer,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return ApiResponse.success("Lấy bài viết trong khóa mình dạy thành công",
                postService.getTeachingPosts(getUserId(jwt), courseId, needsAnswer, keyword, page, size));
    }

    @GetMapping("/{postId}")
    @Operation(summary = "Get a post")
    public ApiResponse<PostResponse> getPost(
            @PathVariable("postId") @Positive Long postId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy bài viết thành công",
                postService.getPost(postId, getViewerId(jwt)));
    }

    @PutMapping("/{postId}/pin")
    @Operation(summary = "Pin or unpin a post (course teacher only)")
    public ApiResponse<PostResponse> pinPost(
            @PathVariable("postId") @Positive Long postId,
            @Valid @RequestBody PinPostRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật ghim bài viết thành công",
                postService.pinPost(getUserId(jwt), postId, request.pinned()));
    }

    @PutMapping("/{postId}")
    @Operation(summary = "Update a post")
    public ApiResponse<PostResponse> updatePost(
            @PathVariable("postId") @Positive Long postId,
            @Valid @RequestBody UpdatePostRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật bài viết thành công",
                postService.updatePost(getUserId(jwt), postId, request));
    }

    @DeleteMapping("/{postId}")
    @Operation(summary = "Delete a post")
    public ApiResponse<Void> deletePost(
            @PathVariable("postId") @Positive Long postId,
            @AuthenticationPrincipal Jwt jwt) {
        postService.deletePost(getUserId(jwt), postId);
        return ApiResponse.success("Xóa bài viết thành công", null);
    }

    @GetMapping("/me")
    @Operation(summary = "Get posts of the authenticated user")
    public ApiResponse<PageResponse<PostResponse>> getMyPosts(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Positive int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        return ApiResponse.success("Lấy danh sách bài viết của tôi thành công",
                postService.getMyPosts(getUserId(jwt), page, size, sortBy, direction));
    }

    @GetMapping("/saved")
    @Operation(summary = "Get posts saved by the authenticated user, latest saved first")
    public ApiResponse<PageResponse<PostResponse>> getSavedPosts(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return ApiResponse.success("Lấy danh sách bài viết đã lưu thành công",
                postService.getSavedPosts(getUserId(jwt), page, size));
    }

    @GetMapping("/users/{userId}")
    @Operation(summary = "Get posts by user")
    public ApiResponse<List<PostResponse>> getPostsByUserId(
            @PathVariable("userId") @Positive Long userId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Positive int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        return ApiResponse.success("Lấy danh sách bài viết theo người dùng thành công",
                postService.getPostsByUserId(userId, getViewerId(jwt), page, size, sortBy, direction).content());
    }

    // API đọc công khai: khách -> null; token có subject sai -> 401 như các API khác
    private Long getViewerId(Jwt jwt) {
        return jwt == null ? null : getUserId(jwt);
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
