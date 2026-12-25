package vn.elearning.backend_elearing.analytics.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.elearning.backend_elearing.analytics.enums.ProgressStatus;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.LessonType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static vn.elearning.backend_elearing.analytics.repository.JdbcRows.ENROLLED;
import static vn.elearning.backend_elearing.analytics.repository.JdbcRows.day;

/**
 * Query thống kê trên các khóa của một giảng viên. Tiến độ, bài hoàn thành và điểm chỉ tính học viên đang ghi danh.
 */
@Repository
@RequiredArgsConstructor
public class TeachingStatisticsQueries {

    // Điểm thang 10 của lượt đã chấm
    private static final String GRADED = "s.status = 'COMPLETED' AND s.grading_status = 'GRADED'";
    private static final String SCORE = "s.score * 10 / NULLIF(s.max_score, 0)";

    private final NamedParameterJdbcTemplate jdbc;

    // ===== Tổng quan =====

    public Map<CourseStaus, Long> countCoursesByStatus(Long teacherId) {
        Map<CourseStaus, Long> result = new EnumMap<>(CourseStaus.class);
        jdbc.query("SELECT course_staus, COUNT(*) AS n FROM courses WHERE teacher_id = :teacherId GROUP BY course_staus",
                new MapSqlParameterSource("teacherId", teacherId),
                rs -> {
                    result.put(CourseStaus.valueOf(rs.getString("course_staus")), rs.getLong("n"));
                });
        return result;
    }

    public EnrollmentTotals enrollmentTotals(Long teacherId) {
        String sql = """
                SELECT COUNT(DISTINCT e.user_id) AS students, COUNT(*) AS enrollments,
                       COUNT(*) FILTER (WHERE e.status = 'COMPLETED') AS completed
                FROM enrollments e JOIN courses c ON c.id = e.course_id
                WHERE c.teacher_id = :teacherId AND e.status IN %s
                """.formatted(ENROLLED);
        return jdbc.queryForObject(sql, new MapSqlParameterSource("teacherId", teacherId), (rs, i) ->
                new EnrollmentTotals(rs.getLong("students"), rs.getLong("enrollments"), rs.getLong("completed")));
    }

