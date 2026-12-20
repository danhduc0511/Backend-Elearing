package vn.elearning.backend_elearing.selfstudy.service.rule;

import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;
import vn.elearning.backend_elearing.selfstudy.service.model.Attempt;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonScores;
import vn.elearning.backend_elearing.selfstudy.service.model.NewItem;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

// #2 Hổng kiến thức nền: một bài tập nộp ≥ 2 lần mà lần mới nhất < 60%
// → lùi tối đa 3 bài liền trước cùng khóa, lấy bài gần nhất có điểm < 80%; không có thì đặt trên bài đang kẹt
public final class KnowledgeGapTracer {

    public static final int LOOKBACK = 3;
    public static final int MIN_ATTEMPTS = 2;

    private KnowledgeGapTracer() {
    }

    // Mỗi bài gốc chỉ sinh một lần: đã từng có item (kể cả đã xong / bỏ qua) thì không sinh lại
    public static List<NewItem> detect(StudySnapshot s, Collection<ReviewItem> items) {
        Set<Long> had = items.stream()
                .filter(i -> i.getReason() == ReviewReason.KNOWLEDGE_GAP)
                .map(ReviewItem::lessonId).collect(Collectors.toSet());
        LessonScores scores = s.getScores();
        Map<Long, NewItem> byRoot = new LinkedHashMap<>();
        scores.exerciseIds().stream().sorted().forEach(exerciseId -> {
            List<Attempt> attempts = scores.attemptsOfExercise(exerciseId);
            Attempt latest = attempts.get(attempts.size() - 1);
            if (attempts.size() < MIN_ATTEMPTS || latest.ratio().getAsDouble() >= LessonScores.WEAK
                    || !s.hasLesson(latest.lessonId())) {
                return;
            }
            Long stuck = latest.lessonId();
            Long root = rootOf(s, stuck);
            if (!had.contains(root)) {
                byRoot.putIfAbsent(root, new NewItem(root, ReviewReason.KNOWLEDGE_GAP, 0, s.getToday(),
                        root.equals(stuck) ? null : stuck));
            }
        });
        return new ArrayList<>(byRoot.values());
    }

    // Bài gốc đạt ≥ 80% thì xong
    public static void closeDone(StudySnapshot s, Collection<ReviewItem> pending) {
        for (ReviewItem item : pending) {
            if (!item.isPending() || item.getReason() != ReviewReason.KNOWLEDGE_GAP) {
                continue;
            }
            OptionalDouble p = s.getScores().lessonPercent(item.lessonId());
            if (p.isPresent() && p.getAsDouble() >= LessonScores.GOOD) {
                item.close(ReviewStatus.DONE, s.getNow());
            }
        }
    }

    static Long rootOf(StudySnapshot s, Long stuck) {
        for (LessonInfo prev : s.previousLessons(stuck, LOOKBACK)) {
            OptionalDouble p = s.getScores().lessonPercent(prev.id());
            if (p.isPresent() && p.getAsDouble() < LessonScores.GOOD) {
                return prev.id();
            }
        }
        return stuck;
    }
}
