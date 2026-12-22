package vn.elearning.backend_elearing.analytics.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.analytics.dto.response.CourseRevenueResponse;
import vn.elearning.backend_elearing.analytics.dto.response.MoneyMetric;
import vn.elearning.backend_elearing.analytics.dto.response.PaidOrderResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PeriodMetric;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueTrendResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeacherRevenueResponse;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries.KeywordTarget;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries.RevenueFilter;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries.Totals;
import vn.elearning.backend_elearing.analytics.service.RevenueStatisticsService;
import vn.elearning.backend_elearing.analytics.support.StatsPaging;
import vn.elearning.backend_elearing.analytics.support.StatsPeriod;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RevenueStatisticsServiceImpl implements RevenueStatisticsService {

    private final RevenueQueries queries;
    private final ExerciseAccess access;
    private final Clock clock;

    // ===== Admin: toàn hệ thống =====

    @Override
    @Transactional(readOnly = true)
    public RevenueOverviewResponse getOverview(int days) {
        return overview(StatsPeriod.of(days, clock), null);
    }

    @Override
    @Transactional(readOnly = true)
    public RevenueTrendResponse getTrend(int days) {
        return trend(StatsPeriod.of(days, clock), null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CourseRevenueResponse> getCourses(int days, String keyword, Long teacherId, int page, int size) {
        return courses(filter(days, teacherId, null, KeywordTarget.COURSE, keyword), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TeacherRevenueResponse> getTeachers(int days, String keyword, int page, int size) {
        StatsPaging.check(page, size);
        RevenueFilter filter = filter(days, null, null, KeywordTarget.TEACHER, keyword);
        long total = queries.countTeachers(filter);
        List<TeacherRevenueResponse> content = total == 0 ? List.of()
                : queries.teachers(filter, size, StatsPaging.offset(page, size)).stream()
                .map(row -> new TeacherRevenueResponse(String.valueOf(row.id()), row.fullName(), row.email(),
                        row.paidCourses(), row.orders(), vnd(row.revenue())))
                .toList();
        return StatsPaging.page(content, page, size, total);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PaidOrderResponse> getOrders(int days, String keyword, Long courseId, int page, int size) {
        return orders(filter(days, null, courseId, KeywordTarget.ORDER, keyword), page, size);
    }

    // ===== Giảng viên: chỉ khóa của mình =====

    @Override
    @Transactional(readOnly = true)
    public RevenueOverviewResponse teachingOverview(Long teacherId, int days) {
        StatsPeriod period = StatsPeriod.of(days, clock);
        checkOwner(teacherId, null);
        return overview(period, teacherId);
    }

    @Override
    @Transactional(readOnly = true)
    public RevenueTrendResponse teachingTrend(Long teacherId, int days, Long courseId) {
        StatsPeriod period = StatsPeriod.of(days, clock);
        checkOwner(teacherId, courseId);
        return trend(period, teacherId, courseId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CourseRevenueResponse> teachingCourses(Long teacherId, int days, int page, int size) {
        checkOwner(teacherId, null);
        return courses(filter(days, teacherId, null, null, null), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PaidOrderResponse> teachingOrders(Long teacherId, int days, Long courseId, int page, int size) {
        checkOwner(teacherId, courseId);
        return orders(filter(days, teacherId, courseId, null, null), page, size);
    }

    // ===== Dùng chung =====

    // Người gọi là giảng viên; có courseId thì phải là khóa của mình (không thì 404)
    private void checkOwner(Long teacherId, Long courseId) {
        access.requireTeacher(teacherId);
        if (courseId != null) {
            access.findOwnedCourse(courseId, teacherId);
        }
    }

    private RevenueFilter filter(int days, Long teacherId, Long courseId, KeywordTarget target, String keyword) {
        StatsPeriod period = StatsPeriod.of(days, clock);
        return new RevenueFilter(teacherId, courseId, period.start(), period.end(), target,
                AdminStatisticsServiceImpl.keywordPattern(keyword));
    }

    private RevenueOverviewResponse overview(StatsPeriod period, Long teacherId) {
        Totals current = queries.totals(RevenueFilter.of(teacherId, null, period.start(), period.end()));
        Totals previous = queries.totals(RevenueFilter.of(teacherId, null, period.previousStart(), period.start()));
        Totals all = queries.totals(RevenueFilter.of(teacherId, null, null, null));
        return new RevenueOverviewResponse(period.days(), period.from(), period.to(),
                new MoneyMetric(vnd(current.revenue()), vnd(previous.revenue())),
                new PeriodMetric(current.orders(), previous.orders()),
                vnd(all.revenue()), all.orders());
    }

    // Đủ mọi ngày của kỳ, ngày không có đơn là 0
    private RevenueTrendResponse trend(StatsPeriod period, Long teacherId, Long courseId) {
        Map<LocalDate, Totals> byDay = queries.byDay(
                RevenueFilter.of(teacherId, courseId, period.start(), period.end()));
        List<RevenueTrendResponse.Point> points = period.dates().stream().map(date -> {
            Totals totals = byDay.getOrDefault(date, Totals.ZERO);
            return new RevenueTrendResponse.Point(date, vnd(totals.revenue()), totals.orders());
        }).toList();
        return new RevenueTrendResponse(period.days(), courseId == null ? null : String.valueOf(courseId), points);
    }

    private PageResponse<CourseRevenueResponse> courses(RevenueFilter filter, int page, int size) {
        StatsPaging.check(page, size);
        long total = queries.countCourses(filter);
        List<CourseRevenueResponse> content = total == 0 ? List.of()
                : queries.courses(filter, size, StatsPaging.offset(page, size)).stream()
                .map(row -> new CourseRevenueResponse(String.valueOf(row.id()), row.title(),
                        String.valueOf(row.teacherId()), row.teacherName(), row.orders(), vnd(row.revenue())))
                .toList();
        return StatsPaging.page(content, page, size, total);
    }

    private PageResponse<PaidOrderResponse> orders(RevenueFilter filter, int page, int size) {
        StatsPaging.check(page, size);
        long total = queries.countOrders(filter);
        List<PaidOrderResponse> content = total == 0 ? List.of()
                : queries.orders(filter, size, StatsPaging.offset(page, size)).stream()
                .map(row -> new PaidOrderResponse(row.code(), String.valueOf(row.courseId()), row.courseTitle(),
                        row.studentName(), row.studentEmail(), vnd(row.amount()), row.paidAt()))
                .toList();
        return StatsPaging.page(content, page, size, total);
    }

    // Số tiền đơn luôn là số nguyên VND; bỏ phần .00 của cột numeric(12,2)
    private static BigDecimal vnd(BigDecimal value) {
        return value.setScale(0, RoundingMode.HALF_UP);
    }
}
