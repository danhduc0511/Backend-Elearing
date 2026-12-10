package vn.elearning.backend_elearing.personalization.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.personalization.enums.LessonStatus;
import vn.elearning.backend_elearing.personalization.enums.NextStepType;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.CourseInfo;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.LessonInfo;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.NextStep;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.Practice;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.Preferences;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.Progress;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class NextStepPlannerTest {

    private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-02T00:00:00Z");
    private static final Instant T3 = Instant.parse("2026-12-03T00:00:00Z");
    private static final Preferences NO_PREFS = new Preferences(Set.of(), CourseLevel.BEGINNER);

    // Khóa 1: bài 11 → 12 → 13 → 14
    private final CourseInfo course1 = course(1L, 100L, CourseLevel.INTERMEDIATE, 11L, 12L, 13L, 14L);

    @Test
    void ordersReviewThenContinueThenNextThenPractice() {
        Map<Long, Progress> progress = Map.of(
                11L, new Progress(true, T1),
                12L, new Progress(false, T2));

        List<NextStep> steps = NextStepPlanner.plan(List.of(course1), progress,
                Map.of(11L, 0.25), List.of(new Practice(900L, "Bài tập 1", 11L)), NO_PREFS);

        assertThat(steps).extracting(NextStep::type).containsExactly(
                NextStepType.REVIEW, NextStepType.CONTINUE, NextStepType.NEXT_LESSON, NextStepType.PRACTICE);
        assertThat(steps).extracting(NextStep::lessonId).containsExactly(11L, 12L, 13L, 11L);
        assertThat(steps.get(0).reason()).contains("25%");
        assertThat(steps.get(3).exerciseId()).isEqualTo(900L);
    }

    @Test
    void fixMistakesComesAfterReviewWhenEnoughOpenMistakes() {
        Map<Long, Progress> progress = Map.of(
                11L, new Progress(true, T1),
                12L, new Progress(false, T2));

        List<NextStep> steps = NextStepPlanner.plan(List.of(course1), progress,
                Map.of(11L, 0.25), List.of(), NO_PREFS, Map.of(course1.courseId(), 3L));

        assertThat(steps).extracting(NextStep::type).containsExactly(
                NextStepType.REVIEW, NextStepType.FIX_MISTAKES, NextStepType.CONTINUE, NextStepType.NEXT_LESSON);
        NextStep fix = steps.get(1);
        assertThat(fix.courseId()).isEqualTo(course1.courseId());
        assertThat(fix.lessonId()).isNull();
        assertThat(fix.reason()).contains("3 câu");
    }

    @Test
    void provenLessonsAreSkipped_andSkipTestSuggestedForNextLesson() {
        Map<Long, Progress> progress = Map.of(11L, new Progress(true, T1));
        var skips = new NextStepPlanner.Skips(Set.of(12L), Set.of(13L));

        List<NextStep> steps = NextStepPlanner.plan(List.of(course1), progress, Map.of(), List.of(), NO_PREFS,
                Map.of(), skips);

        assertThat(steps).extracting(NextStep::type)
                .containsExactly(NextStepType.NEXT_LESSON, NextStepType.SKIP_TEST);
        assertThat(steps).extracting(NextStep::lessonId).containsExactly(13L, 13L);
        assertThat(NextStepPlanner.lessonStatuses(course1, progress, Set.of(), Set.of(12L)))
                .containsExactly(Map.entry(11L, LessonStatus.DONE), Map.entry(12L, LessonStatus.PROVEN),
                        Map.entry(13L, LessonStatus.NEXT), Map.entry(14L, LessonStatus.TODO));
    }

    @Test
    void weakAndDoneBeatProven_andProvenInProgressIsNotContinued() {
        Map<Long, Progress> progress = Map.of(11L, new Progress(true, T1), 12L, new Progress(false, T2));

        List<NextStep> steps = NextStepPlanner.plan(List.of(course1), progress, Map.of(11L, 0.2), List.of(),
                NO_PREFS, Map.of(), new NextStepPlanner.Skips(Set.of(11L, 12L), Set.of()));

        assertThat(steps).extracting(NextStep::type).containsExactly(NextStepType.REVIEW, NextStepType.NEXT_LESSON);
        assertThat(NextStepPlanner.lessonStatuses(course1, progress, Set.of(11L), Set.of(11L, 12L)))
                .containsEntry(11L, LessonStatus.WEAK)
                .containsEntry(12L, LessonStatus.PROVEN);
    }

    @Test
    void noFixMistakesBelowThreshold() {
        List<NextStep> steps = NextStepPlanner.plan(List.of(course1), Map.of(), Map.of(), List.of(), NO_PREFS,
                Map.of(course1.courseId(), (long) NextStepPlanner.MIN_OPEN_MISTAKES - 1));

        assertThat(steps).extracting(NextStep::type).doesNotContain(NextStepType.FIX_MISTAKES);
    }

    @Test
    void atMostOneContinuePerCourse_latestUpdatedWins() {
        Map<Long, Progress> progress = Map.of(
                11L, new Progress(false, T1),
                12L, new Progress(false, T3));

        List<NextStep> steps = NextStepPlanner.plan(List.of(course1), progress, Map.of(), List.of(), NO_PREFS);

        assertThat(steps).filteredOn(s -> s.type() == NextStepType.CONTINUE)
                .singleElement()
                .satisfies(s -> assertThat(s.lessonId()).isEqualTo(12L));
        assertThat(steps).filteredOn(s -> s.type() == NextStepType.NEXT_LESSON)
                .singleElement()
                .satisfies(s -> assertThat(s.lessonId()).isEqualTo(13L));
    }

    @Test
    void practiceOnlyForCompletedLessons() {
        Map<Long, Progress> progress = Map.of(11L, new Progress(false, T1));

        List<NextStep> steps = NextStepPlanner.plan(List.of(course1), progress, Map.of(),
                List.of(new Practice(900L, "Bài tập 1", 11L)), NO_PREFS);

        assertThat(steps).extracting(NextStep::type).doesNotContain(NextStepType.PRACTICE);
    }

    @Test
    void interestAndLevelBonusesRaisePriority() {
        CourseInfo course2 = course(2L, 200L, CourseLevel.BEGINNER, 21L);
        Preferences prefs = new Preferences(Set.of(200L), CourseLevel.BEGINNER);

        List<NextStep> steps = NextStepPlanner.plan(List.of(course1, course2), Map.of(), Map.of(), List.of(), prefs);

        // Cả hai là NEXT_LESSON; khóa 2 thuộc danh mục quan tâm (+10) và đúng trình độ (+5)
        assertThat(steps.get(0).courseId()).isEqualTo(2L);
        assertThat(steps.get(0).priority()).isEqualTo(60 + 10 + 5);
        assertThat(steps.get(1).priority()).isEqualTo(60);
    }

    @Test
    void samePriority_recentlyActiveCourseFirst() {
        CourseInfo course2 = course(2L, 200L, CourseLevel.INTERMEDIATE, 21L, 22L);
        Map<Long, Progress> progress = Map.of(
                11L, new Progress(true, T1),
                21L, new Progress(true, T3));

        List<NextStep> steps = NextStepPlanner.plan(List.of(course1, course2), progress, Map.of(), List.of(), NO_PREFS);

        assertThat(steps).extracting(NextStep::courseId).containsExactly(2L, 1L);
    }

    @Test
    void finishedCourseHasNoNextLesson() {
        CourseInfo small = course(3L, 300L, CourseLevel.BEGINNER, 31L);

        List<NextStep> steps = NextStepPlanner.plan(List.of(small),
                Map.of(31L, new Progress(true, T1)), Map.of(), List.of(), NO_PREFS);

        assertThat(steps).isEmpty();
    }

    @Test
    void lessonStatuses_weakOverridesDone_andMarksNext() {
        Map<Long, Progress> progress = Map.of(
                11L, new Progress(true, T1),
                12L, new Progress(true, T1),
                13L, new Progress(false, T2));

        Map<Long, LessonStatus> statuses = NextStepPlanner.lessonStatuses(course1, progress, Set.of(11L));

        assertThat(statuses).containsExactly(
                Map.entry(11L, LessonStatus.WEAK),
                Map.entry(12L, LessonStatus.DONE),
                Map.entry(13L, LessonStatus.IN_PROGRESS),
                Map.entry(14L, LessonStatus.NEXT));
    }

    private static CourseInfo course(Long id, Long categoryId, CourseLevel level, Long... lessonIds) {
        List<LessonInfo> lessons = java.util.Arrays.stream(lessonIds)
                .map(l -> new LessonInfo(l, "Bài " + l, id * 10, "Chương 1"))
                .toList();
        return new CourseInfo(id, "Khóa " + id, categoryId, level, lessons);
    }
}
