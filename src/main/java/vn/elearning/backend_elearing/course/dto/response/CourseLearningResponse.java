package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;

@Builder
public record CourseLearningResponse(
        Long id,
        String title,
        String thumbnailUrl,
        Integer progressPercent,
        Long lastLessonId,
        String lastLessonName,
        String lastLessonDescription,
        String videoKey,
        Integer lastWatchedSeconds
) {
}
