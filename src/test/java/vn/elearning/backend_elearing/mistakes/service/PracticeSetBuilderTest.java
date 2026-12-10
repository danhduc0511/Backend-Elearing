package vn.elearning.backend_elearing.mistakes.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.mistakes.service.PracticeSetBuilder.Candidate;
import vn.elearning.backend_elearing.mistakes.service.PracticeSetBuilder.Target;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class PracticeSetBuilderTest {

    @Test
    void openMistakesFirstThenSimilarEasierUnattempted() {
        List<Target> targets = List.of(
                new Target(1L, "JOIN", Difficulty.MEDIUM),
                new Target(2L, "INDEX", Difficulty.EASY));
        List<Candidate> bank = List.of(
                new Candidate(1L, "JOIN", Difficulty.MEDIUM),
                new Candidate(2L, "INDEX", Difficulty.EASY),
                new Candidate(10L, "JOIN", Difficulty.HARD),    // khó hơn trần MEDIUM
                new Candidate(11L, "JOIN", Difficulty.MEDIUM),
                new Candidate(12L, "JOIN", Difficulty.EASY),
                new Candidate(13L, "JOIN", Difficulty.EASY),    // đã từng làm
                new Candidate(14L, "INDEX", Difficulty.MEDIUM), // khó hơn trần EASY
                new Candidate(15L, "INDEX", Difficulty.EASY),
                new Candidate(16L, "VIEW", Difficulty.EASY));   // chủ đề khác

        List<Long> picked = PracticeSetBuilder.build(targets, bank, Set.of(1L, 2L, 13L), null);

        assertThat(picked).containsExactly(1L, 2L, 12L, 11L, 15L);
    }

    @Test
    void mistakeNotInBankIsSkippedButItsTopicStillFindsSimilar() {
        // Câu 1 đã xóa hoặc là tự luận nên không có trong bank
        List<Long> picked = PracticeSetBuilder.build(
                List.of(new Target(1L, "JOIN", null)),
                List.of(new Candidate(20L, "JOIN", Difficulty.HARD)),
                Set.of(1L), null);

        assertThat(picked).containsExactly(20L);
    }

    @Test
    void untaggedMistakesDoNotPullSimilarQuestions() {
        List<Long> picked = PracticeSetBuilder.build(
                List.of(new Target(1L, null, Difficulty.EASY)),
                List.of(new Candidate(1L, null, Difficulty.EASY), new Candidate(2L, " ", Difficulty.EASY)),
                Set.of(1L), null);

        assertThat(picked).containsExactly(1L);
    }

    @Test
    void tagFilterKeepsOnlyThatTopic() {
        List<Long> picked = PracticeSetBuilder.build(
                List.of(new Target(1L, "JOIN", Difficulty.EASY), new Target(2L, "INDEX", Difficulty.EASY)),
                List.of(new Candidate(1L, "JOIN", Difficulty.EASY), new Candidate(2L, "INDEX", Difficulty.EASY),
                        new Candidate(3L, "INDEX", Difficulty.EASY)),
                Set.of(1L, 2L), " INDEX ");

        assertThat(picked).containsExactly(2L, 3L);
    }

    @Test
    void capsAtTenQuestions() {
        List<Target> targets = new ArrayList<>();
        List<Candidate> bank = new ArrayList<>();
        LongStream.rangeClosed(1, 12).forEach(id -> {
            targets.add(new Target(id, "JOIN", Difficulty.EASY));
            bank.add(new Candidate(id, "JOIN", Difficulty.EASY));
        });

        assertThat(PracticeSetBuilder.build(targets, bank, Set.of(), null))
                .hasSize(PracticeSetBuilder.MAX_QUESTIONS)
                .startsWith(1L, 2L);
    }

    @Test
    void emptyWhenNothingToPractice() {
        assertThat(PracticeSetBuilder.build(List.of(), List.of(new Candidate(1L, "JOIN", Difficulty.EASY)),
                Set.of(), null)).isEmpty();
    }
}