    public long countNewEnrollments(Long teacherId, Long courseId, Instant start, Instant end) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*) " + newEnrollmentsFrom(courseId),
                scope(teacherId, courseId, start, end));
    }

    public long countCompletedLessons(Long teacherId, Long courseId, Instant start, Instant end) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*) " + completedLessonsFrom(courseId),
                scope(teacherId, courseId, start, end));
    }

    // Lượt đã nộp còn chờ chấm hoặc chấm lỗi
    public long countPendingGrading(Long teacherId) {
        String sql = """
                SELECT COUNT(*) FROM exercise_submissions s
                JOIN exercises x ON x.id = s.exercise_id
                JOIN lessons l ON l.id = x.lesson_id
                JOIN chapters ch ON ch.id = l.chapter_id
                JOIN courses c ON c.id = ch.course_id
                WHERE c.teacher_id = :teacherId AND s.status = 'COMPLETED' AND s.grading_status IN ('PENDING', 'FAILED')
                """;
        return JdbcRows.count(jdbc, sql, new MapSqlParameterSource("teacherId", teacherId));
    }

    // ===== Theo ngày =====

    public Map<LocalDate, Long> newEnrollmentsByDay(Long teacherId, Long courseId, Instant start, Instant end) {
        return JdbcRows.byDay(jdbc, "SELECT " + day("e.created_at") + " AS day, COUNT(*) AS n "
                + newEnrollmentsFrom(courseId) + " GROUP BY 1", scope(teacherId, courseId, start, end));
    }

    public Map<LocalDate, Long> completedLessonsByDay(Long teacherId, Long courseId, Instant start, Instant end) {
        return JdbcRows.byDay(jdbc, "SELECT " + day("lp.completed_at") + " AS day, COUNT(*) AS n "
                + completedLessonsFrom(courseId) + " GROUP BY 1", scope(teacherId, courseId, start, end));
    }

    // ===== Bảng khóa =====

    public List<CourseRow> courses(Long teacherId, int limit, long offset) {
        String sql = """
                SELECT id, title, course_staus FROM courses WHERE teacher_id = :teacherId
                ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset
                """;
        MapSqlParameterSource params = new MapSqlParameterSource("teacherId", teacherId)
                .addValue("limit", limit).addValue("offset", offset);
        return jdbc.query(sql, params, (rs, i) -> new CourseRow(rs.getLong("id"), rs.getString("title"),
                CourseStaus.valueOf(rs.getString("course_staus"))));
    }

    public long countCourses(Long teacherId) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*) FROM courses WHERE teacher_id = :teacherId",
                new MapSqlParameterSource("teacherId", teacherId));
    }

    // Số bài của từng khóa
    public Map<Long, Long> lessonCounts(Collection<Long> courseIds) {
        return longs("""
                SELECT ch.course_id AS course_id, COUNT(l.id) AS n
                FROM chapters ch JOIN lessons l ON l.chapter_id = ch.id
                WHERE ch.course_id IN (:ids) GROUP BY ch.course_id
                """, courseIds);
    }

    // Học viên, mới từ mốc newSince, đã hoàn thành của từng khóa
    public Map<Long, EnrollmentAggregate> enrollmentAggregates(Collection<Long> courseIds, Instant newSince) {
        String sql = """
                SELECT course_id, COUNT(*) AS students,
                       COUNT(*) FILTER (WHERE created_at >= :newSince) AS new_students,
                       COUNT(*) FILTER (WHERE status = 'COMPLETED') AS completed
                FROM enrollments WHERE course_id IN (:ids) AND status IN %s GROUP BY course_id
                """.formatted(ENROLLED);
        Map<Long, EnrollmentAggregate> result = new HashMap<>();
        jdbc.query(sql, new MapSqlParameterSource("ids", courseIds).addValue("newSince", JdbcRows.ts(newSince)), rs -> {
            result.put(rs.getLong("course_id"), new EnrollmentAggregate(rs.getLong("students"),
                    rs.getLong("new_students"), rs.getLong("completed")));
        });
        return result;
    }

    // Tổng số (học viên, bài) đã hoàn thành của từng khóa, không đếm trùng
    public Map<Long, Long> completedLessonSums(Collection<Long> courseIds) {
        return longs("""
                SELECT d.course_id, COUNT(*) AS n FROM (
                    SELECT DISTINCT ch.course_id, lp.user_id, lp.lesson_id
                    FROM lessons_progress lp
                    JOIN lessons l ON l.id = lp.lesson_id
                    JOIN chapters ch ON ch.id = l.chapter_id
                    JOIN enrollments e ON e.course_id = ch.course_id AND e.user_id = lp.user_id AND e.status IN %s
                    WHERE lp.is_completed AND ch.course_id IN (:ids)
                ) d GROUP BY d.course_id
                """.formatted(ENROLLED), courseIds);
    }

    // Điểm trung bình thang 10 của từng khóa
    public Map<Long, BigDecimal> avgScores(Collection<Long> courseIds) {
        String sql = """
                SELECT ch.course_id, AVG(%s) AS avg_score
                FROM exercise_submissions s
                JOIN exercises x ON x.id = s.exercise_id
                JOIN lessons l ON l.id = x.lesson_id
                JOIN chapters ch ON ch.id = l.chapter_id
                JOIN enrollments e ON e.course_id = ch.course_id AND e.user_id = s.user_id AND e.status IN %s
                WHERE %s AND ch.course_id IN (:ids)
                GROUP BY ch.course_id
                """.formatted(SCORE, ENROLLED, GRADED);
        Map<Long, BigDecimal> result = new HashMap<>();
        jdbc.query(sql, new MapSqlParameterSource("ids", courseIds), rs -> {
            result.put(rs.getLong("course_id"), rs.getBigDecimal("avg_score"));
        });
        return result;
    }

    // ===== Học viên của một khóa =====

    public List<StudentRow> students(Long courseId, StudentFilter filter, StudentSort sort, boolean ascending,
                                     int limit, long offset) {
        String sql = studentsCte(filter) + """
                SELECT * FROM student_rows WHERE %s
                ORDER BY %s %s NULLS LAST, id
                LIMIT :limit OFFSET :offset
                """.formatted(filter.where(), sort.column, ascending ? "ASC" : "DESC");
        MapSqlParameterSource params = filter.params(courseId).addValue("limit", limit).addValue("offset", offset);
        return jdbc.query(sql, params, (rs, i) -> new StudentRow(rs.getLong("id"), rs.getString("full_name"),
                rs.getString("email"), JdbcRows.instant(rs, "enrolled_at"), rs.getLong("completed"),
                rs.getLong("total"), rs.getBigDecimal("progress"), ProgressStatus.valueOf(rs.getString("progress_status")),
                JdbcRows.instant(rs, "last_activity"), rs.getLong("attempts"), rs.getBigDecimal("avg_score"),
                JdbcRows.instant(rs, "last_reminded_at")));
    }

    public long countStudents(Long courseId, StudentFilter filter) {
        return JdbcRows.count(jdbc, studentsCte(filter) + "SELECT COUNT(*) FROM student_rows WHERE " + filter.where(),
                filter.params(courseId));
    }

    // ===== Bài học của một khóa =====

    public long countEnrolled(Long courseId) {
        return JdbcRows.count(jdbc, "SELECT COUNT(*) FROM enrollments WHERE course_id = :courseId AND status IN "
                + ENROLLED, new MapSqlParameterSource("courseId", courseId));
    }

    // Bài theo thứ tự chương rồi bài, kèm số học viên đang ghi danh đã hoàn thành
    public List<LessonRow> lessons(Long courseId) {
        String sql = """
                SELECT l.id, l.lesson_name, ch.id AS chapter_id, ch.chapter_name, l.lesson_type,
                       COUNT(DISTINCT e.user_id) AS completed_students
                FROM chapters ch
                JOIN lessons l ON l.chapter_id = ch.id
                LEFT JOIN lessons_progress lp ON lp.lesson_id = l.id AND lp.is_completed
                LEFT JOIN enrollments e ON e.user_id = lp.user_id AND e.course_id = ch.course_id AND e.status IN %s
                WHERE ch.course_id = :courseId
                GROUP BY l.id, l.lesson_name, ch.id, ch.chapter_name, l.lesson_type, ch.order_index, l.order_index
                ORDER BY ch.order_index, ch.id, l.order_index, l.id
                """.formatted(ENROLLED);
        return jdbc.query(sql, new MapSqlParameterSource("courseId", courseId), (rs, i) -> new LessonRow(
                rs.getLong("id"), rs.getString("lesson_name"), rs.getLong("chapter_id"), rs.getString("chapter_name"),
                LessonType.valueOf(rs.getString("lesson_type")), rs.getLong("completed_students")));
    }

    // ===== Phần SQL dùng chung =====

    private static String newEnrollmentsFrom(Long courseId) {
        return """
                FROM enrollments e JOIN courses c ON c.id = e.course_id
                WHERE c.teacher_id = :teacherId %s AND e.status IN %s
                  AND e.created_at >= :start AND e.created_at < :end
                """.formatted(courseId == null ? "" : "AND c.id = :courseId", ENROLLED);
    }

    private static String completedLessonsFrom(Long courseId) {
        return """
                FROM lessons_progress lp
                JOIN lessons l ON l.id = lp.lesson_id
                JOIN chapters ch ON ch.id = l.chapter_id
                JOIN courses c ON c.id = ch.course_id
                JOIN enrollments e ON e.course_id = c.id AND e.user_id = lp.user_id AND e.status IN %s
                WHERE c.teacher_id = :teacherId %s AND lp.is_completed
                  AND lp.completed_at >= :start AND lp.completed_at < :end
                """.formatted(ENROLLED, courseId == null ? "" : "AND c.id = :courseId");
    }

    private static MapSqlParameterSource scope(Long teacherId, Long courseId, Instant start, Instant end) {
        MapSqlParameterSource params = JdbcRows.range(start, end).addValue("teacherId", teacherId);
        if (courseId != null) {
            params.addValue("courseId", courseId);
        }
        return params;
    }

    // Mỗi dòng là một học viên đang ghi danh của khóa :courseId
    private static String studentsCte(StudentFilter filter) {
        return """
                WITH total AS (
                    SELECT COUNT(l.id) AS n FROM lessons l JOIN chapters ch ON ch.id = l.chapter_id
                    WHERE ch.course_id = :courseId
                ),
                done AS (
                    SELECT lp.user_id, COUNT(DISTINCT lp.lesson_id) FILTER (WHERE lp.is_completed) AS completed,
                           MAX(lp.updated_at) AS last_progress
                    FROM lessons_progress lp
                    JOIN lessons l ON l.id = lp.lesson_id
                    JOIN chapters ch ON ch.id = l.chapter_id
                    WHERE ch.course_id = :courseId
                    GROUP BY lp.user_id
                ),
                subs AS (
                    SELECT s.user_id, MAX(s.submitted_at) AS last_submit,
                           COUNT(*) FILTER (WHERE %1$s) AS attempts,
                           AVG(%2$s) FILTER (WHERE %1$s) AS avg_score
                    FROM exercise_submissions s
                    JOIN exercises x ON x.id = s.exercise_id
                    JOIN lessons l ON l.id = x.lesson_id
                    JOIN chapters ch ON ch.id = l.chapter_id
                    WHERE ch.course_id = :courseId
                    GROUP BY s.user_id
                ),
                student_rows AS (
                    SELECT u.id, u.full_name, u.email, e.created_at AS enrolled_at,
                           COALESCE(d.completed, 0) AS completed, t.n AS total,
                           CASE WHEN t.n > 0 THEN COALESCE(d.completed, 0)::numeric * 100 / t.n ELSE 0 END AS progress,
                           CASE WHEN e.status = 'COMPLETED' THEN 'COMPLETED'
                                WHEN COALESCE(d.completed, 0) = 0 THEN 'NOT_STARTED'
                                ELSE 'IN_PROGRESS' END AS progress_status,
                           GREATEST(d.last_progress, sb.last_submit) AS last_activity,
                           COALESCE(sb.attempts, 0) AS attempts, sb.avg_score, e.last_reminded_at
                    FROM enrollments e
                    JOIN users u ON u.id = e.user_id
                    CROSS JOIN total t
                    LEFT JOIN done d ON d.user_id = e.user_id
                    LEFT JOIN subs sb ON sb.user_id = e.user_id
                    WHERE e.course_id = :courseId AND e.status IN %3$s %4$s
                )
                """.formatted(GRADED, SCORE, ENROLLED, filter.keywordPattern() == null ? ""
                : "AND (LOWER(u.full_name) LIKE :kw ESCAPE '!' OR LOWER(u.email) LIKE :kw ESCAPE '!')");
    }

    private Map<Long, Long> longs(String sql, Collection<Long> courseIds) {
        Map<Long, Long> result = new HashMap<>();
        jdbc.query(sql, new MapSqlParameterSource("ids", courseIds), rs -> {
            result.put(rs.getLong("course_id"), rs.getLong("n"));
        });
        return result;
    }

    // ===== Kiểu dữ liệu =====

    public record EnrollmentTotals(long students, long enrollments, long completed) {
    }

    public record CourseRow(long id, String title, CourseStaus status) {
    }

    public record EnrollmentAggregate(long students, long newStudents, long completed) {
    }

    public record StudentRow(long id, String fullName, String email, Instant enrolledAt, long completedLessons,
                             long totalLessons, BigDecimal progress, ProgressStatus progressStatus,
                             Instant lastActivityAt, long attempts, BigDecimal avgScore, Instant lastRemindedAt) {
    }

    public record LessonRow(long id, String lessonName, long chapterId, String chapterName, LessonType lessonType,
                            long completedStudents) {
    }

    // Bộ lọc học viên; null là không lọc, keywordPattern đã là mẫu LIKE
    public record StudentFilter(String keywordPattern, ProgressStatus progress) {

        String where() {
            return progress == null ? "TRUE" : "progress_status = :progress";
        }

        MapSqlParameterSource params(Long courseId) {
            MapSqlParameterSource params = new MapSqlParameterSource("courseId", courseId);
            if (keywordPattern != null) {
                params.addValue("kw", keywordPattern);
            }
            if (progress != null) {
                params.addValue("progress", progress.name());
            }
            return params;
        }
    }

    // Cột sắp xếp danh sách học viên
    public enum StudentSort {
        ENROLLED_AT("enrolledAt", "enrolled_at"),
        PROGRESS("progress", "progress"),
        LAST_ACTIVITY_AT("lastActivityAt", "last_activity");

        private final String param;
        private final String column;

        StudentSort(String param, String column) {
            this.param = param;
            this.column = column;
        }

        // Tên tham số sort trên API → giá trị; không khớp thì null
        public static StudentSort fromParam(String value) {
            for (StudentSort sort : values()) {
                if (sort.param.equals(value)) {
                    return sort;
                }
            }
            return null;
        }
    }
}
