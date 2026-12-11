package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;

import java.util.List;

@Builder
public record CourseProgressResponse(
        Long courseId,
        long totalLessons,
        long completedLessons,
        Double progress,
        Boolean isCompleted,
        List<Long> completedLessonIds
) {
}
