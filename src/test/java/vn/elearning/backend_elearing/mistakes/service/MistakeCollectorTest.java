package vn.elearning.backend_elearing.mistakes.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.mistakes.enums.MistakeStatus;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Attempt;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Mistake;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Source;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.elearning.backend_elearing.mistakes.MistakeFixtures.choice;
import static vn.elearning.backend_elearing.mistakes.MistakeFixtures.essay;

class MistakeCollectorTest {

    private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-02T00:00:00Z");
    private static final Instant T3 = Instant.parse("2026-12-03T00:00:00Z");

    @Test
    void wrongChoiceIsOpenMistake() {
        List<Mistake> mistakes = MistakeCollector.collect(
                List.of(exercise(T1, choice(1, false), choice(2, true))), Map.of(1L, "JOIN"));

        assertThat(mistakes).singleElement().satisfies(m -> {
            assertThat(m.questionId()).isEqualTo(1L);
            assertThat(m.status()).isEqualTo(MistakeStatus.OPEN);
            assertThat(m.tag()).isEqualTo("JOIN");
            assertThat(m.wrongCount()).isEqualTo(1);
            assertThat(m.lessonId()).isEqualTo(5L);
            assertThat(m.lastWrongAt()).isEqualTo(T1);
        });
    }

    @Test
    void latestAttemptDecidesStatusRegardlessOfInputOrder() {
        List<Mistake> fixed = MistakeCollector.collect(
                List.of(exercise(T2, choice(1, true)), exercise(T1, choice(1, false))), Map.of());
        assertThat(fixed).singleElement().satisfies(m -> {
            assertThat(m.status()).isEqualTo(MistakeStatus.FIXED);
            assertThat(m.attemptCount()).isEqualTo(2);
            assertThat(m.lastWrongAt()).isEqualTo(T1);
        });

        List<Mistake> reopened = MistakeCollector.collect(
                List.of(exercise(T1, choice(1, false)), exercise(T2, choice(1, true)), exercise(T3, choice(1, false))),
                Map.of());
        assertThat(reopened).singleElement().satisfies(m -> {
            assertThat(m.status()).isEqualTo(MistakeStatus.OPEN);
            assertThat(m.wrongCount()).isEqualTo(2);
            assertThat(m.lastWrongAt()).isEqualTo(T3);
        });
    }

    @Test
    void correctPracticeFixesMistakeButKeepsLessonFromExercise() {
        List<Mistake> mistakes = MistakeCollector.collect(
                List.of(exercise(T1, choice(1, false)), practice(T2, choice(1, true))), Map.of());

        assertThat(mistakes).singleElement().satisfies(m -> {
            assertThat(m.status()).isEqualTo(MistakeStatus.FIXED);
            assertThat(m.lessonId()).isEqualTo(5L);
        });
    }

    @Test
    void essayBelowSixtyPercentIsMistake() {
        List<Mistake> mistakes = MistakeCollector.collect(
                List.of(exercise(T1, essay(1, "5.9", "10"), essay(2, "6", "10"))), Map.of());

        assertThat(mistakes).extracting(Mistake::questionId).containsExactly(1L);
    }

    @Test
    void ungradedAndZeroScoreQuestionsAreIgnored() {
        List<Mistake> mistakes = MistakeCollector.collect(
                List.of(exercise(T1, choice(1, null), essay(2, null, "10"), essay(3, "0", "0"))), Map.of());

        assertThat(mistakes).isEmpty();
    }

    @Test
    void blankTagGoesToUntagged() {
        List<Mistake> mistakes = MistakeCollector.collect(List.of(exercise(T1, choice(1, false))), Map.of());

        assertThat(mistakes.get(0).tag()).isEqualTo(MasteryCalculator.UNTAGGED);
    }

    @Test
    void openFirstThenMostRecent() {
        List<Mistake> mistakes = MistakeCollector.collect(List.of(
                exercise(T1, choice(1, false), choice(2, false), choice(3, false)),
                exercise(T2, choice(2, false)),
                exercise(T3, choice(3, true))), Map.of());

        assertThat(mistakes).extracting(Mistake::questionId).containsExactly(2L, 1L, 3L);
        assertThat(MistakeCollector.openCountByCourse(mistakes)).containsExactly(Map.entry(1L, 2L));
    }

    private static Attempt exercise(Instant at, SnapshotQuestion... questions) {
        return new Attempt(Source.EXERCISE, 1L, "Khóa SQL", 5L, "Bài JOIN", at, List.of(questions));
    }

    private static Attempt practice(Instant at, SnapshotQuestion... questions) {
        return new Attempt(Source.PRACTICE, 1L, "Khóa SQL", null, null, at, List.of(questions));
    }
}
