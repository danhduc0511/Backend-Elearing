package vn.elearning.backend_elearing.analytics.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.analytics.enums.ProgressStatus;

import java.math.BigDecimal;
import java.time.Instant;

@Builder
public record CourseStudentStatsResponse(
        String studentId,
        String fullName,
        String email,
        Instant enrolledAt,
        long completedLessons,
        long totalLessons,
        BigDecimal progress,
        ProgressStatus progressStatus,
        Instant lastActivityAt,
        long attempts,
        BigDecimal avgScore,
        Instant lastRemindedAt // giảng viên nhắc riêng gần nhất, chưa nhắc thì null
) {
}
