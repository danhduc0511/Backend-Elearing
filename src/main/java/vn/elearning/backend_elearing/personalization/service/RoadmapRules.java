package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.course.enums.LessonType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.personalization.enums.ExerciseState;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Quy tắc tính cho lộ trình song song (không đọc DB): % đã xem, trạng thái bài tập, % chương.
 */
public final class RoadmapRules {

    // Khớp ngưỡng WEAK < 0.60 của MasteryCalculator
    public static final double PASS_RATIO = 0.60;

    private RoadmapRules() {
    }

    // Một lượt đã nộp (status COMPLETED) của người học
    public record Attempt(Long exerciseId, GradingStatus gradingStatus, BigDecimal score, BigDecimal maxScore,
                          Instant submittedAt) {

        boolean graded() {
            return gradingStatus == GradingStatus.GRADED && score != null;
        }

        boolean passed() {
            return graded() && ratio() >= PASS_RATIO;
        }

        double ratio() {
            if (maxScore == null || maxScore.signum() <= 0) {
                return 0;
            }
            return score.doubleValue() / maxScore.doubleValue();
        }
    }

    // Tổng hợp lượt nộp của một bài tập
    public record ExerciseSummary(ExerciseState state, BigDecimal bestScore, int attempts, Instant lastSubmittedAt,
                                  Optional<Attempt> firstPassed) {
    }

    /** % đã xem 0–100; bài đọc hoặc không có thời lượng → null */
    public static Integer watchedPercent(LessonType type, Integer durationSeconds, Integer watchedSeconds) {
        if (type != LessonType.VIDEO || durationSeconds == null || durationSeconds <= 0) {
            return null;
        }
        int watched = watchedSeconds == null ? 0 : Math.max(0, watchedSeconds);
        return (int) Math.min(100, Math.round(watched * 100.0 / durationSeconds));
    }

    /** Ưu tiên: có lượt đạt → PASSED; còn lượt chờ chấm → PENDING; đã chấm → ATTEMPTED; chưa nộp → NOT_STARTED */
    public static ExerciseSummary summarize(List<Attempt> attempts) {
        if (attempts.isEmpty()) {
            return new ExerciseSummary(ExerciseState.NOT_STARTED, null, 0, null, Optional.empty());
        }
        Optional<Attempt> firstPassed = attempts.stream()
                .filter(Attempt::passed)
                .min(Comparator.comparing(Attempt::submittedAt, Comparator.nullsLast(Comparator.naturalOrder())));
        ExerciseState state;
        if (firstPassed.isPresent()) {
            state = ExerciseState.PASSED;
        } else if (attempts.stream().anyMatch(a -> !a.graded())) {
            state = ExerciseState.PENDING;
        } else {
            state = ExerciseState.ATTEMPTED;
        }
        BigDecimal best = attempts.stream()
                .filter(Attempt::graded)
                .map(Attempt::score)
                .max(Comparator.naturalOrder())
                .orElse(null);
        Instant last = attempts.stream()
                .map(Attempt::submittedAt)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);
        return new ExerciseSummary(state, best, attempts.size(), last, firstPassed);
    }

    /** Trạng thái "tệ nhất" của các bài tập trong một bài: ATTEMPTED > PENDING > NOT_STARTED; tất cả đạt → PASSED */
    public static ExerciseState worst(Collection<ExerciseState> states) {
        if (states.isEmpty()) {
            return null;
        }
        for (ExerciseState s : List.of(ExerciseState.ATTEMPTED, ExerciseState.PENDING, ExerciseState.NOT_STARTED)) {
            if (states.contains(s)) {
                return s;
            }
        }
        return ExerciseState.PASSED;
    }

    /** Phần trăm làm tròn một chữ số thập phân, tổng 0 → 0 */
    public static double percent(int done, int total) {
        return total == 0 ? 0 : Math.round(done * 1000.0 / total) / 10.0;
    }
}
