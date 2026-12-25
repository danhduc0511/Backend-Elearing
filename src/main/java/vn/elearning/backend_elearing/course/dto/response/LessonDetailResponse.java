package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.LessonType;
@Builder
public record LessonDetailResponse(
        String id,
        String name,
        String description,
        String markdownContent,
        String videoKey,
        Boolean isFree,
        Boolean canAccess,
        LessonType lessonType,
        Boolean isCompleted
) {


}
