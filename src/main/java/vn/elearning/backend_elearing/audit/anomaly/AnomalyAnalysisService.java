package vn.elearning.backend_elearing.audit.anomaly;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vn.elearning.backend_elearing.ai.dto.response.AnomalyVerdict;
import vn.elearning.backend_elearing.ai.service.AnomalyExplainer;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyAnalysisResponse.Account;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyAnalysisResponse.Finding;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyGroup.RelatedEvent;
import vn.elearning.backend_elearing.audit.dto.AuditLogResponse;
import vn.elearning.backend_elearing.audit.entity.AuditLog;
import vn.elearning.backend_elearing.audit.repository.AuditLogRepository;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Phân tích hành vi bất thường: SQL tìm nhóm vượt ngưỡng, AI xếp mức độ và giải thích,
 * service ghép lời AI với tài khoản và dòng nhật ký thật.
 * Không mở transaction ở đây để không giữ kết nối CSDL trong lúc chờ AI.
 */
@Service
@RequiredArgsConstructor
public class AnomalyAnalysisService {

    static final int MAX_DAYS = 90;
    static final int MAX_FINDINGS = 10;
    static final int MAX_EVIDENCE = 50;
    // Dò sai từ ngần này lần rồi vào được thì luôn là HIGH, AI không hạ được
    static final int FORCED_HIGH_FAILURES = 10;

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AnomalyQueries queries;
    private final AnomalyExplainer explainer;
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AnomalyAnalysisResponse analyze(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to) || to.isAfter(LocalDate.now(ZONE))
                || ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        Instant start = from.atStartOfDay(ZONE).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(ZONE).toInstant();

        long totalEvents = queries.countEvents(start, end);
        List<AnomalyGroup> all = Stream.of(queries.bruteForce(start, end),
                        queries.credentialStuffing(start, end),
                        queries.massAdminAction(start, end))
                .flatMap(List::stream)
                .sorted(Comparator.comparing(AnomalyGroup::loginSucceeded)
                        .thenComparing(AnomalyGroup::count).reversed())
                .toList();
        if (all.isEmpty()) {
            return new AnomalyAnalysisResponse(from, to, totalEvents, 0, List.of());
        }

        List<AnomalyGroup> groups = all.stream().limit(MAX_FINDINGS).toList();
        List<List<AuditLogResponse>> evidence = groups.stream().map(this::evidence).toList();
        Map<Long, User> users = userRepository
                .findAllById(groups.stream().map(AnomalyGroup::actorId).filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));

        List<AnomalyVerdict> verdicts = explainer.explain(groups);
        List<Finding> findings = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            findings.add(finding(groups.get(i), verdicts.get(i), users, evidence.get(i)));
        }
        findings.sort(Comparator.comparing(Finding::severity)
                .thenComparing(Finding::endedAt, Comparator.reverseOrder()));
        return new AnomalyAnalysisResponse(from, to, totalEvents, all.size(), List.copyOf(findings));
    }

    private static Finding finding(AnomalyGroup group, AnomalyVerdict verdict, Map<Long, User> users,
                                   List<AuditLogResponse> evidence) {
        User user = group.actorId() == null ? null : users.get(group.actorId());
        Instant startedAt = Stream.concat(Stream.of(group.startedAt()), group.related().stream().map(RelatedEvent::at))
                .min(Comparator.naturalOrder()).orElseThrow();
        Instant endedAt = Stream.concat(Stream.of(group.endedAt()), group.related().stream().map(RelatedEvent::at))
                .max(Comparator.naturalOrder()).orElseThrow();
        return new Finding(group.type(),
                forcedHigh(group) ? AnomalySeverity.HIGH : verdict.severity(),
                group.loginSucceeded(),
                user == null ? null : new Account(user.getId(), user.getEmail(), user.getStatus()),
                group.ipAddress(), startedAt, endedAt, group.count() + group.related().size(),
                verdict.reason(), verdict.recommendation(), evidence);
    }

    private static boolean forcedHigh(AnomalyGroup group) {
        return group.type() == AnomalyType.BRUTE_FORCE && group.loginSucceeded()
                && group.count() >= FORCED_HIGH_FAILURES;
    }

    // Sự kiện liên quan luôn được giữ, phần còn lại lấy các dòng mới nhất của nhóm
    private List<AuditLogResponse> evidence(AnomalyGroup group) {
        List<Long> ids = new ArrayList<>(group.related().stream().map(RelatedEvent::id).toList());
        ids.addAll(queries.eventIds(group, MAX_EVIDENCE - ids.size()));
        return auditLogRepository.findAllById(ids).stream()
                .sorted(Comparator.comparing(AuditLog::getCreatedAt).thenComparing(AuditLog::getId).reversed())
                .map(AuditLogResponse::from)
                .toList();
    }
}
