package vn.elearning.backend_elearing.blog.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import vn.elearning.backend_elearing.blog.enums.ArticleType;

import java.util.List;

@Builder
public record CreateArticleRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 500) String summary,
        @NotBlank String content,
        String thumbnailUrl,
        @NotNull ArticleType articleType,
        @NotNull @Positive Long categoryId,
        @Size(max = 10) List<@NotBlank @Size(max = 100) String> tags,
        Boolean premium,
        Boolean publish
) {
}
