package vn.elearning.backend_elearing.analytics.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record TeacherStatsResponse(
        String teacherId,
        String fullName,
        String email,
        long totalCourses,
        long publishedCourses,
        long students,
        BigDecimal completionRate
) {
}
