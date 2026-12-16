package vn.elearning.backend_elearing.audit.dto;

import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;

import java.time.LocalDate;

/**
 * Bộ lọc nhật ký; trường null thì bỏ qua. from/to là ngày theo giờ Việt Nam, tính cả hai đầu.
 */
public record AuditLogQuery(
        Long actorId,
        AuditAction action,
        AuditTargetType targetType,
        Long targetId,
        String keyword,
        LocalDate from,
        LocalDate to
) {
}
