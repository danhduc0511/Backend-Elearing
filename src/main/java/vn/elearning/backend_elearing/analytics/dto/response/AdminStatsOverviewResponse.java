package vn.elearning.backend_elearing.analytics.dto.response;

import lombok.Builder;

import java.time.LocalDate;

@Builder
public record AdminStatsOverviewResponse(
        int days,
        LocalDate from,
        LocalDate to,
        PeriodMetric activeUsers,
        PeriodMetric newUsers,
        PeriodMetric newEnrollments,
        PeriodMetric completedLessons
) {
}
