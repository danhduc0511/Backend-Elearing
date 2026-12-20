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

class KnowledgeGapTracerTest {

    @Test
    void tracesBackToNearestWeakLessonWithinThree() {
        // Bài 7 nộp 2 lần vẫn 40%; bài 6 vững 90%, bài 5 được 70% → gốc là bài 5
        StudySnapshot s = new Fixture().course(1, 3, 4, 5, 6, 7)
                .attempt(30, 3, CODING, 20, daysAgo(9))
                .attempt(50, 5, CODING, 70, daysAgo(5))
                .attempt(60, 6, CODING, 90, daysAgo(4))
                .attempt(70, 7, CODING, 30, daysAgo(2))
                .attempt(70, 7, CODING, 40, daysAgo(1))
                .snapshot();

        assertThat(KnowledgeGapTracer.detect(s, List.of())).singleElement().satisfies(i -> {
            assertThat(i.lessonId()).isEqualTo(5L);
            assertThat(i.sourceLessonId()).isEqualTo(7L);
            assertThat(i.dueDate()).isEqualTo(TODAY);
        });
    }

    @Test
    void lookbackStopsAtThreeLessonsThenUsesStuckLesson() {
        // Bài 3 yếu nhưng cách bài 7 bốn bài; bài 4–6 chưa làm hoặc vững
        StudySnapshot s = new Fixture().course(1, 3, 4, 5, 6, 7)
                .attempt(30, 3, CODING, 20, daysAgo(9))
                .attempt(60, 6, CODING, 85, daysAgo(4))
                .attempt(70, 7, CODING, 30, daysAgo(2))
                .attempt(70, 7, CODING, 40, daysAgo(1))
                .snapshot();

        assertThat(KnowledgeGapTracer.detect(s, List.of())).singleElement().satisfies(i -> {
            assertThat(i.lessonId()).isEqualTo(7L);
            assertThat(i.sourceLessonId()).isNull();
        });
    }

    @Test
    void needsTwoAttemptsWithLatestBelow60() {
        StudySnapshot once = new Fixture().course(1, 7).attempt(70, 7, CODING, 30, daysAgo(1)).snapshot();
        StudySnapshot improved = new Fixture().course(1, 7)
                .attempt(70, 7, CODING, 30, daysAgo(2)).attempt(70, 7, CODING, 60, daysAgo(1)).snapshot();

        assertThat(KnowledgeGapTracer.detect(once, List.of())).isEmpty();
        assertThat(KnowledgeGapTracer.detect(improved, List.of())).isEmpty();
    }

    @Test
    void closesWhenRootReaches80() {
        Fixture f = new Fixture().course(1, 5).attempt(50, 5, CODING, 70, daysAgo(3)).attempt(50, 5, CODING, 80, TODAY);
        ReviewItem item = f.pending(5, ReviewReason.KNOWLEDGE_GAP, daysAgo(3));

        KnowledgeGapTracer.closeDone(f.snapshot(), List.of(item));

        assertThat(item.getStatus()).isEqualTo(ReviewStatus.DONE);
    }
}
