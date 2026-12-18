package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;

// Một khóa học viên đã có lượt làm bài, dùng làm bộ lọc lịch sử
@Builder
public record SubmissionCourseResponse(
        String courseId,
        String courseTitle,
        long submissionCount
) {
}
