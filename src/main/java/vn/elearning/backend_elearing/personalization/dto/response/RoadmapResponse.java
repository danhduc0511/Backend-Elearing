package vn.elearning.backend_elearing.personalization.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.personalization.enums.LessonStatus;

import java.util.List;

// Lộ trình một khóa: chương → bài, mỗi bài có trạng thái
@Builder
public record RoadmapResponse(
        Long courseId,
        String courseTitle,
        int totalLessons,
        int completedLessons,
        double progressPercent,
        List<ChapterItem> chapters
) {

    public record ChapterItem(Long chapterId, String chapterName, List<LessonItem> lessons) {
    }

    // skipTestAvailable: bài đang kiểm tra vượt được (đủ câu, chưa xong, chưa chứng minh, không trong thời gian chờ)
    public record LessonItem(Long lessonId, String lessonName, LessonStatus status, boolean skipTestAvailable) {
    }
}
