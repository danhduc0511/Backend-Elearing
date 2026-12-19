package vn.elearning.backend_elearing.analytics.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import vn.elearning.backend_elearing.analytics.dto.response.AdminCourseStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.AdminStatsOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.AdminStatsTrendResponse;
import vn.elearning.backend_elearing.analytics.dto.response.CategoryStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PeriodMetric;
import vn.elearning.backend_elearing.analytics.dto.response.TeacherStatsResponse;
import vn.elearning.backend_elearing.analytics.repository.AdminStatisticsQueries;
import vn.elearning.backend_elearing.analytics.repository.AdminStatisticsQueries.CategoryRow;
import vn.elearning.backend_elearing.analytics.repository.AdminStatisticsQueries.CourseFilter;
import vn.elearning.backend_elearing.analytics.repository.AdminStatisticsQueries.CourseRow;
import vn.elearning.backend_elearing.analytics.repository.AdminStatisticsQueries.CourseSort;
import vn.elearning.backend_elearing.analytics.repository.AdminStatisticsQueries.TeacherRow;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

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

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AdminStatisticsServiceImplTest {

    // 10:00 ngày 19/12/2026 giờ Việt Nam
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-19T03:00:00Z"), ZoneOffset.UTC);
    // Kỳ 7 ngày: 13/12 → 19/12 giờ Việt Nam; kỳ trước 06/12 → 12/12
    private static final Instant START = Instant.parse("2026-12-12T17:00:00Z");
    private static final Instant END = Instant.parse("2026-12-19T17:00:00Z");
    private static final Instant PREVIOUS_START = Instant.parse("2026-12-05T17:00:00Z");

    @Mock
    private AdminStatisticsQueries queries;
    private AdminStatisticsServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AdminStatisticsServiceImpl(queries, CLOCK);
    }

    @Test
    void overviewComparesCurrentAndPreviousPeriodInVietnamTime() {
        when(queries.countActiveUsers(START, END)).thenReturn(12L);
        when(queries.countActiveUsers(PREVIOUS_START, START)).thenReturn(9L);
        when(queries.countNewUsers(START, END)).thenReturn(3L);
        when(queries.countNewEnrollments(START, END)).thenReturn(20L);
        when(queries.countCompletedLessons(PREVIOUS_START, START)).thenReturn(40L);

        AdminStatsOverviewResponse response = service.getOverview(7);

        assertEquals(LocalDate.of(2026, 12, 13), response.from());
        assertEquals(LocalDate.of(2026, 12, 19), response.to());
        assertEquals(new PeriodMetric(12, 9), response.activeUsers());
        assertEquals(new PeriodMetric(3, 0), response.newUsers());
        assertEquals(new PeriodMetric(20, 0), response.newEnrollments());
        assertEquals(new PeriodMetric(0, 40), response.completedLessons());
    }

    @Test
    void daysOutsideAllowedValuesIsRejectedBeforeQuerying() {
        for (int days : new int[]{0, 14, 365}) {
            AppException ex = assertThrows(AppException.class, () -> service.getOverview(days));
            assertEquals(ErrorCode.INVALID_REQUEST, ex.getErrorCode());
            assertThrows(AppException.class, () -> service.getTrend(days));
        }
        verifyNoInteractions(queries);
    }

    @Test
    void trendHasEveryDayOldestFirstAndZeroForEmptyDays() {
        LocalDate dec15 = LocalDate.of(2026, 12, 15);
        when(queries.newUsersByDay(START, END)).thenReturn(Map.of(dec15, 2L));
        when(queries.newEnrollmentsByDay(START, END)).thenReturn(Map.of(dec15, 5L));
        when(queries.activeUsersByDay(START, END)).thenReturn(Map.of(LocalDate.of(2026, 12, 19), 7L));

        AdminStatsTrendResponse response = service.getTrend(7);

        assertEquals(7, response.points().size());
        assertEquals(LocalDate.of(2026, 12, 13), response.points().get(0).date());
        assertEquals(new AdminStatsTrendResponse.Point(dec15, 2, 5, 0), response.points().get(2));
        assertEquals(7, response.points().get(6).activeUsers());
        assertEquals(0, response.points().get(0).newUsers());
    }

    @Test
    void categoryCompletionRateIsNullWithoutEnrollments() {
        when(queries.categoryStats()).thenReturn(List.of(
                new CategoryRow(3, "Java", 2, 4, 3, 1),
                new CategoryRow(5, "Go", 0, 0, 0, 0)));

        List<CategoryStatsResponse> response = service.getCategories();

        assertEquals("3", response.get(0).categoryId());
        assertEquals(new BigDecimal("25.00"), response.get(0).completionRate());
        assertNull(response.get(1).completionRate());
    }

    @Test
    void coursesRejectUnknownSortAndBadPaging() {
        assertEquals(ErrorCode.INVALID_REQUEST, assertThrows(AppException.class,
                () -> service.getCourses(null, null, null, "title", 1, 10)).getErrorCode());
        assertThrows(AppException.class, () -> service.getCourses(null, null, null, "enrollments", 0, 10));
        assertThrows(AppException.class, () -> service.getCourses(null, null, null, "enrollments", 1, 51));
        verifyNoInteractions(queries);
    }

    @Test
    void coursesPassEscapedKeywordAndMapRows() {
        CourseFilter filter = new CourseFilter(3L, CourseStaus.PUBLISHED, "%java!_oop%");
        when(queries.countCourses(filter)).thenReturn(11L);
        when(queries.courses(filter, CourseSort.COMPLETION_RATE, 5, 5L)).thenReturn(List.of(
                new CourseRow(183, "Java OOP", "Nguyễn Văn A", "Java", CourseStaus.PUBLISHED,
                        Instant.parse("2026-12-01T03:00:00Z"), 3, 1)));

        PageResponse<AdminCourseStatsResponse> page =
                service.getCourses(3L, CourseStaus.PUBLISHED, "  Java_OOP ", "completionRate", 2, 5);

        assertEquals(11, page.totalElements());
        assertEquals(3, page.totalPages());
        assertEquals(2, page.page());
        AdminCourseStatsResponse row = page.content().get(0);
        assertEquals("183", row.courseId());
        assertEquals(new BigDecimal("33.33"), row.completionRate());
    }

    @Test
    void emptyCourseResultSkipsPageQuery() {
        when(queries.countCourses(new CourseFilter(null, null, null))).thenReturn(0L);

        PageResponse<AdminCourseStatsResponse> page = service.getCourses(null, null, " ", "createdAt", 1, 10);

        assertTrue(page.content().isEmpty());
        assertEquals(0, page.totalPages());
        verify(queries, never()).courses(any(), any(), anyInt(), anyLong());
    }

    @Test
    void teachersIncludeCompletionRate() {
        when(queries.countTeachers(null)).thenReturn(1L);
        when(queries.teachers(eq(null), eq(10), eq(0L))).thenReturn(List.of(
                new TeacherRow(42, "Nguyễn Văn A", "a@x.vn", 2, 1, 5, 6, 3)));

        TeacherStatsResponse row = service.getTeachers(null, 1, 10).content().get(0);

        assertEquals("42", row.teacherId());
        assertEquals(5, row.students());
        assertEquals(new BigDecimal("50.00"), row.completionRate());
    }
}
