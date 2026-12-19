package vn.elearning.backend_elearing.analytics.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static vn.elearning.backend_elearing.analytics.repository.JdbcRows.ENROLLED;
import static vn.elearning.backend_elearing.analytics.repository.JdbcRows.day;

/**
 * Query thống kê toàn hệ thống cho admin.
 */
@Repository
@RequiredArgsConstructor
public class AdminStatisticsQueries {

    // Hoạt động của người dùng: đăng nhập thành công, cập nhật tiến độ bài, nộp bài
    private static final String ACTIVITY = """
            SELECT actor_id AS user_id, created_at AS happened_at FROM audit_logs
            WHERE action = 'LOGIN_SUCCESS' AND actor_id IS NOT NULL AND created_at >= :start AND created_at < :end
            UNION ALL
            SELECT user_id, updated_at FROM lessons_progress WHERE updated_at >= :start AND updated_at < :end
            UNION ALL
            SELECT user_id, submitted_at FROM exercise_submissions WHERE submitted_at >= :start AND submitted_at < :end
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public long countActiveUsers(Instant start, Instant end) {
        return JdbcRows.count(jdbc, "SELECT COUNT(DISTINCT user_id) FROM (" + ACTIVITY + ") a",
                JdbcRows.range(start, end));
    }

    public long countNewUsers(Instant start, Instant end) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*) FROM users WHERE created_at >= :start AND created_at < :end",
                JdbcRows.range(start, end));
    }

    public long countNewEnrollments(Instant start, Instant end) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*) FROM enrollments WHERE status IN " + ENROLLED
                + " AND created_at >= :start AND created_at < :end", JdbcRows.range(start, end));
    }

    public long countCompletedLessons(Instant start, Instant end) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*) FROM lessons_progress WHERE is_completed"
                + " AND completed_at >= :start AND completed_at < :end", JdbcRows.range(start, end));
    }

    public Map<LocalDate, Long> activeUsersByDay(Instant start, Instant end) {
        return JdbcRows.byDay(jdbc, "SELECT " + day("happened_at") + " AS day, COUNT(DISTINCT user_id) AS n FROM ("
                + ACTIVITY + ") a GROUP BY 1", JdbcRows.range(start, end));
    }

    public Map<LocalDate, Long> newUsersByDay(Instant start, Instant end) {
        return JdbcRows.byDay(jdbc, "SELECT " + day("created_at") + " AS day, COUNT(*) AS n FROM users"
                + " WHERE created_at >= :start AND created_at < :end GROUP BY 1", JdbcRows.range(start, end));
    }

    public Map<LocalDate, Long> newEnrollmentsByDay(Instant start, Instant end) {
        return JdbcRows.byDay(jdbc, "SELECT " + day("created_at") + " AS day, COUNT(*) AS n FROM enrollments"
                + " WHERE status IN " + ENROLLED + " AND created_at >= :start AND created_at < :end GROUP BY 1",
                JdbcRows.range(start, end));
    }

    // Danh mục loại COURSE, nhiều ghi danh trước
    public List<CategoryRow> categoryStats() {
        String sql = """
                SELECT cat.id, cat.title,
                       COUNT(DISTINCT c.id) FILTER (WHERE c.course_staus = 'PUBLISHED') AS published_courses,
                       COUNT(e.id) AS enrollments,
                       COUNT(DISTINCT e.user_id) AS students,
                       COUNT(e.id) FILTER (WHERE e.status = 'COMPLETED') AS completed
                FROM categories cat
                LEFT JOIN courses c ON c.category_id = cat.id
                LEFT JOIN enrollments e ON e.course_id = c.id AND e.status IN %s
                WHERE COALESCE(cat.category_type, 'COURSE') = 'COURSE'
                GROUP BY cat.id, cat.title
                ORDER BY enrollments DESC, cat.title, cat.id
                """.formatted(ENROLLED);
        return jdbc.query(sql, (rs, i) -> new CategoryRow(rs.getLong("id"), rs.getString("title"),
                rs.getLong("published_courses"), rs.getLong("enrollments"), rs.getLong("students"),
                rs.getLong("completed")));
    }

    public List<CourseRow> courses(CourseFilter filter, CourseSort sort, int limit, long offset) {
        MapSqlParameterSource params = filter.params().addValue("limit", limit).addValue("offset", offset);
        String sql = """
                WITH stats AS (
                    SELECT course_id, COUNT(*) AS enrollments, COUNT(*) FILTER (WHERE status = 'COMPLETED') AS completed
                    FROM enrollments WHERE status IN %s GROUP BY course_id
                )
                SELECT c.id, c.title, u.full_name AS teacher_name, cat.title AS category_title,
                       c.course_staus, c.created_at,
                       COALESCE(s.enrollments, 0) AS enrollments, COALESCE(s.completed, 0) AS completed,
                       s.completed::numeric * 100 / NULLIF(s.enrollments, 0) AS completion_rate
                FROM courses c
                JOIN users u ON u.id = c.teacher_id
                JOIN categories cat ON cat.id = c.category_id
                LEFT JOIN stats s ON s.course_id = c.id
                WHERE %s
                ORDER BY %s
                LIMIT :limit OFFSET :offset
                """.formatted(ENROLLED, filter.where(), sort.orderBy);
        return jdbc.query(sql, params, (rs, i) -> new CourseRow(rs.getLong("id"), rs.getString("title"),
                rs.getString("teacher_name"), rs.getString("category_title"),
                CourseStaus.valueOf(rs.getString("course_staus")), JdbcRows.instant(rs, "created_at"),
                rs.getLong("enrollments"), rs.getLong("completed")));
    }

    public long countCourses(CourseFilter filter) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*) FROM courses c WHERE " + filter.where(), filter.params());
    }

    // Giảng viên kể cả chưa có khóa, nhiều học viên trước
    public List<TeacherRow> teachers(String keywordPattern, int limit, long offset) {
        MapSqlParameterSource params = teacherParams(keywordPattern).addValue("limit", limit).addValue("offset", offset);
        String sql = """
                SELECT u.id, u.full_name, u.email,
                       COUNT(DISTINCT c.id) AS total_courses,
                       COUNT(DISTINCT c.id) FILTER (WHERE c.course_staus = 'PUBLISHED') AS published_courses,
                       COUNT(DISTINCT e.user_id) AS students,
                       COUNT(e.id) AS enrollments,
                       COUNT(e.id) FILTER (WHERE e.status = 'COMPLETED') AS completed
                FROM users u
                LEFT JOIN courses c ON c.teacher_id = u.id
                LEFT JOIN enrollments e ON e.course_id = c.id AND e.status IN %s
                WHERE %s
                GROUP BY u.id, u.full_name, u.email
                ORDER BY students DESC, u.id
                LIMIT :limit OFFSET :offset
                """.formatted(ENROLLED, teacherWhere(keywordPattern));
        return jdbc.query(sql, params, (rs, i) -> new TeacherRow(rs.getLong("id"), rs.getString("full_name"),
                rs.getString("email"), rs.getLong("total_courses"), rs.getLong("published_courses"),
                rs.getLong("students"), rs.getLong("enrollments"), rs.getLong("completed")));
    }

    public long countTeachers(String keywordPattern) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*) FROM users u WHERE " + teacherWhere(keywordPattern),
                teacherParams(keywordPattern));
    }

    private static String teacherWhere(String keywordPattern) {
        return keywordPattern == null ? "u.role = 'TEACHER'"
                : "u.role = 'TEACHER' AND (LOWER(u.full_name) LIKE :kw ESCAPE '!' OR LOWER(u.email) LIKE :kw ESCAPE '!')";
    }

    private static MapSqlParameterSource teacherParams(String keywordPattern) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        if (keywordPattern != null) {
            params.addValue("kw", keywordPattern);
        }
        return params;
    }

    // ===== Kiểu dữ liệu =====

    public record CategoryRow(long id, String title, long publishedCourses, long enrollments, long students,
                              long completed) {
    }

    public record CourseRow(long id, String title, String teacherName, String categoryTitle, CourseStaus status,
                            Instant createdAt, long enrollments, long completed) {
    }

    public record TeacherRow(long id, String fullName, String email, long totalCourses, long publishedCourses,
                             long students, long enrollments, long completed) {
    }

    // Bộ lọc bảng khóa; null là không lọc, keywordPattern đã là mẫu LIKE
    public record CourseFilter(Long categoryId, CourseStaus status, String keywordPattern) {

        String where() {
            List<String> conditions = new ArrayList<>();
            conditions.add("TRUE");
            if (categoryId != null) {
                conditions.add("c.category_id = :categoryId");
            }
            if (status != null) {
                conditions.add("c.course_staus = :status");
            }
            if (keywordPattern != null) {
                conditions.add("LOWER(c.title) LIKE :kw ESCAPE '!'");
            }
            return String.join(" AND ", conditions);
        }

        MapSqlParameterSource params() {
            MapSqlParameterSource params = new MapSqlParameterSource();
            if (categoryId != null) {
                params.addValue("categoryId", categoryId);
            }
            if (status != null) {
                params.addValue("status", status.name());
            }
            if (keywordPattern != null) {
                params.addValue("kw", keywordPattern);
            }
            return params;
        }
    }

    // Cách sắp xếp bảng khóa, luôn giảm dần
    public enum CourseSort {
        ENROLLMENTS("enrollments", "enrollments DESC, c.created_at DESC, c.id DESC"),
        COMPLETION_RATE("completionRate", "completion_rate DESC NULLS LAST, enrollments DESC, c.id DESC"),
        CREATED_AT("createdAt", "c.created_at DESC, c.id DESC");

        private final String param;
        private final String orderBy;

        CourseSort(String param, String orderBy) {
            this.param = param;
            this.orderBy = orderBy;
        }

        // Tên tham số sort trên API → giá trị; không khớp thì null
        public static CourseSort fromParam(String value) {
            for (CourseSort sort : values()) {
                if (sort.param.equals(value)) {
                    return sort;
                }
            }
            return null;
        }
    }
}
