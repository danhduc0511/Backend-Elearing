package vn.elearning.backend_elearing.selfstudy.service.rule;

import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;
import vn.elearning.backend_elearing.selfstudy.service.model.ExerciseInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonScores;
import vn.elearning.backend_elearing.selfstudy.service.model.NewItem;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

// #1 Tutorial Hell: xem xong hoặc trắc nghiệm ≥ 80% nhưng bài CODING chưa nộp hoặc < 60%
public final class PracticeGapDetector {

    private PracticeGapDetector() {
    }

    // Mỗi bài chỉ sinh một lần: đã từng có item (kể cả đã xong / bỏ qua) thì không sinh lại
    public static List<NewItem> detect(StudySnapshot s, Collection<ReviewItem> items) {
        Set<Long> had = items.stream()
                .filter(i -> i.getReason() == ReviewReason.PRACTICE_GAP)
                .map(ReviewItem::lessonId).collect(Collectors.toSet());
        List<NewItem> result = new ArrayList<>();
        for (LessonInfo lesson : s.getLessons()) {
            Long id = lesson.id();
            if (had.contains(id) || s.codingExercisesOf(id).isEmpty()) {
                continue;
            }
            OptionalDouble quiz = s.getScores().quizPercent(id);
            boolean learned = s.isCompleted(id) || (quiz.isPresent() && quiz.getAsDouble() >= LessonScores.GOOD);
            if (learned && !practiced(s, id)) {
                result.add(new NewItem(id, ReviewReason.PRACTICE_GAP, 0, s.getToday(), null));
            }
        }
        return result;
    }

    // Bài CODING đạt ≥ 60% thì xong
    public static void closeDone(StudySnapshot s, Collection<ReviewItem> pending) {
        for (ReviewItem item : pending) {
            if (item.isPending() && item.getReason() == ReviewReason.PRACTICE_GAP && practiced(s, item.lessonId())) {
                item.close(ReviewStatus.DONE, s.getNow());
            }
        }
    }

    // Bài CODING nên làm: bài đầu tiên chưa đạt 60%, không có thì bài CODING đầu tiên
    public static Long exerciseFor(StudySnapshot s, Long lessonId) {
        List<ExerciseInfo> coding = s.codingExercisesOf(lessonId);
        return coding.stream()
                .filter(e -> {
                    OptionalDouble p = s.getScores().exercisePercent(e.id());
                    return p.isEmpty() || p.getAsDouble() < LessonScores.WEAK;
                })
                .map(ExerciseInfo::id)
                .findFirst()
                .orElse(coding.isEmpty() ? null : coding.get(0).id());
    }

    private static boolean practiced(StudySnapshot s, Long lessonId) {
        OptionalDouble coding = s.getScores().codingPercent(lessonId);
        return coding.isPresent() && coding.getAsDouble() >= LessonScores.WEAK;
    }
}
