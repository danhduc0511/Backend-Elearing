package vn.elearning.backend_elearing.audit.dto;

import vn.elearning.backend_elearing.audit.entity.AuditLog;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        Long actorId,
        String actorEmail,
        String actorRole,
        AuditAction action,
        AuditTargetType targetType,
        Long targetId,
        String detail,
        String ipAddress,
        String userAgent,
        Instant createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(log.getId(), log.getActorId(), log.getActorEmail(), log.getActorRole(),
                log.getAction(), log.getTargetType(), log.getTargetId(), log.getDetail(),
                log.getIpAddress(), log.getUserAgent(), log.getCreatedAt());
    }
}
