package vn.elearning.backend_elearing.analytics.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.analytics.dto.response.MoneyMetric;
import vn.elearning.backend_elearing.analytics.dto.response.PaidOrderResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PeriodMetric;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueTrendResponse;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries.CourseRow;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries.KeywordTarget;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries.OrderRow;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries.RevenueFilter;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries.TeacherRow;
import vn.elearning.backend_elearing.analytics.repository.RevenueQueries.Totals;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RevenueStatisticsServiceImplTest {

    private static final long TEACHER_ID = 42L;
    private static final long COURSE_ID = 85L;
    // 10:00 ngày 19/12/2026 giờ Việt Nam; kỳ 7 ngày: 13/12 → 19/12, kỳ trước 06/12 → 12/12
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-19T03:00:00Z"), ZoneOffset.UTC);
    private static final Instant START = Instant.parse("2026-12-12T17:00:00Z");
    private static final Instant END = Instant.parse("2026-12-19T17:00:00Z");
    private static final Instant PREVIOUS_START = Instant.parse("2026-12-05T17:00:00Z");

    private RevenueQueries queries;
    private ExerciseAccess access;
    private RevenueStatisticsServiceImpl service;

    @BeforeEach
    void setUp() {
        queries = mock(RevenueQueries.class);
        access = mock(ExerciseAccess.class);
        service = new RevenueStatisticsServiceImpl(queries, access, CLOCK);
    }

    private static Totals totals(String revenue, long orders) {
        return new Totals(new BigDecimal(revenue), orders);
    }

    @Test
    void overviewComparesPeriodsInVietnamTimeAndSumsAllTime() {
        when(queries.totals(RevenueFilter.of(null, null, START, END))).thenReturn(totals("998000.00", 2));
        when(queries.totals(RevenueFilter.of(null, null, PREVIOUS_START, START))).thenReturn(totals("0", 0));
        when(queries.totals(RevenueFilter.of(null, null, null, null))).thenReturn(totals("1597000.00", 3));

        RevenueOverviewResponse response = service.getOverview(7);

        assertEquals(LocalDate.of(2026, 12, 13), response.from());
        assertEquals(LocalDate.of(2026, 12, 19), response.to());
        assertEquals(new MoneyMetric(new BigDecimal("998000"), new BigDecimal("0")), response.revenue());
        assertEquals(new PeriodMetric(2, 0), response.orders());
        assertEquals(new BigDecimal("1597000"), response.totalRevenue());
        assertEquals(3, response.totalOrders());
        verifyNoInteractions(access);
    }

    @Test
    void trendHasEveryDayOldestFirstAndZeroForEmptyDays() {
        when(queries.byDay(RevenueFilter.of(null, null, START, END)))
                .thenReturn(Map.of(LocalDate.of(2026, 12, 15), totals("499000.00", 1)));

        RevenueTrendResponse response = service.getTrend(7);

        assertEquals(7, response.points().size());
        assertEquals(LocalDate.of(2026, 12, 13), response.points().getFirst().date());
        assertEquals(new RevenueTrendResponse.Point(LocalDate.of(2026, 12, 15), new BigDecimal("499000"), 1),
                response.points().get(2));
        assertEquals(new BigDecimal("0"), response.points().getLast().revenue());
        assertNull(response.courseId());
    }

    @Test
    void teachingEndpointsAlwaysScopeToTheCaller() {
        when(queries.totals(any())).thenReturn(Totals.ZERO);
        when(queries.byDay(any())).thenReturn(Map.of());

        service.teachingOverview(TEACHER_ID, 7);
        service.teachingTrend(TEACHER_ID, 7, COURSE_ID);
        service.teachingCourses(TEACHER_ID, 7, 1, 10);
        service.teachingOrders(TEACHER_ID, 7, COURSE_ID, 1, 10);

        ArgumentCaptor<RevenueFilter> filters = ArgumentCaptor.forClass(RevenueFilter.class);
        verify(queries, times(3)).totals(filters.capture());
        verify(queries).byDay(filters.capture());
        verify(queries).countCourses(filters.capture());
        verify(queries).countOrders(filters.capture());
        assertTrue(filters.getAllValues().stream().allMatch(filter -> filter.teacherId() == TEACHER_ID));
        verify(access, times(4)).requireTeacher(TEACHER_ID);
        verify(access, times(2)).findOwnedCourse(COURSE_ID, TEACHER_ID);
    }

    @Test
    void foreignCourseIsNotFoundBeforeQuerying() {
        doThrow(new AppException(ErrorCode.COURSE_NOT_FOUND)).when(access).findOwnedCourse(COURSE_ID, TEACHER_ID);

        assertError(ErrorCode.COURSE_NOT_FOUND, () -> service.teachingTrend(TEACHER_ID, 7, COURSE_ID));
        assertError(ErrorCode.COURSE_NOT_FOUND, () -> service.teachingOrders(TEACHER_ID, 7, COURSE_ID, 1, 10));
        verifyNoInteractions(queries);
    }

    @Test
    void nonTeacherIsForbidden() {
        doThrow(new AppException(ErrorCode.FORBIDDEN)).when(access).requireTeacher(TEACHER_ID);

        assertError(ErrorCode.FORBIDDEN, () -> service.teachingOverview(TEACHER_ID, 7));
        assertError(ErrorCode.FORBIDDEN, () -> service.teachingCourses(TEACHER_ID, 7, 1, 10));
        verifyNoInteractions(queries);
    }

    @Test
    void invalidDaysOrPagingIsRejectedBeforeQuerying() {
        assertError(ErrorCode.INVALID_REQUEST, () -> service.getOverview(14));
        assertError(ErrorCode.INVALID_REQUEST, () -> service.getTrend(0));
        assertError(ErrorCode.INVALID_REQUEST, () -> service.getCourses(7, null, null, 0, 10));
        assertError(ErrorCode.INVALID_REQUEST, () -> service.getTeachers(7, null, 1, 51));
        assertError(ErrorCode.INVALID_REQUEST, () -> service.getOrders(365, null, null, 1, 10));
        verifyNoInteractions(queries);
    }

    @Test
    void keywordSearchesTheRightColumnsAndBlankMeansNoFilter() {
        service.getCourses(7, " Java ", 13L, 1, 10);
        service.getTeachers(7, "lan", 1, 10);
        service.getOrders(7, "  ", null, 1, 10);

        ArgumentCaptor<RevenueFilter> filters = ArgumentCaptor.forClass(RevenueFilter.class);
        verify(queries).countCourses(filters.capture());
        verify(queries).countTeachers(filters.capture());
        verify(queries).countOrders(filters.capture());
        assertEquals(new RevenueFilter(13L, null, START, END, KeywordTarget.COURSE, "%java%"),
                filters.getAllValues().get(0));
        assertEquals(KeywordTarget.TEACHER, filters.getAllValues().get(1).target());
        assertNull(filters.getAllValues().get(2).keywordPattern());
    }

    @Test
    void tablesMapRowsAndSkipPageQueryWhenEmpty() {
        when(queries.countCourses(any())).thenReturn(11L);
        when(queries.courses(any(), eq(5), eq(5L))).thenReturn(List.of(
                new CourseRow(85, "Java", 13, "Cô Lan", 2, new BigDecimal("998000.00"))));
        when(queries.countTeachers(any())).thenReturn(1L);
        when(queries.teachers(any(), eq(10), eq(0L))).thenReturn(List.of(
                new TeacherRow(13, "Cô Lan", "lan@example.com", 1, 2, new BigDecimal("998000.00"))));

        var courses = service.getCourses(7, null, null, 2, 5);
        assertEquals(3, courses.totalPages());
        assertEquals("85", courses.content().getFirst().courseId());
        assertEquals(new BigDecimal("998000"), courses.content().getFirst().revenue());
        assertEquals("13", service.getTeachers(7, null, 1, 10).content().getFirst().teacherId());

        PageResponse<PaidOrderResponse> empty = service.getOrders(7, null, null, 1, 10);
        assertTrue(empty.content().isEmpty());
        verify(queries, never()).orders(any(), anyInt(), anyLong());
    }

    @Test
    void ordersKeepPaidTimeAndWholeAmount() {
        Instant paidAt = Instant.parse("2026-12-18T09:05:00Z");
        when(queries.countOrders(any())).thenReturn(1L);
        when(queries.orders(any(), eq(10), eq(0L))).thenReturn(List.of(new OrderRow("EDU7K2Q9XPA", 85, "Java",
                "Trần An", "an@example.com", new BigDecimal("499000.00"), paidAt)));

        assertEquals(new PaidOrderResponse("EDU7K2Q9XPA", "85", "Java", "Trần An", "an@example.com",
                new BigDecimal("499000"), paidAt), service.teachingOrders(TEACHER_ID, 7, null, 1, 10).content().getFirst());
    }

    private static void assertError(ErrorCode expected, Executable call) {
        assertEquals(expected, assertThrows(AppException.class, call).getErrorCode());
    }
}
