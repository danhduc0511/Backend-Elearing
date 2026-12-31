package vn.elearning.backend_elearing.blog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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
import vn.elearning.backend_elearing.blog.dto.request.CreateArticleRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleFeaturedRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleStatusRequest;
import vn.elearning.backend_elearing.blog.dto.response.ArticleResponse;
import vn.elearning.backend_elearing.blog.dto.response.ArticleStatsResponse;
import vn.elearning.backend_elearing.blog.enums.ArticleStatus;
import vn.elearning.backend_elearing.blog.enums.ArticleType;
import vn.elearning.backend_elearing.blog.service.ArticleService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

@RestController
@RequestMapping("/api/v1/articles")
@RequiredArgsConstructor
@Tag(name = "Article", description = "Blog kiến thức")
@SecurityRequirement(name = "bearerAuth")
public class ArticleController {
    private static final int MAX_PAGE_SIZE = 100;

    private final ArticleService articleService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an article (teacher/admin)")
    public ApiResponse<ArticleResponse> createArticle(
            @Valid @RequestBody CreateArticleRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.<ArticleResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tạo bài viết thành công")
                .data(articleService.createArticle(request, getUserId(jwt)))
                .build();
    }

    @PutMapping("/{articleId}")
    @Operation(summary = "Update an article (author/admin)")
    public ApiResponse<ArticleResponse> updateArticle(
            @PathVariable @Positive Long articleId,
            @Valid @RequestBody UpdateArticleRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật bài viết thành công",
                articleService.updateArticle(articleId, request, getUserId(jwt)));
    }

    @DeleteMapping("/{articleId}")
    @Operation(summary = "Delete an article (author/admin)")
    public ApiResponse<Void> deleteArticle(
            @PathVariable @Positive Long articleId,
            @AuthenticationPrincipal Jwt jwt) {
        articleService.deleteArticle(articleId, getUserId(jwt));
        return ApiResponse.success("Xóa bài viết thành công", null);
    }

    @PatchMapping("/{articleId}/status")
    @Operation(summary = "Publish, archive or move an article back to draft")
    public ApiResponse<ArticleResponse> updateStatus(
            @PathVariable @Positive Long articleId,
            @Valid @RequestBody UpdateArticleStatusRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật trạng thái bài viết thành công",
                articleService.updateStatus(articleId, request, getUserId(jwt)));
    }

    @PatchMapping("/{articleId}/featured")
    @Operation(summary = "Set or clear the featured order of an article (admin)")
    public ApiResponse<ArticleResponse> updateFeatured(
            @PathVariable @Positive Long articleId,
            @Valid @RequestBody UpdateArticleFeaturedRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật bài nổi bật thành công",
                articleService.updateFeatured(articleId, request, getUserId(jwt)));
    }

    @GetMapping("/me")
    @Operation(summary = "Get articles written by the authenticated teacher")
    public ApiResponse<PageResponse<ArticleResponse>> getMyArticles(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ArticleStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Positive @Max(MAX_PAGE_SIZE) int size) {
        return ApiResponse.success("Lấy danh sách bài viết của tôi thành công",
                articleService.getMyArticles(getUserId(jwt), status, keyword, page, size));
    }

    @GetMapping("/me/stats")
    @Operation(summary = "Count the authenticated teacher's articles by status")
    public ApiResponse<ArticleStatsResponse> getMyStats(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy thống kê bài viết thành công",
                articleService.getMyStats(getUserId(jwt)));
    }

    @GetMapping
    @Operation(summary = "Get published articles")
    public ApiResponse<PageResponse<ArticleResponse>> getPublishedArticles(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @Positive Long categoryId,
            @RequestParam(required = false) ArticleType type,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Positive @Max(MAX_PAGE_SIZE) int size) {
        return ApiResponse.success("Lấy danh sách bài viết thành công",
                articleService.getPublishedArticles(keyword, categoryId, type, tag, page, size));
    }

    @GetMapping("/{articleId}")
    @Operation(summary = "Get article detail")
    public ApiResponse<ArticleResponse> getArticle(
            @PathVariable @Positive Long articleId,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy chi tiết bài viết thành công",
                articleService.getArticle(articleId, getUserId(jwt)));
    }

    private Long getUserId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
