package vn.elearning.backend_elearing.blog.service;

import vn.elearning.backend_elearing.blog.dto.request.CreateArticleRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleFeaturedRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleStatusRequest;
import vn.elearning.backend_elearing.blog.dto.response.ArticleResponse;
import vn.elearning.backend_elearing.blog.dto.response.ArticleStatsResponse;
import vn.elearning.backend_elearing.blog.enums.ArticleStatus;
import vn.elearning.backend_elearing.blog.enums.ArticleType;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

public interface ArticleService {
    ArticleResponse createArticle(CreateArticleRequest request, Long userId);

    ArticleResponse updateArticle(Long articleId, UpdateArticleRequest request, Long userId);

    void deleteArticle(Long articleId, Long userId);

    ArticleResponse updateStatus(Long articleId, UpdateArticleStatusRequest request, Long userId);

    ArticleResponse updateFeatured(Long articleId, UpdateArticleFeaturedRequest request, Long userId);

    PageResponse<ArticleResponse> getMyArticles(Long userId, ArticleStatus status, String keyword, int page, int size);

    ArticleStatsResponse getMyStats(Long userId);

    PageResponse<ArticleResponse> getPublishedArticles(String keyword, Long categoryId, ArticleType type, String tag,
                                                       int page, int size);

    ArticleResponse getArticle(Long articleId, Long userId);
}
