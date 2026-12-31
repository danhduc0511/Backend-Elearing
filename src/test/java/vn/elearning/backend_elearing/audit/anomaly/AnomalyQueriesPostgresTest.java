package vn.elearning.backend_elearing.audit.anomaly;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SQL dùng cú pháp riêng của PostgreSQL nên phải chạy trên PostgreSQL thật.
 * Chỉ chạy khi có ANOMALY_TEST_DB_URL (kèm _USER, _PASSWORD). Dữ liệu nằm trong bảng tạm của phiên, không đụng bảng thật.
 */
@EnabledIfEnvironmentVariable(named = "ANOMALY_TEST_DB_URL", matches = ".+")
class AnomalyQueriesPostgresTest {

    // 0 giờ ngày 31/12/2026 giờ Việt Nam
    private static final Instant START = Instant.parse("2026-12-30T17:00:00Z");
    private static final Instant END = START.plusSeconds(86400);
    private static final String WRONG = "Sai email hoặc mật khẩu";
    private static final String IP = "203.0.113.45";

    private SingleConnectionDataSource dataSource;
    private JdbcTemplate jdbc;
    private AnomalyQueries queries;

    @BeforeEach
    void setUp() {
        dataSource = new SingleConnectionDataSource(System.getenv("ANOMALY_TEST_DB_URL"),
                System.getenv("ANOMALY_TEST_DB_USER"), System.getenv("ANOMALY_TEST_DB_PASSWORD"), true);
        jdbc = new JdbcTemplate(dataSource);
        // Bảng tạm che bảng thật cùng tên trong phiên này
        jdbc.execute("CREATE TEMP TABLE audit_logs (id BIGSERIAL, actor_id BIGINT, actor_email VARCHAR(255),"
                + " actor_role VARCHAR(20), action VARCHAR(50), detail VARCHAR(500), ip_address VARCHAR(45),"
                + " created_at TIMESTAMP(6) WITH TIME ZONE)");
        queries = new AnomalyQueries(new NamedParameterJdbcTemplate(jdbc));
    }

    @AfterEach
    void tearDown() {
        dataSource.destroy();
    }

    private void log(long second, Long actorId, String email, String action, String detail, String ip) {
        jdbc.update("INSERT INTO audit_logs (actor_id, actor_email, actor_role, action, detail, ip_address, created_at)"
                        + " VALUES (?, ?, 'STUDENT', ?, ?, ?, ?)", actorId, email, action, detail, ip,
                OffsetDateTime.ofInstant(START.plusSeconds(second), ZoneOffset.UTC));
    }

    private void fails(int count, int stepSeconds) {
        for (int i = 0; i < count; i++) {
            log((long) i * stepSeconds, 7L, i % 2 == 0 ? "a@x.vn" : "A@X.vn", "LOGIN_FAILED", WRONG, IP);
        }
    }

    private void event(long second, String action) {
        log(second, 7L, "a@x.vn", action, null, IP);
    }

    @Test
    void bruteForce_needsFiveFailures() {
        fails(4, 10);
        assertTrue(queries.bruteForce(START, END).isEmpty());

        event(50, "LOGIN_FAILED");
        AnomalyGroup g = queries.bruteForce(START, END).get(0);
        assertEquals(5, g.count());
        assertEquals("a@x.vn", g.key());
        assertEquals(7L, g.actorId());
        assertEquals(IP, g.ipAddress());
        assertFalse(g.loginSucceeded());
        assertEquals(START.plusSeconds(50), g.endedAt());
    }

    @Test
    void bruteForce_splitsWhenGapIsOverTenMinutes() {
        fails(5, 600);
        assertEquals(1, queries.bruteForce(START, END).size());

        jdbc.update("DELETE FROM audit_logs");
        fails(5, 660);
        assertTrue(queries.bruteForce(START, END).isEmpty());
    }

    @Test
    void bruteForce_successThenPasswordChange_isTakeover() {
        fails(6, 10);
        event(60, "LOGIN_SUCCESS");
        event(100, "PASSWORD_CHANGED");

        AnomalyGroup g = queries.bruteForce(START, END).get(0);
        assertTrue(g.loginSucceeded());
        assertTrue(g.passwordChangedAfter());
        assertEquals(2, g.related().size());
    }

