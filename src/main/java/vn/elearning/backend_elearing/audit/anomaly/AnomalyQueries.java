package vn.elearning.backend_elearing.audit.anomaly;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyGroup.RelatedEvent;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL tìm nhóm sự kiện bất thường trong audit_logs.
 * Sự kiện cùng khóa, cách nhau không quá 10 phút thì cùng một nhóm; nhóm đủ ngưỡng mới được trả về.
 */
@Repository
@RequiredArgsConstructor
public class AnomalyQueries {

    static final int THRESHOLD = 5;

    // Lần sai do tài khoản đã khóa không phải dò mật khẩu
    private static final String FAILED_LOGIN =
            "action = 'LOGIN_FAILED' AND detail IS DISTINCT FROM 'Tài khoản không còn hoạt động'";
    private static final String MASS_ACTION =
            "action IN ('USER_DELETED', 'USER_LOCKED', 'CATEGORY_DELETED', 'ARTICLE_DELETED_BY_ADMIN')";

    private static final String EMAIL_KEY = "lower(actor_email)";
    private static final String IP_KEY = "ip_address";
    private static final String ACTOR_KEY = "actor_id::text";

    private final NamedParameterJdbcTemplate jdbc;

    public long countEvents(Instant start, Instant end) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE created_at >= :start AND created_at < :end",
                range(start, end), Long.class);
        return n == null ? 0 : n;
    }

    /**
     * Nhiều lần đăng nhập sai vào một email. Đăng nhập đúng được tính từ sau lần sai thứ 5 tới 30 phút sau lần cuối.
     * Đổi mật khẩu trước khi đăng nhập đúng là người quên mật khẩu vừa đặt lại bằng OTP nên không tính.
     */
    public List<AnomalyGroup> bruteForce(Instant start, Instant end) {
        String sql = groups(EMAIL_KEY, FAILED_LOGIN, "COUNT(*)") + """
                SELECT g.*, ok.id AS login_id, ok.created_at AS login_at, pw.id AS password_id, pw.created_at AS password_at,
                       ok.id IS NOT NULL AS login_succeeded, FALSE AS new_ip
                FROM groups g
                LEFT JOIN LATERAL (
                    SELECT s.id, s.created_at, s.ip_address FROM audit_logs s
                    WHERE s.action = 'LOGIN_SUCCESS' AND s.actor_id = g.actor_id AND s.ip_address = ANY (g.ips)
                      AND s.created_at >= g.threshold_at AND s.created_at <= g.ended_at + INTERVAL '30 minutes'
                      AND NOT EXISTS (
                          SELECT 1 FROM audit_logs r
                          WHERE r.action = 'PASSWORD_CHANGED' AND r.actor_id = g.actor_id
                            AND r.created_at >= g.started_at AND r.created_at <= s.created_at)
                    ORDER BY s.created_at, s.id LIMIT 1
                ) ok ON TRUE
                LEFT JOIN LATERAL (
                    SELECT p.id, p.created_at FROM audit_logs p
                    WHERE p.action = 'PASSWORD_CHANGED' AND p.actor_id = g.actor_id AND p.ip_address = ok.ip_address
                      AND p.created_at > ok.created_at AND p.created_at <= ok.created_at + INTERVAL '30 minutes'
                    ORDER BY p.created_at, p.id LIMIT 1
                ) pw ON TRUE
                """;
        return query(AnomalyType.BRUTE_FORCE, sql, start, end);
    }

    /** Một IP đăng nhập sai vào nhiều email khác nhau. */
    public List<AnomalyGroup> credentialStuffing(Instant start, Instant end) {
        String sql = groups(IP_KEY, FAILED_LOGIN, "COUNT(DISTINCT lower(actor_email))") + """
                SELECT g.*, ok.id AS login_id, ok.created_at AS login_at,
                       NULL::bigint AS password_id, NULL::timestamptz AS password_at,
                       ok.id IS NOT NULL AS login_succeeded, FALSE AS new_ip
                FROM groups g
                LEFT JOIN LATERAL (
                    SELECT s.id, s.created_at FROM audit_logs s
                    WHERE s.action = 'LOGIN_SUCCESS' AND s.ip_address = g.key AND lower(s.actor_email) = ANY (g.emails)
                      AND s.created_at >= g.threshold_at AND s.created_at <= g.ended_at + INTERVAL '30 minutes'
                    ORDER BY s.created_at, s.id LIMIT 1
                ) ok ON TRUE
                """;
        return query(AnomalyType.CREDENTIAL_STUFFING, sql, start, end);
    }

    /** Một người xóa, khóa hàng loạt; kèm lần đăng nhập ngay trước đó và cho biết IP có mới với người đó không. */
    public List<AnomalyGroup> massAdminAction(Instant start, Instant end) {
        String sql = groups(ACTOR_KEY, MASS_ACTION, "COUNT(*)") + """
                SELECT g.*, ok.id AS login_id, ok.created_at AS login_at,
                       NULL::bigint AS password_id, NULL::timestamptz AS password_at,
                       FALSE AS login_succeeded,
                       g.ip_count = 1 AND NOT EXISTS (
                           SELECT 1 FROM audit_logs h
                           WHERE h.actor_id = g.actor_id AND h.ip_address = g.ips[1]
                             AND h.created_at < g.started_at - INTERVAL '30 minutes') AS new_ip
                FROM groups g
                LEFT JOIN LATERAL (
                    SELECT s.id, s.created_at FROM audit_logs s
                    WHERE s.action = 'LOGIN_SUCCESS' AND s.actor_id = g.actor_id
                      AND s.created_at <= g.started_at AND s.created_at >= g.started_at - INTERVAL '30 minutes'
                    ORDER BY s.created_at DESC, s.id DESC LIMIT 1
                ) ok ON TRUE
                """;
        return query(AnomalyType.MASS_ADMIN_ACTION, sql, start, end);
    }

    /** Id các dòng nhật ký của nhóm, mới nhất trước. */
    public List<Long> eventIds(AnomalyGroup group, int limit) {
        String key = switch (group.type()) {
            case BRUTE_FORCE -> EMAIL_KEY;
            case CREDENTIAL_STUFFING -> IP_KEY;
            case MASS_ADMIN_ACTION -> ACTOR_KEY;
        };
        String filter = group.type() == AnomalyType.MASS_ADMIN_ACTION ? MASS_ACTION : FAILED_LOGIN;
        return jdbc.queryForList("SELECT id FROM audit_logs WHERE " + filter + " AND " + key + " = :key"
                        + " AND created_at >= :start AND created_at <= :end ORDER BY created_at DESC, id DESC LIMIT :limit",
                range(group.startedAt(), group.endedAt()).addValue("key", group.key()).addValue("limit", limit),
                Long.class);
    }

    // CTE groups: đánh dấu chỗ ngắt quá 10 phút, cộng dồn thành số thứ tự nhóm rồi gộp
    private static String groups(String key, String filter, String measure) {
        return """
                WITH events AS (
                    SELECT id, %1$s AS key, actor_id, actor_role, lower(actor_email) AS email, ip_address, created_at,
                           CASE WHEN created_at - LAG(created_at) OVER (PARTITION BY %1$s ORDER BY created_at, id)
                                     > INTERVAL '10 minutes' THEN 1 ELSE 0 END AS gap
                    FROM audit_logs
                    WHERE %2$s AND %1$s IS NOT NULL AND created_at >= :start AND created_at < :end
                ), numbered AS (
                    SELECT *, SUM(gap) OVER (PARTITION BY key ORDER BY created_at, id) AS part FROM events
                ), groups AS (
                    SELECT key, MAX(actor_id) AS actor_id, MAX(actor_role) AS actor_role,
                           MIN(created_at) AS started_at, MAX(created_at) AS ended_at,
                           (ARRAY_AGG(created_at ORDER BY created_at, id))[%4$d] AS threshold_at,
                           COUNT(*) AS event_count, COUNT(DISTINCT email) AS email_count,
                           COUNT(DISTINCT ip_address) AS ip_count,
                           ARRAY_AGG(DISTINCT ip_address) FILTER (WHERE ip_address IS NOT NULL) AS ips,
                           ARRAY_AGG(DISTINCT email) FILTER (WHERE email IS NOT NULL) AS emails
                    FROM numbered
                    GROUP BY key, part
                    HAVING %3$s >= %4$d
                )
                """.formatted(key, filter, measure.replace("actor_email", "email"), THRESHOLD);
    }

    private List<AnomalyGroup> query(AnomalyType type, String sql, Instant start, Instant end) {
        return jdbc.query(sql, range(start, end), (rs, i) -> map(type, rs));
    }

    private static AnomalyGroup map(AnomalyType type, ResultSet rs) throws SQLException {
        List<RelatedEvent> related = new ArrayList<>();
        for (String name : List.of("login", "password")) {
            Long id = rs.getObject(name + "_id", Long.class);
            if (id != null) {
                related.add(new RelatedEvent(id, instant(rs, name + "_at")));
            }
        }
        boolean byIp = type == AnomalyType.CREDENTIAL_STUFFING;
        String[] ips = rs.getArray("ips") == null ? new String[0] : (String[]) rs.getArray("ips").getArray();
        return new AnomalyGroup(type, rs.getString("key"),
                // Nhóm theo IP gồm nhiều tài khoản nên không gắn với ai
                byIp ? null : rs.getObject("actor_id", Long.class),
                byIp ? null : rs.getString("actor_role"),
                ips.length == 1 ? ips[0] : null,
                instant(rs, "started_at"), instant(rs, "ended_at"),
                rs.getLong("event_count"), rs.getLong("email_count"), rs.getLong("ip_count"),
                rs.getBoolean("login_succeeded"), rs.getObject("password_id") != null, rs.getBoolean("new_ip"),
                List.copyOf(related));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class).toInstant();
    }

    private static MapSqlParameterSource range(Instant start, Instant end) {
        return new MapSqlParameterSource()
                .addValue("start", OffsetDateTime.ofInstant(start, ZoneOffset.UTC))
                .addValue("end", OffsetDateTime.ofInstant(end, ZoneOffset.UTC));
    }
}
