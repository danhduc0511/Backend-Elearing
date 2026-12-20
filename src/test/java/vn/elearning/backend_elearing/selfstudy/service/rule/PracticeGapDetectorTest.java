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

class PracticeGapDetectorTest {

    @Test
    void watchedLessonWithoutCodingSubmissionIsAGap() {
        StudySnapshot s = new Fixture().course(1, 4).exercise(41, 4, CODING).completed(4, daysAgo(1)).snapshot();

        List<NewItem> items = PracticeGapDetector.detect(s, List.of());

        assertThat(items).singleElement().satisfies(i -> {
            assertThat(i.reason()).isEqualTo(ReviewReason.PRACTICE_GAP);
            assertThat(i.dueDate()).isEqualTo(TODAY);
        });
        assertThat(PracticeGapDetector.exerciseFor(s, 4L)).isEqualTo(41L);
    }

    @Test
    void goodQuizButWeakCodingIsAGap() {
        StudySnapshot s = new Fixture().course(1, 4).exercise(40, 4, MULTIPLE_CHOICE).exercise(41, 4, CODING)
                .attempt(40, 4, MULTIPLE_CHOICE, 85, daysAgo(2))
                .attempt(41, 4, CODING, 50, daysAgo(1))
                .snapshot();
        assertThat(PracticeGapDetector.detect(s, List.of())).hasSize(1);
    }

    @Test
    void noGapWhenCodingPassedOrLessonNotLearnedOrNoCoding() {
        StudySnapshot passed = new Fixture().course(1, 4).exercise(41, 4, CODING).completed(4, daysAgo(1))
                .attempt(41, 4, CODING, 60, daysAgo(1)).snapshot();
        StudySnapshot notLearned = new Fixture().course(1, 4).exercise(41, 4, CODING)
                .exercise(40, 4, MULTIPLE_CHOICE).attempt(40, 4, MULTIPLE_CHOICE, 70, daysAgo(1)).snapshot();
        StudySnapshot noCoding = new Fixture().course(1, 4).completed(4, daysAgo(1)).snapshot();

        assertThat(PracticeGapDetector.detect(passed, List.of())).isEmpty();
        assertThat(PracticeGapDetector.detect(notLearned, List.of())).isEmpty();
        assertThat(PracticeGapDetector.detect(noCoding, List.of())).isEmpty();
    }

    @Test
    void lessonThatAlreadyHadAGapIsNotRecreated() {
        Fixture f = new Fixture().course(1, 4).exercise(41, 4, CODING).completed(4, daysAgo(1));
        ReviewItem skipped = f.item(4, ReviewReason.PRACTICE_GAP, 0, daysAgo(1), ReviewStatus.SKIPPED);
        assertThat(PracticeGapDetector.detect(f.snapshot(), List.of(skipped))).isEmpty();
    }

    @Test
    void closesWhenCodingReaches60() {
        Fixture f = new Fixture().course(1, 4).exercise(41, 4, CODING).attempt(41, 4, CODING, 65, TODAY);
        ReviewItem item = f.pending(4, ReviewReason.PRACTICE_GAP, daysAgo(1));

        PracticeGapDetector.closeDone(f.snapshot(), List.of(item));

        assertThat(item.getStatus()).isEqualTo(ReviewStatus.DONE);
        assertThat(item.getDoneAt()).isEqualTo(Fixture.NOW);
    }
}
