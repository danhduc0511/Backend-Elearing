package vn.elearning.backend_elearing.analytics.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record CategoryStatsResponse(
        String categoryId,
        String title,
        long publishedCourses,
        long enrollments,
        long students,
        BigDecimal completionRate
) {
}
