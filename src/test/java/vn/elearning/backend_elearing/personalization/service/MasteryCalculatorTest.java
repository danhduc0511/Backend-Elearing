package vn.elearning.backend_elearing.personalization.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.personalization.enums.MasteryLevel;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.GradedAttempt;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.MasteryReport;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.QuestionScore;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.TopicMastery;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MasteryCalculatorTest {

    private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-02T00:00:00Z");

    @Test
    void levelOf_thresholds() {
        assertThat(MasteryCalculator.levelOf(new BigDecimal("0.5999"), 2)).isEqualTo(MasteryLevel.WEAK);
        assertThat(MasteryCalculator.levelOf(new BigDecimal("0.60"), 2)).isEqualTo(MasteryLevel.AVERAGE);
        assertThat(MasteryCalculator.levelOf(new BigDecimal("0.7999"), 2)).isEqualTo(MasteryLevel.AVERAGE);
        assertThat(MasteryCalculator.levelOf(new BigDecimal("0.80"), 2)).isEqualTo(MasteryLevel.GOOD);
        assertThat(MasteryCalculator.levelOf(BigDecimal.ZERO, 1)).isEqualTo(MasteryLevel.NOT_ENOUGH_DATA);
    }

    @Test
    void onlyLatestAttemptPerExerciseCounts() {
        // Lần 1 sai hết, lần 2 (mới hơn) đúng hết → không còn yếu
        GradedAttempt first = attempt(1L, 10L, T1, q(1L, "SQL", "0", "1"), q(2L, "SQL", "0", "1"));
        GradedAttempt retry = attempt(1L, 10L, T2, q(1L, "SQL", "1", "1"), q(2L, "SQL", "1", "1"));

        MasteryReport report = MasteryCalculator.calculate(List.of(retry, first));

        assertThat(report.topics()).singleElement()
                .satisfies(t -> {
                    assertThat(t.ratio()).isEqualTo(1.0);
                    assertThat(t.level()).isEqualTo(MasteryLevel.GOOD);
                    assertThat(t.questionCount()).isEqualTo(2);
                });
    }

    @Test
    void groupsByTagIgnoringCaseAndUntaggedTogether_weakestFirst() {
        GradedAttempt a = attempt(1L, 10L, T1,
                q(1L, "SQL", "0", "1"), q(2L, " sql ", "0.5", "1"),   // SQL: 0.5/2 = 25% → WEAK
                q(3L, "Index", "1", "1"), q(4L, "Index", "1", "1"),  // Index: 100% → GOOD
                q(5L, null, "1", "1"), q(6L, "  ", "0", "1"));       // Chưa phân loại: 50% → WEAK

        List<TopicMastery> topics = MasteryCalculator.calculate(List.of(a)).topics();

        assertThat(topics).extracting(TopicMastery::tag)
                .containsExactly("SQL", MasteryCalculator.UNTAGGED, "Index");
        assertThat(topics.get(0).ratio()).isEqualTo(0.25);
        assertThat(topics.get(0).level()).isEqualTo(MasteryLevel.WEAK);
    }

    @Test
    void lessonMasteryAggregatesAllExercisesOfTheLesson() {
        GradedAttempt ex1 = attempt(1L, 10L, T1, q(1L, "A", "1", "2"));
        GradedAttempt ex2 = attempt(2L, 10L, T1, q(2L, "A", "0", "2"));
        GradedAttempt otherLesson = attempt(3L, 20L, T1, q(3L, "B", "1", "1"));

        MasteryReport report = MasteryCalculator.calculate(List.of(ex1, ex2, otherLesson));

        assertThat(report.lessons()).hasSize(2);
        assertThat(report.lessons().get(0).lessonId()).isEqualTo(10L);
        assertThat(report.lessons().get(0).ratio()).isEqualTo(0.25);
        assertThat(report.lessons().get(0).level()).isEqualTo(MasteryLevel.WEAK);
        // Bài 20 chỉ có 1 câu → chưa đủ dữ liệu, xếp cuối
        assertThat(report.lessons().get(1).level()).isEqualTo(MasteryLevel.NOT_ENOUGH_DATA);
    }

    @Test
    void skipsUngradedOrZeroScoreQuestions() {
        GradedAttempt a = attempt(1L, 10L, T1,
                q(1L, "A", null, "1"), q(2L, "A", "1", "0"), q(3L, "A", "1", "1"));

        assertThat(MasteryCalculator.calculate(List.of(a)).topics())
                .singleElement()
                .satisfies(t -> assertThat(t.questionCount()).isEqualTo(1));
    }

    @Test
    void sameTagInDifferentCoursesStaysSeparate() {
        GradedAttempt c1 = new GradedAttempt(1L, 10L, "Bài 1", 100L, "Khóa A", T1,
                List.of(q(1L, "SQL", "1", "1")));
        GradedAttempt c2 = new GradedAttempt(2L, 20L, "Bài 2", 200L, "Khóa B", T1,
                List.of(q(2L, "SQL", "0", "1")));

        assertThat(MasteryCalculator.calculate(List.of(c1, c2)).topics())
                .extracting(TopicMastery::courseId)
                .containsExactlyInAnyOrder(100L, 200L);
    }

    @Test
    void emptyInputGivesEmptyReport() {
        MasteryReport report = MasteryCalculator.calculate(List.of());
        assertThat(report.topics()).isEmpty();
        assertThat(report.lessons()).isEmpty();
    }

    private static GradedAttempt attempt(Long exerciseId, Long lessonId, Instant at, QuestionScore... questions) {
        return new GradedAttempt(exerciseId, lessonId, "Bài " + lessonId, 100L, "Khóa A", at, List.of(questions));
    }

    private static QuestionScore q(Long id, String tag, String earned, String max) {
        return new QuestionScore(id, tag, earned == null ? null : new BigDecimal(earned), new BigDecimal(max));
    }
}
