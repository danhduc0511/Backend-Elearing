package vn.elearning.backend_elearing.analytics.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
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
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries.LessonRow;
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries.StudentFilter;
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries.StudentRow;
import vn.elearning.backend_elearing.analytics.repository.TeachingStatisticsQueries.StudentSort;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.LessonType;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TeachingStatisticsServiceImplTest {

    private static final long TEACHER_ID = 42L;
    private static final long COURSE_ID = 183L;
    private static final Instant NOW = Instant.parse("2026-12-19T03:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Instant START = Instant.parse("2026-12-12T17:00:00Z");
    private static final Instant END = Instant.parse("2026-12-19T17:00:00Z");
    private static final Instant PREVIOUS_START = Instant.parse("2026-12-05T17:00:00Z");

    @Mock
    private TeachingStatisticsQueries queries;
    @Mock
    private ExerciseAccess access;
    private TeachingStatisticsServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TeachingStatisticsServiceImpl(queries, access, CLOCK);
    }

    @Test
    void overviewFillsEveryCourseStatusAndComparesPeriods() {
        when(queries.countCoursesByStatus(TEACHER_ID)).thenReturn(Map.of(CourseStaus.PUBLISHED, 4L, CourseStaus.DRAFT, 1L));
        when(queries.enrollmentTotals(TEACHER_ID)).thenReturn(new EnrollmentTotals(130, 140, 21));
        when(queries.countNewEnrollments(TEACHER_ID, null, START, END)).thenReturn(24L);
        when(queries.countNewEnrollments(TEACHER_ID, null, PREVIOUS_START, START)).thenReturn(19L);
        when(queries.countCompletedLessons(TEACHER_ID, null, START, END)).thenReturn(310L);
        when(queries.countPendingGrading(TEACHER_ID)).thenReturn(3L);

        TeachingOverviewResponse response = service.getOverview(TEACHER_ID, 7);

        verify(access).requireTeacher(TEACHER_ID);
        assertEquals(5, response.courses().total());
        assertEquals(4, response.courses().byStatus().size());
        assertEquals(0L, response.courses().byStatus().get(CourseStaus.PENDING));
        assertEquals(130, response.students());
        assertEquals(new BigDecimal("15.00"), response.completionRate());
        assertEquals(new PeriodMetric(24, 19), response.newEnrollments());
        assertEquals(new PeriodMetric(310, 0), response.completedLessons());
        assertEquals(3, response.pendingGrading());
    }

    @Test
    void nonTeacherIsForbidden() {
        doThrow(new AppException(ErrorCode.FORBIDDEN)).when(access).requireTeacher(TEACHER_ID);

        assertEquals(ErrorCode.FORBIDDEN,
                assertThrows(AppException.class, () -> service.getOverview(TEACHER_ID, 30)).getErrorCode());
        verifyNoInteractions(queries);
    }

    @Test
    void trendOfForeignCourseIsNotFound() {
        when(access.findOwnedCourse(COURSE_ID, TEACHER_ID)).thenThrow(new AppException(ErrorCode.COURSE_NOT_FOUND));

        assertEquals(ErrorCode.COURSE_NOT_FOUND,
                assertThrows(AppException.class, () -> service.getTrend(TEACHER_ID, 7, COURSE_ID)).getErrorCode());
        verifyNoInteractions(queries);
    }

    @Test
    void trendOfAllCoursesFillsEmptyDays() {
        LocalDate dec18 = LocalDate.of(2026, 12, 18);
        when(queries.newEnrollmentsByDay(TEACHER_ID, null, START, END)).thenReturn(Map.of(dec18, 2L));
        when(queries.completedLessonsByDay(TEACHER_ID, null, START, END)).thenReturn(Map.of());

        TeachingTrendResponse response = service.getTrend(TEACHER_ID, 7, null);

        assertNull(response.courseId());
        assertEquals(7, response.points().size());
        assertEquals(new TeachingTrendResponse.Point(dec18, 2, 0), response.points().get(5));
        verify(access, never()).findOwnedCourse(anyLong(), anyLong());
    }

    @Test
    void coursesComputeAverageProgressAndScore() {
        when(queries.countCourses(TEACHER_ID)).thenReturn(2L);
        when(queries.courses(TEACHER_ID, 10, 0L)).thenReturn(List.of(
                new CourseRow(COURSE_ID, "Java OOP", CourseStaus.PUBLISHED),
                new CourseRow(200, "Nháp", CourseStaus.DRAFT)));
        List<Long> ids = List.of(COURSE_ID, 200L);
        when(queries.lessonCounts(ids)).thenReturn(Map.of(COURSE_ID, 4L));
        when(queries.enrollmentAggregates(ids, NOW.minusSeconds(7 * 24 * 3600)))
                .thenReturn(Map.of(COURSE_ID, new EnrollmentAggregate(2, 1, 0)));
        when(queries.completedLessonSums(ids)).thenReturn(Map.of(COURSE_ID, 3L));
        when(queries.avgScores(ids)).thenReturn(Map.of(COURSE_ID, new BigDecimal("6.8333333")));

        PageResponse<TeachingCourseStatsResponse> page = service.getCourses(TEACHER_ID, 1, 10);

        TeachingCourseStatsResponse java = page.content().get(0);
        assertEquals(4, java.totalLessons());
        assertEquals(2, java.students());
        assertEquals(1, java.newStudents7d());
        assertEquals(new BigDecimal("37.50"), java.avgProgress());
        assertEquals(new BigDecimal("6.83"), java.avgScore());
        TeachingCourseStatsResponse draft = page.content().get(1);
        assertEquals(0, draft.students());
        assertNull(draft.avgProgress());
        assertNull(draft.avgScore());
    }

    @Test
    void studentsRejectBadSortOrDirection() {
        assertThrows(AppException.class, () -> service.getStudents(TEACHER_ID, COURSE_ID, null, null,
                "name", "desc", 1, 10));
        assertThrows(AppException.class, () -> service.getStudents(TEACHER_ID, COURSE_ID, null, null,
                "progress", "up", 1, 10));
        verifyNoInteractions(queries, access);
    }

    @Test
    void studentsPassFiltersAndRoundValues() {
        StudentFilter filter = new StudentFilter("%an%", ProgressStatus.IN_PROGRESS);
        when(queries.countStudents(COURSE_ID, filter)).thenReturn(1L);
        when(queries.students(COURSE_ID, filter, StudentSort.LAST_ACTIVITY_AT, true, 10, 0L)).thenReturn(List.of(
                new StudentRow(77, "Trần An", "an@x.vn", NOW, 10, 24, new BigDecimal("41.666666"),
                        ProgressStatus.IN_PROGRESS, null, 0, null, NOW)));

        CourseStudentStatsResponse row = service.getStudents(TEACHER_ID, COURSE_ID, "An", ProgressStatus.IN_PROGRESS,
                "lastActivityAt", "ASC", 1, 10).content().get(0);

        verify(access).findOwnedCourse(COURSE_ID, TEACHER_ID);
        assertEquals("77", row.studentId());
        assertEquals(new BigDecimal("41.67"), row.progress());
        assertNull(row.lastActivityAt());
        assertNull(row.avgScore());
        assertEquals(NOW, row.lastRemindedAt());
    }

    @Test
    void lessonsCompletionRateUsesEnrolledStudents() {
        when(queries.countEnrolled(COURSE_ID)).thenReturn(3L);
        when(queries.lessons(COURSE_ID)).thenReturn(List.of(
                new LessonRow(901, "Lớp và đối tượng", 120, "Nhập môn", LessonType.VIDEO, 2)));

        CourseLessonStatsResponse response = service.getLessons(TEACHER_ID, COURSE_ID);

        assertEquals(3, response.students());
        assertEquals(new BigDecimal("66.67"), response.lessons().get(0).completionRate());
    }

    @Test
    void lessonsOfCourseWithoutStudentsHaveNullRate() {
        when(queries.countEnrolled(COURSE_ID)).thenReturn(0L);
        when(queries.lessons(COURSE_ID)).thenReturn(List.of(
                new LessonRow(901, "Bài 1", 120, "Chương 1", LessonType.DOCUMENT, 0)));

        assertNull(service.getLessons(TEACHER_ID, COURSE_ID).lessons().get(0).completionRate());
        verify(queries, never()).students(any(), any(), any(), eq(true), eq(10), anyLong());
    }
}
