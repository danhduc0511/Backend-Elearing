package vn.elearning.backend_elearing.analytics.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

/**
 * Tiện ích chung cho các query thống kê viết bằng SQL thuần.
 */
final class JdbcRows {

    // Ghi danh được tính là học viên
    static final String ENROLLED = "('ACTIVE', 'COMPLETED')";

    private JdbcRows() {
    }

    // Biểu thức ngày theo giờ Việt Nam của một cột timestamptz
    static String day(String column) {
        return "(" + column + " AT TIME ZONE 'Asia/Ho_Chi_Minh')::date";
    }

    static OffsetDateTime ts(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    static long count(NamedParameterJdbcTemplate jdbc, String sql, MapSqlParameterSource params) {
        Long value = jdbc.queryForObject(sql, params, Long.class);
        return value == null ? 0 : value;
    }

    // Query trả 2 cột (day, n) → map ngày → số
    static Map<LocalDate, Long> byDay(NamedParameterJdbcTemplate jdbc, String sql, MapSqlParameterSource params) {
        Map<LocalDate, Long> result = new HashMap<>();
        jdbc.query(sql, params, rs -> {
            result.put(rs.getObject("day", LocalDate.class), rs.getLong("n"));
        });
        return result;
    }

    static MapSqlParameterSource range(Instant start, Instant end) {
        return new MapSqlParameterSource().addValue("start", ts(start)).addValue("end", ts(end));
    }
}
