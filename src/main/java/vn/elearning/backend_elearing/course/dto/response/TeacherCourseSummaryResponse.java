package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.time.Instant;

// Thông tin rút gọn của một khóa học trong danh sách "Khóa học của tôi" (giảng viên)
@Builder
public record TeacherCourseSummaryResponse(
        Long id,
        String title,
        String slug,
        String thumbnailUrl,
        CourseStaus status,
        String category,
        Instant updatedAt,
        long chaptersCount,
        long lessonCount,
        long studentCount,
        // Điểm đánh giá thật (đánh giá đang hiện): null khi chưa có đánh giá
        Double rating,
        long ratingCount
) {
}
