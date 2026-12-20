package vn.elearning.backend_elearing.selfstudy.service.model;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LessonScoresTest {

    private static Attempt attempt(long exercise, ExerciseType type, String score, String max, long second) {
        return new Attempt(exercise, 1L, type, score == null ? null : new BigDecimal(score),
                max == null ? null : new BigDecimal(max), Instant.ofEpochSecond(second));
    }

    @Test
    void averagesLatestAttemptOfEachExercise() {
        LessonScores scores = new LessonScores(List.of(
                attempt(1, ExerciseType.CODING, "2", "10", 1),
                attempt(1, ExerciseType.CODING, "8", "10", 5),   // lần mới nhất bài 1: 80%
                attempt(2, ExerciseType.MULTIPLE_CHOICE, "4", "10", 3), // bài 2: 40%
                attempt(3, ExerciseType.ESSAY, "5", "0", 4),     // điểm tối đa 0: bỏ
                attempt(4, ExerciseType.ESSAY, null, "10", 4)));  // chưa có điểm: bỏ

        assertThat(scores.lessonPercent(1L).getAsDouble()).isCloseTo(0.6, within(1e-9));
        assertThat(scores.codingPercent(1L).getAsDouble()).isCloseTo(0.8, within(1e-9));
        assertThat(scores.quizPercent(1L).getAsDouble()).isCloseTo(0.4, within(1e-9));
        assertThat(scores.first(1L).orElseThrow().exerciseId()).isEqualTo(1L);
        assertThat(scores.attemptsOfExercise(1L)).hasSize(2);
        assertThat(scores.lessonPercent(99L)).isEmpty();
    }
}
