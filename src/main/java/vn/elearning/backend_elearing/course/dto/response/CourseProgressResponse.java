package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;

@Builder
public record CourseProgressResponse(
        Long courseId,
        long totalLessons,
        long completedLessons,
        Double progress,
        Boolean isCompleted
) {
}
