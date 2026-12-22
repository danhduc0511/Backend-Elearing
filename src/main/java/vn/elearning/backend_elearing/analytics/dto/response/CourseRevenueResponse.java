package vn.elearning.backend_elearing.analytics.dto.response;

import java.math.BigDecimal;

public record CourseRevenueResponse(
        String courseId,
        String title,
        String teacherId,
        String teacherName,
        long orders,
        BigDecimal revenue
) {
}
