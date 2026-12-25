package vn.elearning.backend_elearing.analytics.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.analytics.dto.response.CourseLessonStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.CourseStudentStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PeriodMetric;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingCourseStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingTrendResponse;
import vn.elearning.backend_elearing.analytics.enums.ProgressStatus;
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries;
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries.CourseRow;
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries.EnrollmentAggregate;
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries.EnrollmentTotals;
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries.StudentFilter;
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries.StudentSort;
import vn.elearning.backend_elearing.analytics.service.TeachingStatisticsService;
import vn.elearning.backend_elearing.analytics.support.StatsPaging;
import vn.elearning.backend_elearing.analytics.support.StatsPeriod;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static vn.elearning.backend_elearing.analytics.support.StatsMath.percent;
import static vn.elearning.backend_elearing.analytics.support.StatsMath.scale;

@Service
@RequiredArgsConstructor
public class TeachingStatisticsServiceImpl implements TeachingStatisticsService {

    private static final Duration NEW_STUDENT_WINDOW = Duration.ofDays(7);
    private static final EnrollmentAggregate NO_ENROLLMENT = new EnrollmentAggregate(0, 0, 0);

    private final TeachingStatisticsQueries queries;
    private final ExerciseAccess access;
    private final Clock clock;

    // Tổng quan mọi khóa của giảng viên
    @Override
    @Transactional(readOnly = true)
    public TeachingOverviewResponse getOverview(Long teacherId, int days) {
        // 1. Kỳ hợp lệ, người gọi là giảng viên
        StatsPeriod period = StatsPeriod.of(days, clock);
        access.requireTeacher(teacherId);

        // 2. Khóa theo trạng thái, đủ mọi trạng thái
        Map<CourseStaus, Long> byStatus = new EnumMap<>(CourseStaus.class);
        for (CourseStaus status : CourseStaus.values()) {
            byStatus.put(status, 0L);
        }
        byStatus.putAll(queries.countCoursesByStatus(teacherId));
        long totalCourses = byStatus.values().stream().mapToLong(Long::longValue).sum();

        // 3. Học viên, ghi danh và bài hoàn thành theo kỳ
        EnrollmentTotals totals = queries.enrollmentTotals(teacherId);
        return TeachingOverviewResponse.builder()
                .days(days)
                .from(period.from())
                .to(period.to())
                .courses(new TeachingOverviewResponse.CourseCounts(totalCourses, byStatus))
                .students(totals.students())
                .completionRate(percent(totals.completed(), totals.enrollments()))
                .newEnrollments(new PeriodMetric(
                        queries.countNewEnrollments(teacherId, null, period.start(), period.end()),
                        queries.countNewEnrollments(teacherId, null, period.previousStart(), period.start())))
                .completedLessons(new PeriodMetric(
                        queries.countCompletedLessons(teacherId, null, period.start(), period.end()),
                        queries.countCompletedLessons(teacherId, null, period.previousStart(), period.start())))
                .pendingGrading(queries.countPendingGrading(teacherId))
                .build();
    }

    // Ghi danh mới và bài hoàn thành theo ngày; courseId null là mọi khóa của mình
    @Override
    @Transactional(readOnly = true)
    public TeachingTrendResponse getTrend(Long teacherId, int days, Long courseId) {
        StatsPeriod period = StatsPeriod.of(days, clock);
        access.requireTeacher(teacherId);
        if (courseId != null) {
            access.findOwnedCourse(courseId, teacherId);
        }

        Map<LocalDate, Long> enrollments = queries.newEnrollmentsByDay(teacherId, courseId, period.start(), period.end());
        Map<LocalDate, Long> lessons = queries.completedLessonsByDay(teacherId, courseId, period.start(), period.end());
        List<TeachingTrendResponse.Point> points = period.dates().stream()
                .map(date -> new TeachingTrendResponse.Point(date, enrollments.getOrDefault(date, 0L),
                        lessons.getOrDefault(date, 0L)))
                .toList();
        return new TeachingTrendResponse(days, courseId == null ? null : String.valueOf(courseId), points);
    }

