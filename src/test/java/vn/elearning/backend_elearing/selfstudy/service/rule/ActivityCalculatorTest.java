package vn.elearning.backend_elearing.selfstudy.service.rule;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.selfstudy.dto.response.ActivityResponse;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ActivityCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

    @Test
    void streakCountsToYesterdayWhenTodayEmpty() {
        ActivityResponse r = ActivityCalculator.calculate(
                List.of(TODAY.minusDays(1), TODAY.minusDays(2)), List.of(TODAY.minusDays(3)), TODAY);

        assertThat(r.currentStreak()).isEqualTo(3);
        assertThat(r.today().completedLessons()).isZero();
    }

    @Test
    void streakBreaksOnMissingDayAndLongestKept() {
        List<LocalDate> lessons = List.of(
                LocalDate.of(2026, 11, 28), LocalDate.of(2026, 11, 29), LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 12, 1), TODAY, TODAY);
        ActivityResponse r = ActivityCalculator.calculate(lessons, List.of(TODAY, TODAY.minusDays(1)), TODAY);

        assertThat(r.currentStreak()).isEqualTo(2);
        assertThat(r.longestStreak()).isEqualTo(4);
        assertThat(r.today().completedLessons()).isEqualTo(2);
        assertThat(r.today().submissions()).isEqualTo(1);
        assertThat(r.month()).isEqualTo("2026-12");
        assertThat(r.activeDays()).containsExactly(LocalDate.of(2026, 12, 1), TODAY.minusDays(1), TODAY);
    }

    @Test
    void noActivity() {
        ActivityResponse r = ActivityCalculator.calculate(List.of(), List.of(), TODAY);
        assertThat(r.currentStreak()).isZero();
        assertThat(r.longestStreak()).isZero();
        assertThat(r.activeDays()).isEmpty();
    }
}
