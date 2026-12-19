package vn.elearning.backend_elearing.analytics.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.math.BigDecimal;
import java.time.Instant;

@Builder
public record AdminCourseStatsResponse(
        String courseId,
        String title,
        String teacherName,
        String categoryTitle,
        CourseStaus status,
        long enrollments,
        BigDecimal completionRate,
        Instant createdAt
) {
}
