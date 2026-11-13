package vn.elearning.backend_elearing.course.dto.response;

public record UpdateLessonProgressRequest(
        Long lessonId,
        Integer watchedSeconds,
        Boolean isCompleted
) {
}
