package vn.elearning.backend_elearing.analytics.service;

import vn.elearning.backend_elearing.analytics.dto.response.CourseRevenueResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PaidOrderResponse;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueTrendResponse;
import vn.elearning.backend_elearing.analytics.dto.response.TeacherRevenueResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

/**
 * Thống kê doanh thu. Hàm có tiền tố teaching chỉ tính khóa của giảng viên truyền vào.
 */
public interface RevenueStatisticsService {

    RevenueOverviewResponse getOverview(int days);

    RevenueTrendResponse getTrend(int days);

    PageResponse<CourseRevenueResponse> getCourses(int days, String keyword, Long teacherId, int page, int size);

    PageResponse<TeacherRevenueResponse> getTeachers(int days, String keyword, int page, int size);

    PageResponse<PaidOrderResponse> getOrders(int days, String keyword, Long courseId, int page, int size);

    RevenueOverviewResponse teachingOverview(Long teacherId, int days);

    RevenueTrendResponse teachingTrend(Long teacherId, int days, Long courseId);

    PageResponse<CourseRevenueResponse> teachingCourses(Long teacherId, int days, int page, int size);

    PageResponse<PaidOrderResponse> teachingOrders(Long teacherId, int days, Long courseId, int page, int size);
}
