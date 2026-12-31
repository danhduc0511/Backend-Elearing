package vn.elearning.backend_elearing.audit.anomaly;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.ai.dto.response.AnomalyVerdict;
import vn.elearning.backend_elearing.ai.service.AnomalyExplainer;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyAnalysisResponse.Finding;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyGroup.RelatedEvent;
import vn.elearning.backend_elearing.audit.entity.AuditLog;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.repository.AuditLogRepository;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

class AnomalyAnalysisServiceTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    private static final Instant AT = Instant.parse("2026-12-30T19:11:04Z");

    private AnomalyQueries queries;
    private AnomalyExplainer explainer;
    private AuditLogRepository logs;
    private UserRepository users;
    private AnomalyAnalysisService service;

    @BeforeEach
    void setUp() {
        queries = mock(AnomalyQueries.class);
        explainer = mock(AnomalyExplainer.class);
        logs = mock(AuditLogRepository.class);
        users = mock(UserRepository.class);
        service = new AnomalyAnalysisService(queries, explainer, logs, users);
        // AI giả luôn chọn MEDIUM
        when(explainer.explain(any())).thenAnswer(inv -> inv.<List<AnomalyGroup>>getArgument(0).stream()
                .map(g -> new AnomalyVerdict("C", AnomalySeverity.MEDIUM, "Lý do " + g.key(), "Theo dõi")).toList());
    }

    private static AnomalyGroup group(AnomalyType type, String key, Long actorId, long count, boolean succeeded,
                                      Instant endedAt, RelatedEvent... related) {
        return new AnomalyGroup(type, key, actorId, "STUDENT", "203.0.113.45", AT, endedAt, count, 1, 1,
                succeeded, false, false, List.of(related));
    }

    @Test
    void rejectsBadRange() {
        assertInvalid(null, TODAY);
        assertInvalid(TODAY, null);
        assertInvalid(TODAY, TODAY.minusDays(1));
        assertInvalid(TODAY, TODAY.plusDays(1));
        assertInvalid(TODAY.minusDays(90), TODAY);
        verifyNoInteractions(queries, explainer);

        // Đúng 90 ngày thì được
        service.analyze(TODAY.minusDays(89), TODAY);
    }

    @Test
    void usesVietnamDayBoundaries() {
        service.analyze(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2));

        verify(queries).bruteForce(Instant.parse("2026-11-30T17:00:00Z"), Instant.parse("2026-12-02T17:00:00Z"));
    }

    @Test
    void noGroups_doesNotCallAi() {
        when(queries.countEvents(any(), any())).thenReturn(219L);

        AnomalyAnalysisResponse result = service.analyze(TODAY, TODAY);

        assertEquals(219, result.totalEvents());
        assertTrue(result.findings().isEmpty());
        verifyNoInteractions(explainer);
    }

    @Test
    void takeoverAfterTenFailures_staysHighEvenIfAiSaysMedium() {
        RelatedEvent login = new RelatedEvent(99L, AT.plusSeconds(200));
        when(queries.bruteForce(any(), any())).thenReturn(List.of(
                group(AnomalyType.BRUTE_FORCE, "a@x.vn", 7L, 10, true, AT.plusSeconds(100), login),
                group(AnomalyType.BRUTE_FORCE, "b@x.vn", 8L, 9, true, AT.plusSeconds(500))));
        when(queries.eventIds(any(), anyInt())).thenReturn(List.of(5L));
        when(users.findAllById(any())).thenReturn(List.of(
                User.builder().id(7L).email("a@x.vn").status(UserStatus.ACTIVE).build()));
        when(logs.findAllById(any())).thenReturn(List.of(
                AuditLog.builder().id(5L).action(AuditAction.LOGIN_FAILED).createdAt(AT).build(),
                AuditLog.builder().id(99L).action(AuditAction.LOGIN_SUCCESS).createdAt(AT.plusSeconds(200)).build()));

        List<Finding> findings = service.analyze(TODAY, TODAY).findings();

        // HIGH đứng trước dù kết thúc sớm hơn
        Finding high = findings.get(0);
        assertEquals(AnomalySeverity.HIGH, high.severity());
        assertEquals("Lý do a@x.vn", high.reason());
        assertEquals(7L, high.account().id());
        assertEquals(UserStatus.ACTIVE, high.account().status());
        assertEquals(11, high.eventCount());
        assertEquals(AT.plusSeconds(200), high.endedAt());
        assertEquals(List.of(99L, 5L), high.evidence().stream().map(e -> e.id()).toList());
        assertEquals(AnomalySeverity.MEDIUM, findings.get(1).severity());
        assertNull(findings.get(1).account());
        verify(queries).eventIds(argThat(g -> g.key().equals("a@x.vn")), eq(49));
    }

    @Test
    void keepsTenFindings_takeoverFirstThenLargest() {
        when(queries.bruteForce(any(), any())).thenReturn(LongStream.rangeClosed(1, 12)
                .mapToObj(i -> group(AnomalyType.BRUTE_FORCE, "u" + i, i, 4 + i, i == 1, AT)).toList());

        AnomalyAnalysisResponse result = service.analyze(TODAY, TODAY);

        assertEquals(12, result.totalFindings());
        assertEquals(10, result.findings().size());
        List<String> reasons = result.findings().stream().map(Finding::reason).toList();
        assertTrue(reasons.contains("Lý do u1"));
        assertTrue(reasons.contains("Lý do u12"));
        assertFalse(reasons.contains("Lý do u2"));
        assertFalse(reasons.contains("Lý do u3"));
    }

    private void assertInvalid(LocalDate from, LocalDate to) {
        AppException ex = assertThrows(AppException.class, () -> service.analyze(from, to));
        assertEquals(ErrorCode.INVALID_REQUEST, ex.getErrorCode());
    }
}
