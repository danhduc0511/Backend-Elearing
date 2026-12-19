package vn.elearning.backend_elearing.analytics.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@Builder
public record TeachingOverviewResponse(
        int days,
        LocalDate from,
        LocalDate to,
        CourseCounts courses,
        long students,
        BigDecimal completionRate,
        PeriodMetric newEnrollments,
        PeriodMetric completedLessons,
        long pendingGrading
) {

    // byStatus luôn đủ mọi trạng thái
    public record CourseCounts(long total, Map<CourseStaus, Long> byStatus) {
    }
}
