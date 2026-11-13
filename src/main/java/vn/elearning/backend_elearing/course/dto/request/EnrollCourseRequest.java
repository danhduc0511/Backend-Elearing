package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotNull;

public record EnrollCourseRequest(
        @NotNull(message = "ID khóa học không được để trống")
        Long courseId
) {
}
