package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import org.hibernate.validator.constraints.URL;
import vn.elearning.backend_elearing.course.enums.CourseType;
import vn.elearning.backend_elearing.course.enums.CourseLevel;

import java.math.BigDecimal;
import java.util.List;

@Builder
public record CreateCourseRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 255, message = "Title must not exceed 255 characters")
        String title,

        @Size(max = 255, message = "Description must not exceed 255 characters")
        String description,

        @Size(max = 8, message = "Prerequisites must not exceed 8 items")
        List<@Size(max = 150, message = "Each prerequisite must not exceed 150 characters") String> prerequisites,

        @Size(max = 8, message = "Learning outcomes must not exceed 8 items")
        List<@Size(max = 150, message = "Each learning outcome must not exceed 150 characters") String> whatYouWillLearn,

        @NotNull(message = "Price is required")
        @PositiveOrZero(message = "Price must be greater than or equal to 0")
        @Digits(integer = 10, fraction = 2, message = "Price must have at most 10 integer digits and 2 decimal places")
        BigDecimal price,

        @NotNull(message = "Course level is required")
        CourseLevel courseLevel,

        @NotNull(message = "Course type is required")
        CourseType courseType,

        @URL(message = "Image URL must be valid")
        @Size(max = 2048, message = "Image URL must not exceed 2048 characters")
        String thumbnailUrl,

        @NotNull(message = "Category ID is required")
        @Positive(message = "Category ID must be greater than 0")
        Long categoryId
) {
}
