package vn.elearning.backend_elearing.exercises.dto.response;

import java.util.List;

// Số câu ngân hàng của một khóa: tổng, chưa gắn bài, và theo từng bài (bài không có câu thì không có dòng)
public record QuestionCountsResponse(
        String courseId,
        long total,
        long unassigned,
        List<LessonCount> lessons
) {
    public record LessonCount(String lessonId, long count) {
    }
}
