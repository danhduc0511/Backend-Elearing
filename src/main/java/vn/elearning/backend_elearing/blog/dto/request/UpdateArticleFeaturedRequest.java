package vn.elearning.backend_elearing.blog.dto.request;

import jakarta.validation.constraints.Positive;

// featuredOrder = null nghĩa là bỏ nổi bật
public record UpdateArticleFeaturedRequest(@Positive Integer featuredOrder) {
}
