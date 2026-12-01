package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.LessonType;

@Builder
public record UpdateLessonRequest(
        @NotNull(message = "Lesson ID is required")
        @Positive(message = "Lesson ID must be greater than 0")
        Long lessonId,

        @Size(max = 255, message = "Title must not exceed 255 characters")
        @Pattern(regexp = "(?s).*\\S.*", message = "Title must not be blank")
        String title,

        String description,

        @Size(max = 2048, message = "Video key must not exceed 2048 characters")
        @Pattern(regexp = "(?s).*\\S.*", message = "Video key must not be blank")
        String videoKey,

        LessonType lessonType,

        @PositiveOrZero(message = "Duration seconds must be greater than or equal to 0")
        Integer durationSecond,

        Boolean isFreePreview,

        @Pattern(regexp = "(?s).*\\S.*", message = "Markdown content must not be blank")
        String markdownContent
) {
}
