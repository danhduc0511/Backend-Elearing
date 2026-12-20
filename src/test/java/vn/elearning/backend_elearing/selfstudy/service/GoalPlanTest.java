package vn.elearning.backend_elearing.selfstudy.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class GoalPlanTest {

    private static final LocalDate START = LocalDate.of(2026, 12, 1);
    private static final LocalDate TARGET = LocalDate.of(2026, 12, 31); // 30 ngày

    @Test
    void noTargetDateMeansNoPlan() {
        assertThat(GoalPlan.expectedLessons(START, 0, null, 84, START.plusDays(5))).isNull();
    }

    @Test
    void spreadsRemainingLessonsEvenlyAndRoundsDown() {
        // 10 đã xong, còn 74 bài trong 30 ngày; qua 20 ngày: 10 + 74*20/30 = 59.33
        assertThat(GoalPlan.expectedLessons(START, 10, TARGET, 84, START.plusDays(20))).isEqualTo(59);
    }

    @Test
    void startDayExpectsOnlyWhatWasDone() {
        assertThat(GoalPlan.expectedLessons(START, 10, TARGET, 84, START)).isEqualTo(10);
    }

    @Test
    void onOrAfterTargetExpectsEverything() {
        assertThat(GoalPlan.expectedLessons(START, 10, TARGET, 84, TARGET)).isEqualTo(84);
        assertThat(GoalPlan.expectedLessons(START, 10, TARGET, 84, TARGET.plusDays(3))).isEqualTo(84);
        assertThat(GoalPlan.expectedLessons(START, 0, START, 84, START)).isEqualTo(84);
    }

    @Test
    void startCompletedIsCappedByTotal() {
        // Khóa bớt bài sau khi đặt kế hoạch
        assertThat(GoalPlan.expectedLessons(START, 90, TARGET, 84, START.plusDays(1))).isEqualTo(84);
    }

    @Test
    void percentRoundsDownAndHandlesEmpty() {
        assertThat(GoalPlan.percent(44, 84)).isEqualTo(52);
        assertThat(GoalPlan.percent(0, 0)).isZero();
    }
}
