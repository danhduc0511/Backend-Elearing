package vn.elearning.backend_elearing.analytics.dto.response;

import java.math.BigDecimal;

public record TeacherRevenueResponse(
        String teacherId,
        String fullName,
        String email,
        long paidCourses,
        long orders,
        BigDecimal revenue
) {
}
