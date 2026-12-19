package vn.elearning.backend_elearing.analytics.service;

import vn.elearning.backend_elearing.analytics.dto.response.AdminCourseStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.AdminStatsOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.AdminStatsTrendResponse;
import vn.elearning.backend_elearing.analytics.dto.response.CategoryStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeacherStatsResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.util.List;

public interface AdminStatisticsService {

    AdminStatsOverviewResponse getOverview(int days);

    AdminStatsTrendResponse getTrend(int days);

    List<CategoryStatsResponse> getCategories();

    PageResponse<AdminCourseStatsResponse> getCourses(Long categoryId, CourseStaus status, String keyword,
                                                      String sort, int page, int size);

    PageResponse<TeacherStatsResponse> getTeachers(String keyword, int page, int size);
}
