package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record UpdateChapterRequest(
        @NotNull(message = "Chapter ID is required")
        @Positive(message = "Chapter ID must be greater than 0")
        Long chapterId,

        @Size(max = 255, message = "Title must not exceed 255 characters")
        @Pattern(regexp = "(?s).*\\S.*", message = "Title must not be blank")
        String title,

        @Size(max = 255, message = "Description must not exceed 255 characters")
        String description
) {
}
