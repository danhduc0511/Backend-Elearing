package vn.elearning.backend_elearing.skiptests.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules.Reason;

import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class SkipTestRulesTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    @Test
    void doneAndProvenComeBeforeQuestionCount() {
        assertThat(SkipTestRules.evaluate(true, true, 0, null, NOW).reason()).isEqualTo(Reason.LESSON_DONE);
        assertThat(SkipTestRules.evaluate(false, true, 0, null, NOW).reason()).isEqualTo(Reason.ALREADY_PROVEN);
    }

    @Test
    void needsAtLeastThreeQuestions() {
        assertThat(SkipTestRules.evaluate(false, false, 2, null, NOW).reason()).isEqualTo(Reason.NOT_ENOUGH_QUESTIONS);
        assertThat(SkipTestRules.evaluate(false, false, 3, null, NOW).available()).isTrue();
    }

    @Test
    void failedTestBlocksForTwentyFourHours() {
        Instant failedAt = NOW.minusSeconds(23 * 3600);
        var blocked = SkipTestRules.evaluate(false, false, 5, failedAt, NOW);
        assertThat(blocked.reason()).isEqualTo(Reason.COOLDOWN);
        assertThat(blocked.retryAt()).isEqualTo(failedAt.plusSeconds(24 * 3600));

        assertThat(SkipTestRules.evaluate(false, false, 5, NOW.minusSeconds(24 * 3600), NOW).available()).isTrue();
    }

    @Test
    void pickTakesAtMostTenDistinctQuestions() {
        List<Integer> bank = IntStream.rangeClosed(1, 25).boxed().toList();
        List<Integer> picked = SkipTestRules.pick(bank, new Random(7));
        assertThat(picked).hasSize(10).doesNotHaveDuplicates().allMatch(bank::contains);

        assertThat(SkipTestRules.pick(List.of(1, 2, 3), new Random(7))).containsExactlyInAnyOrder(1, 2, 3);
    }

    @Test
    void passesAtEightyPercent() {
        assertThat(SkipTestRules.passed(8, 10)).isTrue();
        assertThat(SkipTestRules.passed(7, 10)).isFalse();
        assertThat(SkipTestRules.passed(3, 4)).isFalse();  // 75%
        assertThat(SkipTestRules.passed(4, 5)).isTrue();   // 80%
        assertThat(SkipTestRules.passed(0, 0)).isFalse();
    }
}