    @Test
    void bruteForce_successInsideGroupStillCounts() {
        fails(5, 10);
        event(45, "LOGIN_SUCCESS");
        // Chủ tài khoản gõ sai vì mật khẩu vừa bị đổi: nhóm kéo dài qua lần đăng nhập đúng
        event(300, "LOGIN_FAILED");

        assertTrue(queries.bruteForce(START, END).get(0).loginSucceeded());
    }

    @Test
    void bruteForce_passwordResetBeforeSuccess_isForgottenPassword() {
        fails(6, 10);
        event(100, "PASSWORD_CHANGED");
        event(120, "LOGIN_SUCCESS");

        AnomalyGroup g = queries.bruteForce(START, END).get(0);
        assertFalse(g.loginSucceeded());
        assertFalse(g.passwordChangedAfter());
    }

    @Test
    void bruteForce_successFromAnotherIpOrTooLateIsIgnored() {
        fails(6, 10);
        log(60, 7L, "a@x.vn", "LOGIN_SUCCESS", null, "192.0.2.9");
        event(50 + 1801, "LOGIN_SUCCESS");

        assertFalse(queries.bruteForce(START, END).get(0).loginSucceeded());
    }

    @Test
    void bruteForce_ignoresLockedAccountAndKeepsUnknownEmail() {
        for (int i = 0; i < 6; i++) {
            log(i, 7L, "locked@x.vn", "LOGIN_FAILED", "Tài khoản không còn hoạt động", IP);
            log(i, null, "ghost@x.vn", "LOGIN_FAILED", WRONG, IP);
        }

        List<AnomalyGroup> groups = queries.bruteForce(START, END);
        assertEquals(1, groups.size());
        assertEquals("ghost@x.vn", groups.get(0).key());
        assertNull(groups.get(0).actorId());
    }

    @Test
    void range_includesBothEndsOfVietnamDay() {
        log(-1, 7L, "a@x.vn", "LOGIN_FAILED", WRONG, IP);
        log(0, 7L, "a@x.vn", "LOGIN_FAILED", WRONG, IP);
        log(86399, 7L, "a@x.vn", "LOGIN_FAILED", WRONG, IP);
        log(86400, 7L, "a@x.vn", "LOGIN_FAILED", WRONG, IP);

        assertEquals(2, queries.countEvents(START, END));
    }

    @Test
    void credentialStuffing_countsDistinctEmails() {
        for (int i = 0; i < 6; i++) {
            log(i, 7L, "u" + i % 4 + "@x.vn", "LOGIN_FAILED", WRONG, IP);
        }
        assertTrue(queries.credentialStuffing(START, END).isEmpty());

        log(7, 8L, "u9@x.vn", "LOGIN_FAILED", WRONG, IP);
        AnomalyGroup g = queries.credentialStuffing(START, END).get(0);
        assertEquals(5, g.emailCount());
        assertEquals(7, g.count());
        assertEquals(IP, g.key());
        assertNull(g.actorId());
        assertFalse(g.loginSucceeded());

        log(20, 8L, "u9@x.vn", "LOGIN_SUCCESS", null, IP);
        assertTrue(queries.credentialStuffing(START, END).get(0).loginSucceeded());
    }

    @Test
    void massAdminAction_reportsNewIpAndPrecedingLogin() {
        log(100, 2L, "ad@x.vn", "LOGIN_SUCCESS", null, IP);
        for (int i = 0; i < 5; i++) {
            log(130 + i * 30L, 2L, "ad@x.vn", i == 0 ? "USER_LOCKED" : "USER_DELETED", "x", IP);
        }
        AnomalyGroup g = queries.massAdminAction(START, END).get(0);
        assertTrue(g.newIp());
        assertEquals(1, g.related().size());
        assertEquals(5, g.count());

        log(-86400, 2L, "ad@x.vn", "LOGIN_SUCCESS", null, IP);
        assertFalse(queries.massAdminAction(START, END).get(0).newIp());
    }

    @Test
    void eventIds_newestFirstWithinGroupOnly() {
        fails(6, 10);
        log(2000, 7L, "a@x.vn", "LOGIN_FAILED", WRONG, IP);
        AnomalyGroup g = queries.bruteForce(START, END).get(0);

        assertEquals(6, queries.eventIds(g, 50).size());
        assertEquals(List.of(6L, 5L, 4L), queries.eventIds(g, 3));
    }
}
