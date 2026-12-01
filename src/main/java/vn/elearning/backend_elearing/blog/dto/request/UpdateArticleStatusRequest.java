package vn.elearning.backend_elearing.blog.dto.request;

import jakarta.validation.constraints.NotNull;
import vn.elearning.backend_elearing.blog.enums.ArticleStatus;

public record UpdateArticleStatusRequest(@NotNull ArticleStatus status) {
}
