package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.course.enums.LessonType;

/**
 * Required: title, lessonType, chapterId.
 * Optional: videoKey, durationSecond, isFreePreview, markdownContent.
 */
public record CreateLessonRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 255, message = "Title must not exceed 255 characters")
        String title,

        String description,

        @Size(max = 2048, message = "Video key must not exceed 2048 characters")
        String videoKey,

        @NotNull(message = "Lesson type is required")
        LessonType lessonType,

        @PositiveOrZero(message = "Duration seconds must be greater than or equal to 0")
        Integer durationSecond,

        Boolean isFreePreview,

        @Pattern(regexp = "(?s).*\\S.*", message = "Markdown content must not be blank")
        String markdownContent,

        @NotNull(message = "Chapter ID is required")
        @Positive(message = "Chapter ID must be greater than 0")
        Long chapterId
) {
}
