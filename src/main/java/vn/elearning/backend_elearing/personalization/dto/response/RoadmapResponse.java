package vn.elearning.backend_elearing.personalization.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.personalization.enums.ExerciseState;
import vn.elearning.backend_elearing.personalization.enums.LessonStatus;

import java.time.Instant;
import java.util.List;

// Lộ trình một khóa: chương → bài, mỗi bài có trạng thái (đủ để vẽ lối đi)
@Builder
public record RoadmapResponse(
        Long courseId,
        String courseTitle,
        int totalLessons,
        int completedLessons,
        double progressPercent,
        // Ngày ghi danh: mốc đầu tiên của lối đi
        Instant enrolledAt,
        // Bài nên học tiếp (NEXT), null nếu không còn
        Long nextLessonId,
        // Bài đang học dở gần nhất ("Bạn đang ở đây"), null nếu không có
        Long currentLessonId,
        List<ChapterItem> chapters
) {

    // percent: bài hoàn thành / tổng bài của chương (bài đã chứng minh không tính)
    public record ChapterItem(Long chapterId, String chapterName, int totalLessons, int completedLessons,
                              double percent, List<LessonItem> lessons) {
    }

    // skipTestAvailable: bài đang kiểm tra vượt được (đủ câu, chưa xong, chưa chứng minh, không trong thời gian chờ)
    // watchedPercent: % video đã xem, null với bài đọc; exerciseState: null khi bài không có bài tập
    public record LessonItem(Long lessonId, String lessonName, LessonStatus status, boolean skipTestAvailable,
                             Integer watchedPercent, int exerciseCount, int exercisesPassed,
                             ExerciseState exerciseState) {
    }
}
