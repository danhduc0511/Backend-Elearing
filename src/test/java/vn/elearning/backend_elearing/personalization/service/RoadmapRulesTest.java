package vn.elearning.backend_elearing.personalization.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.course.enums.LessonType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.personalization.enums.ExerciseState;
import vn.elearning.backend_elearing.personalization.service.RoadmapRules.Attempt;
import vn.elearning.backend_elearing.personalization.service.RoadmapRules.ExerciseSummary;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RoadmapRulesTest {

    private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-02T00:00:00Z");
    private static final Instant T3 = Instant.parse("2026-12-03T00:00:00Z");

    @Test
    void watchedPercent_roundsAndCapsAt100() {
        assertThat(RoadmapRules.watchedPercent(LessonType.VIDEO, 1200, 540)).isEqualTo(45);
        assertThat(RoadmapRules.watchedPercent(LessonType.VIDEO, 600, 900)).isEqualTo(100);
        assertThat(RoadmapRules.watchedPercent(LessonType.VIDEO, 600, null)).isZero();
    }

    @Test
    void watchedPercent_isNullForReadingOrMissingDuration() {
        assertThat(RoadmapRules.watchedPercent(LessonType.DOCUMENT, 600, 300)).isNull();
        assertThat(RoadmapRules.watchedPercent(LessonType.VIDEO, 0, 300)).isNull();
        assertThat(RoadmapRules.watchedPercent(LessonType.VIDEO, null, 300)).isNull();
    }

    @Test
    void summarize_noAttempts_isNotStarted() {
        ExerciseSummary summary = RoadmapRules.summarize(List.of());

        assertThat(summary.state()).isEqualTo(ExerciseState.NOT_STARTED);
        assertThat(summary.attempts()).isZero();
        assertThat(summary.bestScore()).isNull();
    }

    @Test
    void summarize_pendingGrading_isPending() {
        ExerciseSummary summary = RoadmapRules.summarize(List.of(pending(T1)));

        assertThat(summary.state()).isEqualTo(ExerciseState.PENDING);
        assertThat(summary.lastSubmittedAt()).isEqualTo(T1);
    }

    @Test
    void summarize_belowThreshold_isAttempted_andAtThreshold_isPassed() {
        assertThat(RoadmapRules.summarize(List.of(graded("5.9", "10", T1))).state())
                .isEqualTo(ExerciseState.ATTEMPTED);
        assertThat(RoadmapRules.summarize(List.of(graded("6", "10", T1))).state())
                .isEqualTo(ExerciseState.PASSED);
    }

    @Test
    void summarize_resubmission_keepsFirstPassAndBestScore() {
        ExerciseSummary summary = RoadmapRules.summarize(List.of(
                graded("4", "10", T1), graded("7", "10", T2), graded("9", "10", T3)));

        assertThat(summary.state()).isEqualTo(ExerciseState.PASSED);
        assertThat(summary.firstPassed()).get().extracting(Attempt::submittedAt).isEqualTo(T2);
        assertThat(summary.bestScore()).isEqualByComparingTo("9");
        assertThat(summary.attempts()).isEqualTo(3);
        assertThat(summary.lastSubmittedAt()).isEqualTo(T3);
    }

    @Test
    void summarize_failedThenPending_isPending() {
        assertThat(RoadmapRules.summarize(List.of(graded("2", "10", T1), pending(T2))).state())
                .isEqualTo(ExerciseState.PENDING);
    }

    @Test
    void worst_prefersAttemptedThenPendingThenNotStarted() {
        assertThat(RoadmapRules.worst(List.of())).isNull();
        assertThat(RoadmapRules.worst(List.of(ExerciseState.PASSED, ExerciseState.PASSED)))
                .isEqualTo(ExerciseState.PASSED);
        assertThat(RoadmapRules.worst(List.of(ExerciseState.PASSED, ExerciseState.NOT_STARTED)))
                .isEqualTo(ExerciseState.NOT_STARTED);
        assertThat(RoadmapRules.worst(List.of(ExerciseState.NOT_STARTED, ExerciseState.PENDING)))
                .isEqualTo(ExerciseState.PENDING);
        assertThat(RoadmapRules.worst(List.of(ExerciseState.PENDING, ExerciseState.ATTEMPTED)))
                .isEqualTo(ExerciseState.ATTEMPTED);
    }

    @Test
    void percent_oneDecimal_zeroWhenEmpty() {
        assertThat(RoadmapRules.percent(1, 3)).isEqualTo(33.3);
        assertThat(RoadmapRules.percent(0, 0)).isZero();
    }

    private static Attempt graded(String score, String max, Instant at) {
        return new Attempt(1L, GradingStatus.GRADED, new BigDecimal(score), new BigDecimal(max), at);
    }

    private static Attempt pending(Instant at) {
        return new Attempt(1L, GradingStatus.PENDING, null, new BigDecimal("10"), at);
    }
}
