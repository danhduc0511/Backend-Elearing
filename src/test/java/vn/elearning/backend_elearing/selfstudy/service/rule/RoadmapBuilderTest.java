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
import vn.elearning.backend_elearing.selfstudy.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.selfstudy.enums.ChapterStatus;

class RoadmapBuilderTest {

    @Test
    void chaptersDoneCurrentTodo() {
        StudySnapshot s = new Fixture()
                .courseWithChapters(1, new long[]{1, 2}, new long[]{3, 4}, new long[]{5})
                .completed(1, daysAgo(3)).completed(2, daysAgo(2)).completed(3, daysAgo(1))
                .snapshot();

        RoadmapResponse r = RoadmapBuilder.build(s, 1L);

        assertThat(r.chapters()).extracting(RoadmapResponse.ChapterItem::status)
                .containsExactly(ChapterStatus.DONE, ChapterStatus.CURRENT, ChapterStatus.TODO);
        assertThat(r.currentLesson().id()).isEqualTo(4L);
        assertThat(r.completedLessons()).isEqualTo(3);
        assertThat(r.totalLessons()).isEqualTo(5);
    }

    @Test
    void finishedCourseHasNoCurrentLesson() {
        StudySnapshot s = new Fixture().courseWithChapters(1, new long[]{1}).completed(1, daysAgo(1)).snapshot();
        RoadmapResponse r = RoadmapBuilder.build(s, 1L);
        assertThat(r.currentLesson()).isNull();
        assertThat(r.chapters()).allMatch(c -> c.status() == ChapterStatus.DONE);
    }

    @Test
    void defaultCourseIsLastOpenedThenLatestEnrollment() {
        StudySnapshot opened = new Fixture().course(1, 1).course(2, 21)
                .opened(1, daysAgo(1)).opened(21, daysAgo(3)).snapshot();
        StudySnapshot none = new Fixture().course(7, 1).course(2, 21).snapshot();
        StudySnapshot empty = new Fixture().snapshot();

        assertThat(RoadmapBuilder.defaultCourse(opened)).contains(1L);
        assertThat(RoadmapBuilder.defaultCourse(none)).contains(7L);
        assertThat(RoadmapBuilder.defaultCourse(empty)).isEmpty();
    }
}
