package vn.elearning.backend_elearing.selfstudy.service.rule;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;
import vn.elearning.backend_elearing.selfstudy.service.model.NewItem;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.elearning.backend_elearing.exercises.enums.ExerciseType.CODING;
import static vn.elearning.backend_elearing.exercises.enums.ExerciseType.MULTIPLE_CHOICE;
import static vn.elearning.backend_elearing.selfstudy.service.rule.Fixture.TODAY;
import static vn.elearning.backend_elearing.selfstudy.service.rule.Fixture.daysAgo;

class ForgettingSchedulerTest {

    private static final java.time.Instant SINCE = Fixture.NOW.minus(30, java.time.temporal.ChronoUnit.DAYS);

    @Test
    void stageZeroDueByFirstScore() {
        // Ví dụ spec: hôm qua Bài 6 được 48%, hôm kia Bài 5 được 74%, hôm kia Bài 4 được 90%
        StudySnapshot s = new Fixture().course(1, 4, 5, 6)
                .attempt(60, 6, MULTIPLE_CHOICE, 48, daysAgo(1))
                .attempt(50, 5, MULTIPLE_CHOICE, 74, daysAgo(2))
                .attempt(40, 4, MULTIPLE_CHOICE, 90, daysAgo(2))
                .snapshot();

        List<NewItem> items = ForgettingScheduler.stageZero(s, List.of(), List.of(), SINCE);

        assertThat(items).extracting(NewItem::lessonId, NewItem::dueDate).containsExactly(
                org.assertj.core.groups.Tuple.tuple(4L, TODAY.plusDays(1)),
                org.assertj.core.groups.Tuple.tuple(5L, TODAY),
                org.assertj.core.groups.Tuple.tuple(6L, TODAY));
        assertThat(items).allMatch(i -> i.reason() == ReviewReason.FORGETTING && i.stage() == 0);
    }

    @Test
    void stageZeroUsesFirstAttemptAndSkipsExistingOrOpenGap() {
        Fixture f = new Fixture().course(1, 4, 5, 6)
                .attempt(40, 4, CODING, 30, daysAgo(3))
                .attempt(40, 4, CODING, 95, daysAgo(1))
                .attempt(50, 5, CODING, 70, daysAgo(1))
                .attempt(60, 6, CODING, 70, daysAgo(1));
        ReviewItem oldForgetting = f.item(5, ReviewReason.FORGETTING, 1, TODAY, ReviewStatus.DONE);
        NewItem gap = new NewItem(6L, ReviewReason.KNOWLEDGE_GAP, 0, TODAY, null);

        List<NewItem> items = ForgettingScheduler.stageZero(f.snapshot(), List.of(oldForgetting), List.of(gap), SINCE);

        assertThat(items).singleElement().satisfies(i -> {
            assertThat(i.lessonId()).isEqualTo(4L);
            assertThat(i.dueDate()).isEqualTo(daysAgo(2)); // 30% lần đầu → +1 ngày
        });
    }

    @Test
    void stageZeroIgnoresFirstAttemptOutsideWindow() {
        StudySnapshot s = new Fixture().course(1, 4).attempt(40, 4, CODING, 50, daysAgo(40)).snapshot();
        assertThat(ForgettingScheduler.stageZero(s, List.of(), List.of(), SINCE)).isEmpty();
    }

    @Test
    void retakeAtLeast80AfterDueMovesToNextStage() {
        Fixture f = new Fixture().course(1, 4)
                .attempt(40, 4, CODING, 50, daysAgo(3))
                .attempt(40, 4, CODING, 85, daysAgo(1));
        ReviewItem item = f.pending(4, ReviewReason.FORGETTING, daysAgo(2));

        List<NewItem> next = ForgettingScheduler.applyRetakes(f.snapshot(), List.of(item));

        assertThat(item.getStatus()).isEqualTo(ReviewStatus.DONE);
        assertThat(next).singleElement().satisfies(n -> {
            assertThat(n.stage()).isEqualTo(1);
            assertThat(n.dueDate()).isEqualTo(daysAgo(1).plusDays(7));
        });
    }

    @Test
    void retakeBelow80IsRescheduledNextDay() {
        Fixture f = new Fixture().course(1, 4)
                .attempt(40, 4, CODING, 50, daysAgo(3))
                .attempt(40, 4, CODING, 70, daysAgo(1));
        ReviewItem item = f.pending(4, ReviewReason.FORGETTING, daysAgo(2));

        assertThat(ForgettingScheduler.applyRetakes(f.snapshot(), List.of(item))).isEmpty();
        assertThat(item.isPending()).isTrue();
        assertThat(item.getDueDate()).isEqualTo(TODAY);
    }

    @Test
    void attemptBeforeDueDoesNotCount() {
        Fixture f = new Fixture().course(1, 4).attempt(40, 4, CODING, 95, daysAgo(3));
        ReviewItem item = f.pending(4, ReviewReason.FORGETTING, TODAY);

        assertThat(ForgettingScheduler.applyRetakes(f.snapshot(), List.of(item))).isEmpty();
        assertThat(item.isPending()).isTrue();
        assertThat(item.getDueDate()).isEqualTo(TODAY);
    }

    @Test
    void stagesFollow7_14_30ThenEnd() {
        Fixture f = new Fixture();
        assertThat(ForgettingScheduler.next(f.item(4, ReviewReason.FORGETTING, 0, TODAY, ReviewStatus.DONE), TODAY))
                .hasValueSatisfying(n -> assertThat(n.dueDate()).isEqualTo(TODAY.plusDays(7)));
        assertThat(ForgettingScheduler.next(f.item(4, ReviewReason.FORGETTING, 1, TODAY, ReviewStatus.DONE), TODAY))
                .hasValueSatisfying(n -> assertThat(n.dueDate()).isEqualTo(TODAY.plusDays(14)));
        assertThat(ForgettingScheduler.next(f.item(4, ReviewReason.FORGETTING, 2, TODAY, ReviewStatus.DONE), TODAY))
                .hasValueSatisfying(n -> assertThat(n.dueDate()).isEqualTo(TODAY.plusDays(30)));
        assertThat(ForgettingScheduler.next(f.item(4, ReviewReason.FORGETTING, 3, TODAY, ReviewStatus.DONE), TODAY))
                .isEmpty();
    }
}
