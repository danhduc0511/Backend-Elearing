package vn.elearning.backend_elearing.personalization.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.personalization.dto.response.JourneyResponse;
import vn.elearning.backend_elearing.personalization.dto.response.JourneyResponse.Event;
import vn.elearning.backend_elearing.personalization.enums.JourneyEventType;
import vn.elearning.backend_elearing.personalization.service.JourneyBuilder.ExercisePass;
import vn.elearning.backend_elearing.personalization.service.JourneyBuilder.LessonRef;
import vn.elearning.backend_elearing.personalization.service.JourneyBuilder.SkipPass;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.elearning.backend_elearing.personalization.enums.JourneyEventType.*;

class JourneyBuilderTest {

    private static final Instant T0 = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-02T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-03T00:00:00Z");
    private static final Instant T3 = Instant.parse("2026-12-04T00:00:00Z");

    // Chương 100: bài 11, 12; chương 200: bài 21
    private static final List<LessonRef> LESSONS = List.of(
            new LessonRef(11L, "Truy vấn", 100L, "Chương 1"),
            new LessonRef(12L, "Chỉ mục", 100L, "Chương 1"),
            new LessonRef(21L, "Giao dịch", 200L, "Chương 2"));

    @Test
    void nothingLearned_onlyEnrolled() {
        JourneyResponse r = JourneyBuilder.build("Khóa SQL", T0, LESSONS, Map.of(), List.of(), List.of(), 20);

        assertThat(r.events()).extracting(Event::type).containsExactly(ENROLLED);
        assertThat(r.events().get(0).title()).isEqualTo("Khóa SQL");
        assertThat(r.summary()).isEqualTo(new JourneyResponse.Summary(0, 0, 0, 0));
    }

    @Test
    void chapterCompletedAtLatestLesson_newestFirst_bigMilestoneOnTop() {
        JourneyResponse r = JourneyBuilder.build("Khóa SQL", T0, LESSONS,
                Map.of(11L, T1, 12L, T2), List.of(), List.of(), 20);

        assertThat(r.events()).extracting(Event::type)
                .containsExactly(CHAPTER_COMPLETED, LESSON_COMPLETED, LESSON_COMPLETED, ENROLLED);
        assertThat(r.events().get(0).at()).isEqualTo(T2);
        assertThat(r.events().get(0).chapterId()).isEqualTo(100L);
        assertThat(r.summary().chaptersCompleted()).isEqualTo(1);
        assertThat(r.summary().lessonsCompleted()).isEqualTo(2);
    }

    @Test
    void courseCompleted_whenEveryLessonDone() {
        JourneyResponse r = JourneyBuilder.build("Khóa SQL", T0, LESSONS,
                Map.of(11L, T1, 12L, T1, 21L, T3), List.of(), List.of(), 20);

        assertThat(r.events()).extracting(Event::type).startsWith(COURSE_COMPLETED, CHAPTER_COMPLETED,
                LESSON_COMPLETED);
        assertThat(r.events().get(0).at()).isEqualTo(T3);
        assertThat(r.summary().chaptersCompleted()).isEqualTo(2);
    }

    @Test
    void provenLessonDoesNotCompleteChapter_butIsAMilestone() {
        JourneyResponse r = JourneyBuilder.build("Khóa SQL", T0, LESSONS, Map.of(11L, T1), List.of(),
                List.of(new SkipPass(12L, 8, 10, T2)), 20);

        assertThat(r.events()).extracting(Event::type).containsExactly(SKIP_TEST_PASSED, LESSON_COMPLETED, ENROLLED);
        assertThat(r.events().get(0).score()).isEqualByComparingTo("8");
        assertThat(r.summary().lessonsProven()).isEqualTo(1);
        assertThat(r.summary().chaptersCompleted()).isZero();
    }

    @Test
    void exercisePass_carriesScoreAndLesson_ignoresUnknownLesson() {
        JourneyResponse r = JourneyBuilder.build("Khóa SQL", T0, LESSONS, Map.of(), List.of(
                new ExercisePass(7L, 21L, "Bài tập giao dịch", new BigDecimal("8"), BigDecimal.TEN, T1),
                new ExercisePass(8L, 99L, "Bài khác", BigDecimal.TEN, BigDecimal.TEN, T2)), List.of(), 20);

        assertThat(r.events()).extracting(Event::type).containsExactly(EXERCISE_PASSED, ENROLLED);
        Event pass = r.events().get(0);
        assertThat(pass.chapterId()).isEqualTo(200L);
        assertThat(pass.lessonId()).isEqualTo(21L);
        assertThat(pass.exerciseId()).isEqualTo(7L);
        assertThat(r.summary().exercisesPassed()).isEqualTo(1);
    }

    @Test
    void limitKeepsNewest_summaryCountsAll() {
        JourneyResponse r = JourneyBuilder.build("Khóa SQL", T0, LESSONS,
                Map.of(11L, T1, 21L, T2), List.of(), List.of(), 1);

        assertThat(r.events()).extracting(Event::type).containsExactly(CHAPTER_COMPLETED);
        assertThat(r.events().get(0).chapterId()).isEqualTo(200L);
        assertThat(r.summary().lessonsCompleted()).isEqualTo(2);
    }
}