    // Bảng khóa của mình, khóa mới tạo trước
    @Override
    @Transactional(readOnly = true)
    public PageResponse<TeachingCourseStatsResponse> getCourses(Long teacherId, int page, int size) {
        // 1. Phân trang, quyền giảng viên
        StatsPaging.check(page, size);
        access.requireTeacher(teacherId);

        // 2. Trang khóa
        long total = queries.countCourses(teacherId);
        List<CourseRow> courses = total == 0 ? List.of()
                : queries.courses(teacherId, size, StatsPaging.offset(page, size));
        if (courses.isEmpty()) {
            return StatsPaging.page(List.of(), page, size, total);
        }

        // 3. Số liệu của cả trang, mỗi loại một query
        List<Long> ids = courses.stream().map(CourseRow::id).toList();
        Map<Long, Long> lessonCounts = queries.lessonCounts(ids);
        Map<Long, EnrollmentAggregate> enrollments = queries.enrollmentAggregates(ids,
                clock.instant().minus(NEW_STUDENT_WINDOW));
        Map<Long, Long> completedSums = queries.completedLessonSums(ids);
        Map<Long, BigDecimal> scores = queries.avgScores(ids);

        List<TeachingCourseStatsResponse> content = courses.stream().map(course -> {
            long lessons = lessonCounts.getOrDefault(course.id(), 0L);
            EnrollmentAggregate agg = enrollments.getOrDefault(course.id(), NO_ENROLLMENT);
            return TeachingCourseStatsResponse.builder()
                    .courseId(String.valueOf(course.id()))
                    .title(course.title())
                    .status(course.status())
                    .totalLessons(lessons)
                    .students(agg.students())
                    .newStudents7d(agg.newStudents())
                    // Trung bình tiến độ = tổng bài đã xong / (số học viên × số bài)
                    .avgProgress(percent(completedSums.getOrDefault(course.id(), 0L), agg.students() * lessons))
                    .completedStudents(agg.completed())
                    .avgScore(scale(scores.get(course.id())))
                    .build();
        }).toList();
        return StatsPaging.page(content, page, size, total);
    }

    // Học viên của một khóa của mình
    @Override
    @Transactional(readOnly = true)
    public PageResponse<CourseStudentStatsResponse> getStudents(Long teacherId, Long courseId, String keyword,
                                                                ProgressStatus progress, String sort,
                                                                String direction, int page, int size) {
        // 1. Kiểm tra tham số, quyền chủ khóa
        StudentSort studentSort = StudentSort.fromParam(sort);
        if (studentSort == null || !("asc".equalsIgnoreCase(direction) || "desc".equalsIgnoreCase(direction))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        StatsPaging.check(page, size);
        access.requireTeacher(teacherId);
        access.findOwnedCourse(courseId, teacherId);

        // 2. Đếm tổng rồi lấy trang
        StudentFilter filter = new StudentFilter(AdminStatisticsServiceImpl.keywordPattern(keyword), progress);
        long total = queries.countStudents(courseId, filter);
        List<CourseStudentStatsResponse> content = total == 0 ? List.of()
                : queries.students(courseId, filter, studentSort, "asc".equalsIgnoreCase(direction),
                        size, StatsPaging.offset(page, size)).stream()
                .map(row -> CourseStudentStatsResponse.builder()
                        .studentId(String.valueOf(row.id()))
                        .fullName(row.fullName())
                        .email(row.email())
                        .enrolledAt(row.enrolledAt())
                        .completedLessons(row.completedLessons())
                        .totalLessons(row.totalLessons())
                        .progress(scale(row.progress()))
                        .progressStatus(row.progressStatus())
                        .lastActivityAt(row.lastActivityAt())
                        .attempts(row.attempts())
                        .avgScore(scale(row.avgScore()))
                        .lastRemindedAt(row.lastRemindedAt())
                        .build())
                .toList();
        return StatsPaging.page(content, page, size, total);
    }

    // Tỉ lệ học viên hoàn thành từng bài của một khóa của mình
    @Override
    @Transactional(readOnly = true)
    public CourseLessonStatsResponse getLessons(Long teacherId, Long courseId) {
        access.requireTeacher(teacherId);
        access.findOwnedCourse(courseId, teacherId);

        long students = queries.countEnrolled(courseId);
        List<CourseLessonStatsResponse.LessonRow> lessons = queries.lessons(courseId).stream()
                .map(row -> CourseLessonStatsResponse.LessonRow.builder()
                        .lessonId(String.valueOf(row.id()))
                        .lessonName(row.lessonName())
                        .chapterId(String.valueOf(row.chapterId()))
                        .chapterName(row.chapterName())
                        .lessonType(row.lessonType())
                        .completedStudents(row.completedStudents())
                        .completionRate(percent(row.completedStudents(), students))
                        .build())
                .toList();
        return new CourseLessonStatsResponse(String.valueOf(courseId), students, lessons);
    }
}
