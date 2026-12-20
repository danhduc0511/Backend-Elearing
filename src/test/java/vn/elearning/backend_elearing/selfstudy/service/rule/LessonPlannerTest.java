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
import vn.elearning.backend_elearing.selfstudy.dto.response.TodayResponse.LessonPlan;
import vn.elearning.backend_elearing.selfstudy.dto.response.TodayResponse.PlannedLesson;

class LessonPlannerTest {

    @Test
    void targetFromRemainingLessonsAndDaysLeftRoundRobin() {
        // Còn 2 + 3 = 5 bài (bài 1 xong hôm nay), 3 ngày còn lại (tính cả hôm nay) → ⌈5/3⌉ = 2
        StudySnapshot s = new Fixture().course(1, 1, 2, 3).course(2, 21, 22, 23)
                .completed(1, TODAY)
                .goal(TODAY.plusDays(2), 5, 2, 1)
                .snapshot();

        LessonPlan plan = LessonPlanner.plan(s);

        assertThat(plan.target()).isEqualTo(2);
        assertThat(plan.completedToday()).isEqualTo(1);
        assertThat(plan.lessons()).extracting(l -> l.lesson().id()).containsExactly(21L);
    }

    @Test
    void targetIsClampedBetweenOneAndFive() {
        StudySnapshot many = new Fixture().course(1, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)
                .goal(TODAY, 5, 1).snapshot();
        assertThat(LessonPlanner.plan(many).target()).isEqualTo(5);
    }

    @Test
    void withoutGoalOneLessonPerActiveCourseUpToFour() {
        StudySnapshot s = new Fixture().course(1, 1, 2).course(2, 21).course(3, 31).course(4, 41).course(5, 51)
                .completed(1, daysAgo(3))
                .snapshot();

        LessonPlan plan = LessonPlanner.plan(s);

        assertThat(plan.target()).isEqualTo(4);
        assertThat(plan.lessons()).extracting(l -> l.lesson().id()).containsExactly(2L, 21L, 31L, 41L);
        assertThat(plan.lessons().get(0).chapterTitle()).isEqualTo("Chương 2");
    }

    @Test
    void fewerLessonsWhenCoursesRunOut() {
        StudySnapshot s = new Fixture().course(1, 1).completed(1, daysAgo(1)).goal(TODAY.plusDays(1), 5, 1).snapshot();
        LessonPlan plan = LessonPlanner.plan(s);
        assertThat(plan.target()).isEqualTo(1);
        assertThat(plan.lessons()).isEmpty();
    }
}
