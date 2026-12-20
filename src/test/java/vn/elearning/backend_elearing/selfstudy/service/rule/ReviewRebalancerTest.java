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
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

class ReviewRebalancerTest {

    @Test
    void twelveOverdueWithLimitFiveSpreadOverThreeDays() {
        Fixture f = new Fixture();
        List<ReviewItem> items = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            items.add(f.pending(100 + i, ReviewReason.FORGETTING, daysAgo(12 - i)));
        }

        List<ReviewItem> moved = ReviewRebalancer.rebalance(items, TODAY, 5, Set.of(), i -> 1L);

        assertThat(moved).hasSize(7);
        assertThat(countDue(items, TODAY)).isEqualTo(0);
        assertThat(items.stream().filter(i -> !i.getDueDate().isAfter(TODAY))).hasSize(5);
        assertThat(countDue(items, TODAY.plusDays(1))).isEqualTo(5);
        assertThat(countDue(items, TODAY.plusDays(2))).isEqualTo(2);
        // Quá hạn lâu nhất được giữ lại hôm nay
        assertThat(items.subList(0, 5)).allMatch(i -> i.getDueDate().isBefore(TODAY));
    }

    @Test
    void priorityThenGoalBonusDecideWhatStays() {
        Fixture f = new Fixture();
        ReviewItem forgetting = f.pending(1, ReviewReason.FORGETTING, daysAgo(5));
        ReviewItem practice = f.pending(2, ReviewReason.PRACTICE_GAP, TODAY);
        ReviewItem gapOther = f.pending(3, ReviewReason.KNOWLEDGE_GAP, TODAY);
        ReviewItem practiceGoal = f.pending(4, ReviewReason.PRACTICE_GAP, TODAY);
        List<ReviewItem> items = List.of(forgetting, practice, gapOther, practiceGoal);
        Function<ReviewItem, Long> sameCourse = i -> i.lessonId() == 4 ? 9L : 1L;

        ReviewRebalancer.rebalance(items, TODAY, 2, Set.of(9L), sameCourse);

        // Khóa 9 giữ 1 chỗ (practiceGoal), chỗ còn lại cho hổng nền
        assertThat(gapOther.getDueDate()).isEqualTo(TODAY);
        assertThat(practiceGoal.getDueDate()).isEqualTo(TODAY);
        assertThat(practice.getDueDate()).isEqualTo(TODAY.plusDays(1));
        assertThat(forgetting.getDueDate()).isEqualTo(TODAY.plusDays(1));
    }

    @Test
    void eachCourseKeepsOneSlotToday() {
        // 4 khóa, limit 5: mỗi khóa 1 việc + 1 việc ưu tiên cao nhất còn lại
        Fixture f = new Fixture();
        List<ReviewItem> items = new ArrayList<>();
        Map<Long, Long> courseOfLesson = new java.util.HashMap<>();
        long lesson = 1;
        for (long course = 1; course <= 4; course++) {
            int count = course == 1 ? 5 : 1;
            for (int i = 0; i < count; i++) {
                ReviewReason reason = course == 1 ? ReviewReason.KNOWLEDGE_GAP : ReviewReason.FORGETTING;
                items.add(f.pending(lesson, reason, TODAY));
                courseOfLesson.put(lesson++, course);
            }
        }

        ReviewRebalancer.rebalance(items, TODAY, 5, Set.of(), i -> courseOfLesson.get(i.lessonId()));

        List<ReviewItem> today = items.stream().filter(i -> i.getDueDate().equals(TODAY)).toList();
        assertThat(today).hasSize(5);
        assertThat(today.stream().map(i -> courseOfLesson.get(i.lessonId())).distinct()).hasSize(4);
        assertThat(today.stream().filter(i -> courseOfLesson.get(i.lessonId()) == 1L)).hasSize(2);
    }

    @Test
    void movedItemsRespectItemsAlreadyBookedOnLaterDays() {
        Fixture f = new Fixture();
        List<ReviewItem> items = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            items.add(f.pending(10 + i, ReviewReason.FORGETTING, TODAY));
        }
        items.add(f.pending(20, ReviewReason.FORGETTING, TODAY.plusDays(1)));
        items.add(f.pending(21, ReviewReason.FORGETTING, TODAY.plusDays(1)));

        ReviewRebalancer.rebalance(items, TODAY, 2, Set.of(), i -> 1L);

        assertThat(countDue(items, TODAY)).isEqualTo(2);
        assertThat(countDue(items, TODAY.plusDays(1))).isEqualTo(2);
        assertThat(countDue(items, TODAY.plusDays(2))).isEqualTo(1);
    }

    @Test
    void nothingMovesWithinLimit() {
        Fixture f = new Fixture();
        List<ReviewItem> items = List.of(f.pending(1, ReviewReason.FORGETTING, daysAgo(3)));
        assertThat(ReviewRebalancer.rebalance(items, TODAY, 5, Set.of(), i -> 1L)).isEmpty();
        assertThat(items.get(0).getDueDate()).isEqualTo(daysAgo(3));
    }

    private static long countDue(List<ReviewItem> items, LocalDate day) {
        return items.stream().filter(i -> i.getDueDate().equals(day)).count();
    }
}
