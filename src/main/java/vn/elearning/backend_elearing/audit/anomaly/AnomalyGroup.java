package vn.elearning.backend_elearing.audit.anomaly;

import java.time.Instant;
import java.util.List;

/**
 * Một nhóm sự kiện vượt ngưỡng, do SQL tìm ra.
 *
 * @param key       giá trị gom nhóm: email chữ thường, IP hoặc id người thực hiện (tùy type)
 * @param ipAddress IP duy nhất của nhóm; nhiều IP thì null
 * @param related   sự kiện liên quan ngoài nhóm: lần đăng nhập đúng, lần đổi mật khẩu
 */
public record AnomalyGroup(
        AnomalyType type,
        String key,
        Long actorId,
        String actorRole,
        String ipAddress,
        Instant startedAt,
        Instant endedAt,
        long count,
        long emailCount,
        long ipCount,
        boolean loginSucceeded,
        boolean passwordChangedAfter,
        boolean newIp,
        List<RelatedEvent> related
) {

    public record RelatedEvent(Long id, Instant at) {
    }
}
