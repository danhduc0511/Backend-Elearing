package vn.elearning.backend_elearing.mistakes.service;

import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotResult;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.mistakes.enums.MistakeStatus;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Gom lỗi sai từ các lượt đã chấm (bài tập và ôn tập). Thuần Java, không đụng DB.
 * <ul>
 *   <li>Trắc nghiệm sai khi {@code result.correct != true} (bỏ trống cũng là sai).</li>
 *   <li>Tự luận sai khi đạt dưới 60% điểm câu.</li>
 *   <li>Câu chưa chấm hoặc điểm câu bằng 0 thì bỏ qua lần làm đó. Câu lập trình luôn bỏ qua.</li>
 *   <li>Trạng thái theo lần làm gần nhất: sai → OPEN, đúng → FIXED.</li>
 * </ul>
 */
public final class MistakeCollector {

    static final BigDecimal ESSAY_PASS_RATIO = new BigDecimal("0.6");

    private MistakeCollector() {
    }

    public enum Source {
        EXERCISE,
        PRACTICE
    }

    /** Một lượt đã chấm. Lượt ôn tập không gắn bài học nên lessonId, lessonName null. */
    public record Attempt(Source source, Long courseId, String courseTitle, Long lessonId, String lessonName,
                          Instant at, List<SnapshotQuestion> questions) {
    }

    /** Một câu đã từng sai; lastWrong là bản chụp câu ở lần sai gần nhất (kèm đáp án đã chọn). */
    public record Mistake(Long questionId, Long courseId, String courseTitle, Long lessonId, String lessonName,
                          String tag, SnapshotQuestion lastWrong, Instant lastWrongAt, int wrongCount,
                          int attemptCount, MistakeStatus status) {
    }

    public static List<Mistake> collect(List<Attempt> attempts, Map<Long, String> tags) {
        List<Attempt> ordered = attempts.stream()
                .filter(a -> a.questions() != null)
                .sorted(Comparator.comparing(Attempt::at, Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();

        Map<Long, State> states = new LinkedHashMap<>();
        for (Attempt attempt : ordered) {
            for (SnapshotQuestion question : attempt.questions()) {
                // Câu lập trình không vào Sổ lỗi sai
                if (question.questionType() == QuestionType.CODE) {
                    continue;
                }
                Boolean correct = isCorrect(question);
                if (question.questionId() == null || correct == null) {
                    continue;
                }
                State state = states.computeIfAbsent(question.questionId(), id -> new State());
                state.record(attempt, question, correct);
            }
        }

        List<Mistake> mistakes = new ArrayList<>();
        states.forEach((questionId, s) -> {
            if (s.wrongCount > 0) {
                mistakes.add(new Mistake(questionId, s.courseId, s.courseTitle, s.lessonId, s.lessonName,
                        MasteryCalculator.normalizeTag(tags.get(questionId)), s.lastWrong, s.lastWrongAt,
                        s.wrongCount, s.attemptCount, s.lastCorrect ? MistakeStatus.FIXED : MistakeStatus.OPEN));
            }
        });
        mistakes.sort(ORDER);
        return mistakes;
    }

    /** Chưa sửa trước, rồi sai gần đây trước. */
    public static final Comparator<Mistake> ORDER = Comparator
            .comparing((Mistake m) -> m.status() == MistakeStatus.OPEN ? 0 : 1)
            .thenComparing(Mistake::lastWrongAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Mistake::questionId);

    /** Số câu chưa sửa theo khóa. */
    public static Map<Long, Long> openCountByCourse(List<Mistake> mistakes) {
        return mistakes.stream()
                .filter(m -> m.status() == MistakeStatus.OPEN)
                .collect(Collectors.groupingBy(Mistake::courseId, Collectors.counting()));
    }

    /** null: lần làm này không dùng để đánh giá. */
    static Boolean isCorrect(SnapshotQuestion question) {
        SnapshotResult result = question.result();
        if (result == null) {
            return null;
        }
        if (question.questionType() != QuestionType.ESSAY) {
            return Boolean.TRUE.equals(result.correct());
        }
        BigDecimal max = question.score();
        if (max == null || max.signum() <= 0 || result.earnedScore() == null) {
            return null;
        }
        BigDecimal ratio = result.earnedScore().divide(max, 4, RoundingMode.HALF_UP);
        return ratio.compareTo(ESSAY_PASS_RATIO) >= 0;
    }

    private static final class State {
        int wrongCount;
        int attemptCount;
        boolean lastCorrect;
        SnapshotQuestion lastWrong;
        Instant lastWrongAt;
        Long courseId;
        String courseTitle;
        Long lessonId;
        String lessonName;

        void record(Attempt attempt, SnapshotQuestion question, boolean correct) {
            attemptCount++;
            lastCorrect = correct;
            courseId = attempt.courseId();
            courseTitle = attempt.courseTitle();
            // Lượt ôn tập không có bài học: giữ bài học của lượt bài tập gần nhất
            if (attempt.lessonId() != null) {
                lessonId = attempt.lessonId();
                lessonName = attempt.lessonName();
            }
            if (!correct) {
                wrongCount++;
                lastWrong = question;
                lastWrongAt = attempt.at();
            }
        }
    }
}
