package vn.elearning.backend_elearing.audit.anomaly;

import vn.elearning.backend_elearing.audit.dto.AuditLogResponse;
import vn.elearning.backend_elearing.user.enums.UserStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * totalFindings có thể lớn hơn số phần tử findings; eventCount có thể lớn hơn số dòng evidence.
 */
public record AnomalyAnalysisResponse(
        LocalDate from,
        LocalDate to,
        long totalEvents,
        int totalFindings,
        List<Finding> findings
) {

    public record Finding(
            AnomalyType type,
            AnomalySeverity severity,
            boolean loginSucceeded,
            // null: dấu hiệu theo IP hoặc email không có trong hệ thống
            Account account,
            // null: nhóm có nhiều IP
            String ipAddress,
            Instant startedAt,
            Instant endedAt,
            long eventCount,
            String reason,
            String recommendation,
            List<AuditLogResponse> evidence
    ) {
    }

    public record Account(Long id, String email, UserStatus status) {
    }
}
