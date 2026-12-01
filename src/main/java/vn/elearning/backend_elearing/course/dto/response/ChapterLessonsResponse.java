package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;

import java.util.List;

// Chương kèm danh sách bài học, dùng cho giảng viên chọn bài học (vd: gắn bài kiểm tra)
@Builder
public record ChapterLessonsResponse(
        String id,
        String title,
        int orderIndex,
        List<LessonResponse> lessons
) {
}
