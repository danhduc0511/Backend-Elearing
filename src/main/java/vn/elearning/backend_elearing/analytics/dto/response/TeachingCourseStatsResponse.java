package vn.elearning.backend_elearing.analytics.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.math.BigDecimal;

@Builder
public record TeachingCourseStatsResponse(
        String courseId,
        String title,
        CourseStaus status,
        long totalLessons,
        long students,
        long newStudents7d,
        BigDecimal avgProgress,
        long completedStudents,
        BigDecimal avgScore
) {
}
