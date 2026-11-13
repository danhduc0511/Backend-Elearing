package vn.elearning.backend_elearing.course.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.LessonType;

@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CreateLessonResponse(
        String id,
        String name,
        Boolean isFree,
        LessonType lessonType,
        Boolean isCompleted
) {
}
