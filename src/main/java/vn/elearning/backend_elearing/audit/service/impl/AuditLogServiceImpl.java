package vn.elearning.backend_elearing.audit.service.impl;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vn.elearning.backend_elearing.audit.dto.AuditLogQuery;
import vn.elearning.backend_elearing.audit.dto.AuditLogResponse;
import vn.elearning.backend_elearing.audit.entity.AuditLog;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.repository.AuditLogRepository;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int MAX_PAGE_SIZE = 100;

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public void record(AuditAction action, AuditTargetType targetType, Long targetId, String detail) {
        Long actorId = currentUserId();
        User actor = actorId == null ? null : userRepository.findById(actorId).orElse(null);
        save(actor, actorId, null, action, targetType, targetId, detail);
    }

    @Override
    @Transactional
    public void record(User actor, AuditAction action, AuditTargetType targetType, Long targetId, String detail) {
        save(actor, actor == null ? null : actor.getId(), null, action, targetType, targetId, detail);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLoginFailed(String email, String reason) {
        // Email có trong hệ thống thì gắn với user đó để admin thấy tài khoản nào đang bị dò mật khẩu
        User actor = email == null ? null : userRepository.findUserByEmail(email).orElse(null);
        save(actor, actor == null ? null : actor.getId(), email, AuditAction.LOGIN_FAILED,
                AuditTargetType.USER, actor == null ? null : actor.getId(), reason);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getLogs(AuditLogQuery query, int page, int size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE
                || (query.from() != null && query.to() != null && query.from().isAfter(query.to()))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        Specification<AuditLog> spec = Specification.allOf(Stream.of(
                        equalTo("actorId", query.actorId()),
                        equalTo("action", query.action()),
                        equalTo("targetType", query.targetType()),
                        equalTo("targetId", query.targetId()),
                        emailLike(query.keyword()),
                        createdFrom(query),
                        createdBefore(query))
                .filter(Objects::nonNull)
                .toList());
        PageRequest pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<AuditLog> logs = auditLogRepository.findAll(spec, pageable);
        return PageResponse.from(logs, logs.getContent().stream().map(AuditLogResponse::from).toList());
    }

    private void save(User actor, Long actorId, String fallbackEmail, AuditAction action,
                      AuditTargetType targetType, Long targetId, String detail) {
        HttpServletRequest request = currentRequest();
        auditLogRepository.save(AuditLog.builder()
                .actorId(actorId)
                .actorEmail(cut(actor != null ? actor.getEmail() : fallbackEmail, 255))
                .actorRole(actor != null && actor.getRole() != null ? actor.getRole().name() : null)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .detail(cut(detail, 500))
                .ipAddress(request == null ? null : cut(clientIp(request), 45))
                .userAgent(request == null ? null : cut(request.getHeader("User-Agent"), 255))
                .build());
    }

    // Id người gọi lấy từ subject của access token; không có token thì null
    private static Long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtToken)) {
            return null;
        }
        try {
            return Long.valueOf(jwtToken.getToken().getSubject());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes instanceof ServletRequestAttributes servlet ? servlet.getRequest() : null;
    }

    // Sau proxy thì IP thật là địa chỉ đầu tiên trong X-Forwarded-For
    static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].strip();
        }
        return request.getRemoteAddr();
    }

    private static String cut(String value, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.strip();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    private static Specification<AuditLog> equalTo(String field, Object value) {
        return value == null ? null : (root, query, cb) -> cb.equal(root.get(field), value);
    }

    private static Specification<AuditLog> emailLike(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String pattern = "%" + keyword.strip().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("actorEmail")), pattern, '\\');
    }

    private static Specification<AuditLog> createdFrom(AuditLogQuery query) {
        if (query.from() == null) {
            return null;
        }
        Instant start = query.from().atStartOfDay(ZONE).toInstant();
        return (root, q, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), start);
    }

    // to tính cả ngày đó: lấy trước 0 giờ ngày hôm sau
    private static Specification<AuditLog> createdBefore(AuditLogQuery query) {
        if (query.to() == null) {
            return null;
        }
        Instant end = query.to().plusDays(1).atStartOfDay(ZONE).toInstant();
        return (root, q, cb) -> cb.lessThan(root.get("createdAt"), end);
    }
}
