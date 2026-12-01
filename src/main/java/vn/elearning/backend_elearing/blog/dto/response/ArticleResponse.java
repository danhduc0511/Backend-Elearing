package vn.elearning.backend_elearing.blog.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.blog.enums.ArticleStatus;
import vn.elearning.backend_elearing.blog.enums.ArticleType;

import java.time.Instant;
import java.util.List;

@Builder(toBuilder = true)
public record ArticleResponse(
        Long id,
        String title,
        String summary,
        String content,
        String thumbnailUrl,
        ArticleType articleType,
        ArticleStatus status,
        boolean premium,
        Integer featuredOrder,
        long viewCount,
        Instant publishedAt,
        Long categoryId,
        String categoryTitle,
        List<String> tags,
        Long authorId,
        String authorName,
        Instant createdAt,
        Instant updatedAt
) {
}
