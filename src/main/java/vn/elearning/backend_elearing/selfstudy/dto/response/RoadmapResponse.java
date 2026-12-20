package vn.elearning.backend_elearing.selfstudy.dto.response;

import vn.elearning.backend_elearing.selfstudy.enums.ChapterStatus;

import java.util.List;

public record RoadmapResponse(
        IdTitle course,
        int completedLessons,
        int totalLessons,
        // Bài chưa xong đầu tiên; null khi xong khóa
        IdTitle currentLesson,
        List<ChapterItem> chapters
) {
    public record ChapterItem(Long id, String title, int completedLessons, int totalLessons, ChapterStatus status) {
    }
}
