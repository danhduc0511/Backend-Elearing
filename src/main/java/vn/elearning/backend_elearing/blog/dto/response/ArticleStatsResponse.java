package vn.elearning.backend_elearing.blog.dto.response;

import lombok.Builder;

@Builder
public record ArticleStatsResponse(
        long total,
        long published,
        long draft,
        long archived
) {
}
