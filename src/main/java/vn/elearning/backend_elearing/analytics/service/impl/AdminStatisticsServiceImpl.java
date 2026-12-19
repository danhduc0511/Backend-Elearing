package vn.elearning.backend_elearing.analytics.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.analytics.dto.response.AdminCourseStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.AdminStatsOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.AdminStatsTrendResponse;
import vn.elearning.backend_elearing.analytics.dto.response.CategoryStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PeriodMetric;
import vn.elearning.backend_elearing.analytics.dto.response.TeacherStatsResponse;
import vn.elearning.backend_elearing.analytics.repository.AdminStatisticsQueries;
import vn.elearning.backend_elearing.analytics.repository.AdminStatisticsQueries.CourseFilter;
import vn.elearning.backend_elearing.analytics.repository.AdminStatisticsQueries.CourseSort;
import vn.elearning.backend_elearing.analytics.service.AdminStatisticsService;
import vn.elearning.backend_elearing.analytics.support.StatsPeriod;
import vn.elearning.backend_elearing.analytics.support.StatsPaging;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.util.TextUtils;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static vn.elearning.backend_elearing.analytics.support.StatsMath.percent;

@Service
@RequiredArgsConstructor
public class AdminStatisticsServiceImpl implements AdminStatisticsService {

    private final AdminStatisticsQueries queries;
    private final Clock clock;

    // Bốn chỉ số của kỳ này và kỳ trước
    @Override
    @Transactional(readOnly = true)
    public AdminStatsOverviewResponse getOverview(int days) {
        StatsPeriod period = StatsPeriod.of(days, clock);
        return AdminStatsOverviewResponse.builder()
                .days(days)
                .from(period.from())
                .to(period.to())
                .activeUsers(metric(period, queries::countActiveUsers))
                .newUsers(metric(period, queries::countNewUsers))
                .newEnrollments(metric(period, queries::countNewEnrollments))
                .completedLessons(metric(period, queries::countCompletedLessons))
                .build();
    }

    // Đủ mọi ngày của kỳ, ngày không có dữ liệu là 0
    @Override
    @Transactional(readOnly = true)
    public AdminStatsTrendResponse getTrend(int days) {
        StatsPeriod period = StatsPeriod.of(days, clock);
        Map<LocalDate, Long> newUsers = queries.newUsersByDay(period.start(), period.end());
        Map<LocalDate, Long> enrollments = queries.newEnrollmentsByDay(period.start(), period.end());
        Map<LocalDate, Long> active = queries.activeUsersByDay(period.start(), period.end());
        List<AdminStatsTrendResponse.Point> points = period.dates().stream()
                .map(date -> new AdminStatsTrendResponse.Point(date, newUsers.getOrDefault(date, 0L),
                        enrollments.getOrDefault(date, 0L), active.getOrDefault(date, 0L)))
                .toList();
        return new AdminStatsTrendResponse(days, points);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryStatsResponse> getCategories() {
        return queries.categoryStats().stream()
                .map(row -> CategoryStatsResponse.builder()
                        .categoryId(String.valueOf(row.id()))
                        .title(row.title())
                        .publishedCourses(row.publishedCourses())
                        .enrollments(row.enrollments())
                        .students(row.students())
                        .completionRate(percent(row.completed(), row.enrollments()))
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminCourseStatsResponse> getCourses(Long categoryId, CourseStaus status, String keyword,
                                                             String sort, int page, int size) {
        // 1. Kiểm tra sort và phân trang
        CourseSort courseSort = CourseSort.fromParam(sort);
        if (courseSort == null) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        StatsPaging.check(page, size);

        // 2. Đếm tổng rồi lấy trang
        CourseFilter filter = new CourseFilter(categoryId, status, keywordPattern(keyword));
        long total = queries.countCourses(filter);
        List<AdminCourseStatsResponse> content = total == 0 ? List.of()
                : queries.courses(filter, courseSort, size, StatsPaging.offset(page, size)).stream()
                .map(row -> AdminCourseStatsResponse.builder()
                        .courseId(String.valueOf(row.id()))
                        .title(row.title())
                        .teacherName(row.teacherName())
                        .categoryTitle(row.categoryTitle())
                        .status(row.status())
                        .enrollments(row.enrollments())
                        .completionRate(percent(row.completed(), row.enrollments()))
                        .createdAt(row.createdAt())
                        .build())
                .toList();
        return StatsPaging.page(content, page, size, total);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TeacherStatsResponse> getTeachers(String keyword, int page, int size) {
        StatsPaging.check(page, size);
        String pattern = keywordPattern(keyword);
        long total = queries.countTeachers(pattern);
        List<TeacherStatsResponse> content = total == 0 ? List.of()
                : queries.teachers(pattern, size, StatsPaging.offset(page, size)).stream()
                .map(row -> TeacherStatsResponse.builder()
                        .teacherId(String.valueOf(row.id()))
                        .fullName(row.fullName())
                        .email(row.email())
                        .totalCourses(row.totalCourses())
                        .publishedCourses(row.publishedCourses())
                        .students(row.students())
                        .completionRate(percent(row.completed(), row.enrollments()))
                        .build())
                .toList();
        return StatsPaging.page(content, page, size, total);
    }

    private static PeriodMetric metric(StatsPeriod period, BiFunction<Instant, Instant, Long> count) {
        return new PeriodMetric(count.apply(period.start(), period.end()),
                count.apply(period.previousStart(), period.start()));
    }

    // Từ khóa trống thì không lọc
    static String keywordPattern(String keyword) {
        return TextUtils.stripToNull(keyword) == null ? null : TextUtils.likePattern(keyword);
    }
}
