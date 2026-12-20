package vn.elearning.backend_elearing.selfstudy.service.rule;

import vn.elearning.backend_elearing.selfstudy.dto.response.IdTitle;
import vn.elearning.backend_elearing.selfstudy.dto.response.ReviewItemResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.ReviewItemResponse.Origin;
import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.service.model.ExerciseInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.time.temporal.ChronoUnit;
import java.util.List;

// Ghép ReviewItem với tên khóa / bài, nguồn gốc và bài tập nên làm
public final class ReviewItemMapper {

    private ReviewItemMapper() {
    }

    public static ReviewItemResponse toResponse(ReviewItem item, StudySnapshot s) {
        LessonInfo lesson = s.lesson(item.lessonId()).orElse(null);
        boolean forgetting = item.getReason() == ReviewReason.FORGETTING;
        IdTitle source = item.getSourceLesson() == null ? null
                : s.lesson(item.getSourceLesson().getId()).map(l -> new IdTitle(l.id(), l.title())).orElse(null);
        return ReviewItemResponse.builder()
                .id(item.getId())
                .reason(item.getReason())
                .status(item.getStatus())
                .stage(forgetting ? Integer.valueOf(item.getStage()) : null)
                .origin(forgetting && item.getStage() == 0 ? origin(item, s) : null)
                .dueDate(item.getDueDate())
                .overdueDays((int) Math.max(0, ChronoUnit.DAYS.between(item.getDueDate(), s.getToday())))
                .course(lesson == null ? null : new IdTitle(lesson.courseId(), s.getCourseTitles().get(lesson.courseId())))
                .lesson(lesson == null ? null : new IdTitle(lesson.id(), lesson.title()))
                .sourceLesson(source)
                .exerciseId(exerciseId(item, s))
                .aiNote(item.getAiNote())
                .build();
    }

    // Ngày học và điểm lần nộp đã chấm đầu tiên của bài
    private static Origin origin(ReviewItem item, StudySnapshot s) {
        return s.getScores().first(item.lessonId())
                .map(a -> new Origin(s.dateOf(a.submittedAt()), (int) Math.floor(a.ratio().getAsDouble() * 100)))
                .orElse(null);
    }

    private static Long exerciseId(ReviewItem item, StudySnapshot s) {
        if (item.getReason() == ReviewReason.PRACTICE_GAP) {
            return PracticeGapDetector.exerciseFor(s, item.lessonId());
        }
        List<ExerciseInfo> exercises = s.exercisesOf(item.lessonId());
        return exercises.isEmpty() ? null : exercises.get(0).id();
    }
}
