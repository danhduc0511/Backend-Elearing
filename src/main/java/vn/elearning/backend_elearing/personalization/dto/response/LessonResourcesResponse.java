package vn.elearning.backend_elearing.personalization.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.LessonType;
import vn.elearning.backend_elearing.document.enums.DocumentFileType;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.personalization.enums.ExerciseState;
import vn.elearning.backend_elearing.personalization.enums.LessonStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// Tài nguyên của một bài trên lộ trình (cột phải khi bấm vào một nút)
@Builder
public record LessonResourcesResponse(
        Long lessonId,
        String lessonName,
        Long chapterId,
        String chapterName,
        LessonStatus status,
        Content content,
        SkipTestInfo skipTest,
        List<DocumentItem> documents,
        List<ExerciseItem> exercises
) {

    // watchedPercent: null với bài đọc hoặc không có thời lượng
    public record Content(LessonType lessonType, Integer durationSeconds, int watchedSeconds,
                          Integer watchedPercent, boolean completed, Instant completedAt) {
    }

    // Điểm và ngày lấy từ lượt PASSED gần nhất; chưa đạt thì null
    public record SkipTestInfo(boolean available, boolean passed, Integer correctCount, Integer totalQuestions,
                               Instant passedAt) {
    }

    // Không trả link: FE tải qua POST /lesson-documents/{id}/download để đếm lượt tải
    public record DocumentItem(Long documentId, String title, DocumentFileType fileType, Long fileSize) {
    }

    // status: NOT_STARTED / PENDING / ATTEMPTED / PASSED (đạt khi ≥ 60% điểm)
    public record ExerciseItem(Long exerciseId, String title, ExerciseType exerciseType, ExerciseState status,
                               BigDecimal bestScore, BigDecimal maxScore, int attempts, Instant lastSubmittedAt) {
    }
}
