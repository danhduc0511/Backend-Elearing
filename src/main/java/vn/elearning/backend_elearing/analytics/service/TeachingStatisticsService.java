package vn.elearning.backend_elearing.analytics.service;

import vn.elearning.backend_elearing.analytics.dto.response.CourseLessonStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.CourseStudentStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingCourseStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingTrendResponse;
import vn.elearning.backend_elearing.analytics.enums.ProgressStatus;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

public interface TeachingStatisticsService {

    TeachingOverviewResponse getOverview(Long teacherId, int days);

    TeachingTrendResponse getTrend(Long teacherId, int days, Long courseId);

    PageResponse<TeachingCourseStatsResponse> getCourses(Long teacherId, int page, int size);

    PageResponse<CourseStudentStatsResponse> getStudents(Long teacherId, Long courseId, String keyword,
                                                         ProgressStatus progress, String sort, String direction,
                                                         int page, int size);

    CourseLessonStatsResponse getLessons(Long teacherId, Long courseId);
}
