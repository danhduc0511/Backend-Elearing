package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;
import vn.elearning.backend_elearing.course.enums.LessonType;

/**
 * Required: title, lessionType, ChapterId.
 * Optional: videoUrl, durationSecond, isFreePreview, markdownContent.
 */
public record CreateLessionRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 255, message = "Title must not exceed 255 characters")
        String title,

        @URL(message = "Video URL must be valid")
        @Size(max = 2048, message = "Video URL must not exceed 2048 characters")
        String videoUrl,

        @NotNull(message = "Lesson type is required")
        LessonType lessionType,

        @PositiveOrZero(message = "Duration seconds must be greater than or equal to 0")
        Integer durationSecond,

        @Pattern(regexp = "true|false", message = "Free preview must be true or false")
        String isFreePreview,

        @Pattern(regexp = "(?s).*\\S.*", message = "Markdown content must not be blank")
        String markdownContent,

        @NotNull(message = "Chapter ID is required")
        @Positive(message = "Chapter ID must be greater than 0")
        Long ChapterId
) {
}
