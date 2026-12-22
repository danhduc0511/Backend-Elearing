package vn.elearning.backend_elearing.analytics.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static vn.elearning.backend_elearing.analytics.repository.JdbcRows.day;

/**
 * Query doanh thu. Doanh thu là tổng amount của đơn PAID, tính theo thời điểm tiền về (paid_at).
 * Không lấy từ enrollments.price_paid vì ghi danh cũ có giá nhưng chưa từng thu tiền.
 */
@Repository
@RequiredArgsConstructor
public class RevenueQueries {

    // Alias dùng chung: o đơn, c khóa, t giảng viên đứng tên khóa, s học viên
    private static final String FROM = " FROM payment_orders o"
            + " JOIN courses c ON c.id = o.course_id"
            + " JOIN users t ON t.id = c.teacher_id"
            + " JOIN users s ON s.id = o.user_id"
            + " WHERE ";

    private final NamedParameterJdbcTemplate jdbc;

    public Totals totals(RevenueFilter filter) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(o.amount), 0) AS revenue, COUNT(*) AS orders"
                + FROM + filter.where(), filter.params(), (rs, i) ->
                new Totals(rs.getBigDecimal("revenue"), rs.getLong("orders")));
    }

    // Ngày theo giờ Việt Nam; ngày không có đơn thì không có trong map
    public Map<LocalDate, Totals> byDay(RevenueFilter filter) {
        Map<LocalDate, Totals> result = new HashMap<>();
        jdbc.query("SELECT " + day("o.paid_at") + " AS day, SUM(o.amount) AS revenue, COUNT(*) AS orders"
                + FROM + filter.where() + " GROUP BY 1", filter.params(), rs -> {
            result.put(rs.getObject("day", LocalDate.class),
                    new Totals(rs.getBigDecimal("revenue"), rs.getLong("orders")));
        });
        return result;
    }

    // ===== Theo khóa: chỉ khóa có đơn trong kỳ, doanh thu cao trước =====

    public List<CourseRow> courses(RevenueFilter filter, int limit, long offset) {
        String sql = "SELECT c.id, c.title, t.id AS teacher_id, t.full_name AS teacher_name,"
                + " COUNT(*) AS orders, SUM(o.amount) AS revenue" + FROM + filter.where()
                + " GROUP BY c.id, c.title, t.id, t.full_name"
                + " ORDER BY revenue DESC, orders DESC, c.id DESC LIMIT :limit OFFSET :offset";
        return jdbc.query(sql, paged(filter, limit, offset), (rs, i) -> new CourseRow(rs.getLong("id"),
                rs.getString("title"), rs.getLong("teacher_id"), rs.getString("teacher_name"),
                rs.getLong("orders"), rs.getBigDecimal("revenue")));
    }

    public long countCourses(RevenueFilter filter) {
        return JdbcRows.count(jdbc, "SELECT COUNT(DISTINCT c.id)" + FROM + filter.where(), filter.params());
    }

    // ===== Theo giảng viên: chỉ người có đơn trong kỳ, doanh thu cao trước =====

    public List<TeacherRow> teachers(RevenueFilter filter, int limit, long offset) {
        String sql = "SELECT t.id, t.full_name, t.email, COUNT(DISTINCT c.id) AS paid_courses,"
                + " COUNT(*) AS orders, SUM(o.amount) AS revenue" + FROM + filter.where()
                + " GROUP BY t.id, t.full_name, t.email"
                + " ORDER BY revenue DESC, orders DESC, t.id LIMIT :limit OFFSET :offset";
        return jdbc.query(sql, paged(filter, limit, offset), (rs, i) -> new TeacherRow(rs.getLong("id"),
                rs.getString("full_name"), rs.getString("email"), rs.getLong("paid_courses"),
                rs.getLong("orders"), rs.getBigDecimal("revenue")));
    }

    public long countTeachers(RevenueFilter filter) {
        return JdbcRows.count(jdbc, "SELECT COUNT(DISTINCT t.id)" + FROM + filter.where(), filter.params());
    }

    // ===== Từng đơn, mới trả trước =====

    public List<OrderRow> orders(RevenueFilter filter, int limit, long offset) {
        String sql = "SELECT o.code, c.id AS course_id, c.title, s.full_name, s.email, o.amount, o.paid_at"
                + FROM + filter.where() + " ORDER BY o.paid_at DESC, o.id DESC LIMIT :limit OFFSET :offset";
        return jdbc.query(sql, paged(filter, limit, offset), (rs, i) -> new OrderRow(rs.getString("code"),
                rs.getLong("course_id"), rs.getString("title"), rs.getString("full_name"), rs.getString("email"),
                rs.getBigDecimal("amount"), JdbcRows.instant(rs, "paid_at")));
    }

    public long countOrders(RevenueFilter filter) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*)" + FROM + filter.where(), filter.params());
    }

    private static MapSqlParameterSource paged(RevenueFilter filter, int limit, long offset) {
        return filter.params().addValue("limit", limit).addValue("offset", offset);
    }

    // ===== Kiểu dữ liệu =====

    public record Totals(BigDecimal revenue, long orders) {
        public static final Totals ZERO = new Totals(BigDecimal.ZERO, 0);
    }

    public record CourseRow(long id, String title, long teacherId, String teacherName, long orders,
                            BigDecimal revenue) {
    }

    public record TeacherRow(long id, String fullName, String email, long paidCourses, long orders,
                             BigDecimal revenue) {
    }

    public record OrderRow(String code, long courseId, String courseTitle, String studentName, String studentEmail,
                           BigDecimal amount, Instant paidAt) {
    }

    // Cột mà từ khóa tìm vào
    public enum KeywordTarget {
        COURSE("LOWER(c.title) LIKE :kw ESCAPE '!'"),
        TEACHER("(LOWER(t.full_name) LIKE :kw ESCAPE '!' OR LOWER(t.email) LIKE :kw ESCAPE '!')"),
        ORDER("(LOWER(o.code) LIKE :kw ESCAPE '!' OR LOWER(s.full_name) LIKE :kw ESCAPE '!'"
                + " OR LOWER(s.email) LIKE :kw ESCAPE '!')");

        private final String condition;

        KeywordTarget(String condition) {
            this.condition = condition;
        }
    }

    /**
     * Bộ lọc đơn PAID; null là không lọc. start, end là nửa mở [start, end); keywordPattern đã là mẫu LIKE.
     */
    public record RevenueFilter(Long teacherId, Long courseId, Instant start, Instant end,
                                KeywordTarget target, String keywordPattern) {

        public static RevenueFilter of(Long teacherId, Long courseId, Instant start, Instant end) {
            return new RevenueFilter(teacherId, courseId, start, end, null, null);
        }

        String where() {
            List<String> conditions = new ArrayList<>();
            conditions.add("o.status = 'PAID'");
            if (teacherId != null) conditions.add("c.teacher_id = :teacherId");
            if (courseId != null) conditions.add("c.id = :courseId");
            if (start != null) conditions.add("o.paid_at >= :start");
            if (end != null) conditions.add("o.paid_at < :end");
            if (keywordPattern != null) conditions.add(target.condition);
            return String.join(" AND ", conditions);
        }

        MapSqlParameterSource params() {
            MapSqlParameterSource params = new MapSqlParameterSource();
            if (teacherId != null) params.addValue("teacherId", teacherId);
            if (courseId != null) params.addValue("courseId", courseId);
            if (start != null) params.addValue("start", JdbcRows.ts(start));
            if (end != null) params.addValue("end", JdbcRows.ts(end));
            if (keywordPattern != null) params.addValue("kw", keywordPattern);
            return params;
        }
    }
}
