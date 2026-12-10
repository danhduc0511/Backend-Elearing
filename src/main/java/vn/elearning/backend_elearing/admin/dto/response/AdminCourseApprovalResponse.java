package vn.elearning.backend_elearing.admin.dto.response;

import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.math.BigDecimal;
import java.time.Instant;

// Một khóa trong danh sách duyệt của admin; submittedAt = lần gửi duyệt gần nhất (null nếu chưa từng gửi)
public record AdminCourseApprovalResponse(
        Long id,
        String title,
        String slug,
        String thumbnailUrl,
        BigDecimal price,
        CourseLevel courseLevel,
        CourseStaus status,
        String categoryName,
        Long teacherId,
        String teacherName,
        String teacherEmail,
        long lessonCount,
        Instant submittedAt,
        Instant updatedAt
) {
}
