package vn.elearning.backend_elearing.selfstudy.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.selfstudy.entity.AiNote;
import vn.elearning.backend_elearing.selfstudy.service.KnowledgeGapExplainer;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.selfstudy.dto.response.ReviewItemResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.TodayResponse;
import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;
import vn.elearning.backend_elearing.selfstudy.repository.ReviewItemRepository;
import vn.elearning.backend_elearing.selfstudy.service.StudySnapshotLoader;
import vn.elearning.backend_elearing.selfstudy.service.StudySyncService;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.NewItem;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SelfStudyServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);
    private static final Instant NOW = TODAY.atTime(9, 0).atZone(ZONE).toInstant();

    private StudySnapshotLoader loader;
    private StudySyncService sync;
    private ReviewItemRepository repository;
    private SelfStudyServiceImpl service;
    private StudySnapshot snapshot;
    private LessonRepository lessonRepository;
    private KnowledgeGapExplainer explainer;

    @BeforeEach
    void setUp() {
        loader = mock(StudySnapshotLoader.class);
        sync = mock(StudySyncService.class);
        repository = mock(ReviewItemRepository.class);
        lessonRepository = mock(LessonRepository.class);
        explainer = mock(KnowledgeGapExplainer.class);
        service = new SelfStudyServiceImpl(loader, sync, repository, mock(LessonProgressRepository.class),
                mock(ExerciseSubmissionRepository.class), lessonRepository, explainer, Clock.fixed(NOW, ZONE));
        Map<Long, String> courses = new LinkedHashMap<>();
        courses.put(1L, "Java OOP");
        List<LessonInfo> lessons = new ArrayList<>();
        for (long id = 1; id <= 8; id++) {
            lessons.add(new LessonInfo(id, "Bài " + id, 1L, 10L, "Chương 1"));
        }
        snapshot = new StudySnapshot(42L, TODAY, NOW, ZONE, null, courses, List.of(1L), lessons,
                List.of(), List.of(), Map.of());
        when(loader.load(42L)).thenReturn(snapshot);
    }

    @Test
    void todayReturnsDueItemsUpToLimitAndCounts() {
        List<ReviewItem> items = new ArrayList<>();
        for (long i = 1; i <= 6; i++) {
            items.add(item(i, i, ReviewReason.FORGETTING, 0, TODAY, ReviewStatus.PENDING));
        }
        items.add(item(7L, 7L, ReviewReason.KNOWLEDGE_GAP, 0, TODAY.plusDays(2), ReviewStatus.PENDING));
        ReviewItem handled = item(8L, 8L, ReviewReason.PRACTICE_GAP, 0, TODAY, ReviewStatus.DONE);
        handled.setDoneAt(NOW);
        items.add(handled);
        when(sync.sync(snapshot)).thenReturn(items);

        TodayResponse today = service.getToday(42L);

        assertThat(today.items()).hasSize(5);
        assertThat(today.upcomingCount()).isEqualTo(1);
        assertThat(today.handledCount()).isEqualTo(1);
        assertThat(today.items().get(0).stage()).isZero();
        assertThat(today.items().get(0).course().title()).isEqualTo("Java OOP");
    }

    @Test
    void doneOnForgettingClosesAndSchedulesNextStage() {
        ReviewItem item = item(5L, 3L, ReviewReason.FORGETTING, 1, TODAY, ReviewStatus.PENDING);
        when(repository.findByIdAndUserId(5L, 42L)).thenReturn(Optional.of(item));

        ReviewItemResponse response = service.markDone(42L, 5L);

        assertThat(response.status()).isEqualTo(ReviewStatus.DONE);
        assertThat(item.getDoneAt()).isEqualTo(NOW);
        @SuppressWarnings("unchecked")
        var captor = org.mockito.ArgumentCaptor.forClass((Class<Collection<NewItem>>) (Class<?>) Collection.class);
        verify(sync).save(captor.capture(), eq(42L));
        assertThat(captor.getValue()).singleElement().satisfies(n -> {
            assertThat(n.stage()).isEqualTo(2);
            assertThat(n.dueDate()).isEqualTo(TODAY.plusDays(14));
        });
    }

    @Test
    void doneOnGapOnlyCloses() {
        ReviewItem item = item(5L, 3L, ReviewReason.PRACTICE_GAP, 0, TODAY, ReviewStatus.PENDING);
        when(repository.findByIdAndUserId(5L, 42L)).thenReturn(Optional.of(item));

        service.markDone(42L, 5L);

        assertThat(item.getStatus()).isEqualTo(ReviewStatus.DONE);
        verify(sync, never()).save(any(), any());
    }

    @Test
    void skipMarksSkipped() {
        ReviewItem item = item(5L, 3L, ReviewReason.FORGETTING, 0, TODAY, ReviewStatus.PENDING);
        when(repository.findByIdAndUserId(5L, 42L)).thenReturn(Optional.of(item));

        assertThat(service.skip(42L, 5L).status()).isEqualTo(ReviewStatus.SKIPPED);
        verify(sync, never()).save(any(), any());
    }

    @Test
    void reviewOfOtherUserOrClosedIsRejected() {
        when(repository.findByIdAndUserId(9L, 42L)).thenReturn(Optional.empty());
        when(repository.findByIdAndUserId(5L, 42L)).thenReturn(Optional.of(
                item(5L, 3L, ReviewReason.FORGETTING, 0, TODAY, ReviewStatus.SKIPPED)));

        assertThatThrownBy(() -> service.markDone(42L, 9L)).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.REVIEW_NOT_FOUND));
        assertThatThrownBy(() -> service.skip(42L, 5L)).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.REVIEW_NOT_PENDING));
    }

    @Test
    void insightsAndRoadmapRequireEnrolledCourse() {
        assertThatThrownBy(() -> service.getInsights(42L, 99L)).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SELF_STUDY_NOT_ENROLLED));
        assertThatThrownBy(() -> service.getRoadmap(42L, 99L)).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SELF_STUDY_NOT_ENROLLED));
    }

    @Test
    void insightsGroupOpenGapsByReason() {
        when(repository.findByUserIdAndStatus(42L, ReviewStatus.PENDING)).thenReturn(List.of(
                item(1L, 1L, ReviewReason.KNOWLEDGE_GAP, 0, TODAY, ReviewStatus.PENDING),
                item(2L, 2L, ReviewReason.PRACTICE_GAP, 0, TODAY, ReviewStatus.PENDING),
                item(3L, 3L, ReviewReason.FORGETTING, 0, TODAY, ReviewStatus.PENDING)));

        var insights = service.getInsights(42L, 1L);

        assertThat(insights.knowledgeGaps()).extracting(ReviewItemResponse::id).containsExactly(1L);
        assertThat(insights.practiceGaps()).extracting(ReviewItemResponse::id).containsExactly(2L);
        assertThat(insights.weakLessons()).isEmpty();
    }

    @Test
    void explainCallsAiOnceAndSavesNote() {
        Lesson source = new Lesson();
        source.setId(5L);
        ReviewItem item = item(3L, 4L, ReviewReason.KNOWLEDGE_GAP, 0, TODAY, ReviewStatus.PENDING);
        item.setSourceLesson(source);
        Lesson root = new Lesson();
        root.setId(4L);
        root.setLessonName("Bài 4");
        root.setDescription("Lớp");
        Lesson stuck = new Lesson();
        stuck.setId(5L);
        stuck.setLessonName("Bài 5");
        when(repository.findByIdAndUserId(3L, 42L)).thenReturn(Optional.of(item));
        when(repository.save(item)).thenReturn(item);
        when(lessonRepository.findById(4L)).thenReturn(Optional.of(root));
        when(lessonRepository.findById(5L)).thenReturn(Optional.of(stuck));
        when(explainer.explain(any())).thenReturn(new AiNote("Hổng lớp", List.of("a"), List.of("b")));

        ReviewItemResponse response = service.explain(42L, 3L);

        assertThat(response.aiNote().summary()).isEqualTo("Hổng lớp");
        assertThat(response.sourceLesson().id()).isEqualTo(5L);
        var captor = org.mockito.ArgumentCaptor.forClass(KnowledgeGapExplainer.GapContext.class);
        verify(explainer).explain(captor.capture());
        assertThat(captor.getValue().rootTitle()).isEqualTo("Bài 4");
        assertThat(captor.getValue().stuckTitle()).isEqualTo("Bài 5");
        assertThat(captor.getValue().course()).isEqualTo("Java OOP");

        // Lần sau trả lại lời giải thích đã lưu
        service.explain(42L, 3L);
        verify(explainer, org.mockito.Mockito.times(1)).explain(any());
    }

    @Test
    void explainOnlyForKnowledgeGap() {
        when(repository.findByIdAndUserId(3L, 42L)).thenReturn(Optional.of(
                item(3L, 4L, ReviewReason.PRACTICE_GAP, 0, TODAY, ReviewStatus.PENDING)));
        assertThatThrownBy(() -> service.explain(42L, 3L)).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.REVIEW_EXPLAIN_UNSUPPORTED));
        verify(explainer, never()).explain(any());
    }

    private static ReviewItem item(Long id, Long lessonId, ReviewReason reason, int stage, LocalDate due,
                                   ReviewStatus status) {
        Lesson lesson = new Lesson();
        lesson.setId(lessonId);
        return ReviewItem.builder().id(id).userId(42L).lesson(lesson).reason(reason).stage((short) stage)
                .dueDate(due).status(status).createdAt(NOW.minusSeconds(100 - id)).build();
    }
}
