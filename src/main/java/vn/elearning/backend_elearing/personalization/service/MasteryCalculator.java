package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.personalization.enums.MasteryLevel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// Tính mức thành thạo theo chủ đề (tag câu hỏi) và theo bài học, từ các lượt nộp đã chấm.
// Thuần Java, không đọc DB: service chuẩn bị dữ liệu rồi gọi calculate().
public final class MasteryCalculator {

    public static final BigDecimal WEAK_BELOW = new BigDecimal("0.60");
    public static final BigDecimal GOOD_FROM = new BigDecimal("0.80");
    public static final int MIN_QUESTIONS = 2;
    public static final String UNTAGGED = "Chưa phân loại";

    private MasteryCalculator() {
    }

    // Một lượt nộp đã chấm của một bài tập; tag lấy từ ngân hàng câu hỏi theo questionId
    public record GradedAttempt(Long exerciseId, Long lessonId, String lessonName,
                                Long courseId, String courseTitle, Instant submittedAt,
                                List<QuestionScore> questions) {
    }

    public record QuestionScore(Long questionId, String tag, BigDecimal earned, BigDecimal max) {
    }

    public record TopicMastery(Long courseId, String courseTitle, String tag,
                               double ratio, MasteryLevel level, int questionCount) {
    }

    public record LessonMastery(Long courseId, String courseTitle, Long lessonId, String lessonName,
                                double ratio, MasteryLevel level, int questionCount) {
    }

    public record MasteryReport(List<TopicMastery> topics, List<LessonMastery> lessons) {
    }

    public static MasteryReport calculate(List<GradedAttempt> attempts) {
        List<GradedAttempt> latest = latestPerExercise(attempts);

        Map<String, Tally> byTopic = new LinkedHashMap<>();
        Map<Long, Tally> byLesson = new LinkedHashMap<>();
        for (GradedAttempt attempt : latest) {
            for (QuestionScore q : attempt.questions()) {
                if (!isScorable(q)) {
                    continue;
                }
                String tag = normalizeTag(q.tag());
                // Tag là chữ tự do trong ngân hàng của từng khóa: gom theo (khóa, tag không phân biệt hoa thường)
                String topicKey = attempt.courseId() + "|" + tag.toLowerCase(Locale.ROOT);
                byTopic.computeIfAbsent(topicKey, k -> new Tally(attempt, tag)).add(q);
                byLesson.computeIfAbsent(attempt.lessonId(), k -> new Tally(attempt, null)).add(q);
            }
        }

        List<TopicMastery> topics = byTopic.values().stream()
                .map(t -> new TopicMastery(t.courseId, t.courseTitle, t.tag,
                        t.ratio(), t.level(), t.count))
                .sorted(weakestFirst(TopicMastery::level, TopicMastery::ratio))
                .toList();
        List<LessonMastery> lessons = byLesson.values().stream()
                .map(t -> new LessonMastery(t.courseId, t.courseTitle, t.lessonId, t.lessonName,
                        t.ratio(), t.level(), t.count))
                .sorted(weakestFirst(LessonMastery::level, LessonMastery::ratio))
                .toList();
        return new MasteryReport(topics, lessons);
    }

    public static MasteryLevel levelOf(BigDecimal ratio, int questionCount) {
        if (questionCount < MIN_QUESTIONS) {
            return MasteryLevel.NOT_ENOUGH_DATA;
        }
        if (ratio.compareTo(WEAK_BELOW) < 0) {
            return MasteryLevel.WEAK;
        }
        return ratio.compareTo(GOOD_FROM) < 0 ? MasteryLevel.AVERAGE : MasteryLevel.GOOD;
    }

    // Mỗi bài tập chỉ giữ lần nộp mới nhất, để làm lại tốt hơn thì không còn bị tính là yếu
    private static List<GradedAttempt> latestPerExercise(List<GradedAttempt> attempts) {
        return new ArrayList<>(attempts.stream()
                .filter(a -> a.submittedAt() != null)
                .collect(Collectors.toMap(GradedAttempt::exerciseId, Function.identity(),
                        (a, b) -> a.submittedAt().isAfter(b.submittedAt()) ? a : b,
                        LinkedHashMap::new))
                .values());
    }

    private static boolean isScorable(QuestionScore q) {
        return q.earned() != null && q.max() != null && q.max().signum() > 0;
    }

    // Tag rỗng gộp vào "Chưa phân loại"; dùng chung với sổ lỗi sai
    public static String normalizeTag(String tag) {
        return tag == null || tag.isBlank() ? UNTAGGED : tag.trim();
    }

    // Yếu nhất lên đầu; NOT_ENOUGH_DATA xuống cuối vì chưa đủ căn cứ
    private static <T> Comparator<T> weakestFirst(Function<T, MasteryLevel> level, Function<T, Double> ratio) {
        return Comparator.<T, Boolean>comparing(t -> level.apply(t) == MasteryLevel.NOT_ENOUGH_DATA)
                .thenComparing(ratio);
    }

    private static final class Tally {
        private final Long courseId;
        private final String courseTitle;
        private final Long lessonId;
        private final String lessonName;
        private final String tag;
        private BigDecimal earned = BigDecimal.ZERO;
        private BigDecimal max = BigDecimal.ZERO;
        private int count;

        private Tally(GradedAttempt attempt, String tag) {
            this.courseId = attempt.courseId();
            this.courseTitle = attempt.courseTitle();
            this.lessonId = attempt.lessonId();
            this.lessonName = attempt.lessonName();
            this.tag = tag;
        }

        private void add(QuestionScore q) {
            earned = earned.add(q.earned());
            max = max.add(q.max());
            count++;
        }

        private BigDecimal exactRatio() {
            return earned.divide(max, 4, RoundingMode.HALF_UP);
        }

        private double ratio() {
            return exactRatio().doubleValue();
        }

        private MasteryLevel level() {
            return levelOf(exactRatio(), count);
        }
    }
}
