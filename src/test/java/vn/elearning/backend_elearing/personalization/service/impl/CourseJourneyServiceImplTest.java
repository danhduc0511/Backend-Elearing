package vn.elearning.backend_elearing.personalization.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.personalization.enums.JourneyEventType;
import vn.elearning.backend_elearing.personalization.dto.response.JourneyResponse;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.LessonProgress;
import vn.elearning.backend_elearing.course.enums.LessonType;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.document.entity.LessonDocument;
import vn.elearning.backend_elearing.document.enums.DocumentFileType;
import vn.elearning.backend_elearing.document.repository.LessonDocumentRepository;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository.AttemptRow;
import vn.elearning.backend_elearing.personalization.dto.response.LessonResourcesResponse;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse.ChapterItem;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse.LessonItem;
import vn.elearning.backend_elearing.personalization.enums.ExerciseState;
import vn.elearning.backend_elearing.personalization.enums.LessonStatus;
import vn.elearning.backend_elearing.personalization.service.PersonalizationService;
import vn.elearning.backend_elearing.skiptests.entity.SkipTest;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;
import vn.elearning.backend_elearing.skiptests.repository.SkipTestRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CourseJourneyServiceImplTest {

    private static final Long USER_ID = 42L;
    private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-02T00:00:00Z");

    private PersonalizationService personalizationService;
    private LessonRepository lessonRepository;
    private LessonProgressRepository progressRepository;
    private LessonDocumentRepository documentRepository;
    private ExerciseRepository exerciseRepository;
    private ExerciseSubmissionRepository submissionRepository;
    private SkipTestRepository skipTestRepository;
    private CourseRepository courseRepository;
    private EnrollmentRepository enrollmentRepository;
    private CourseJourneyServiceImpl service;

    @BeforeEach
    void setUp() {
        personalizationService = mock(PersonalizationService.class);
        lessonRepository = mock(LessonRepository.class);
        progressRepository = mock(LessonProgressRepository.class);
        documentRepository = mock(LessonDocumentRepository.class);
        exerciseRepository = mock(ExerciseRepository.class);
        submissionRepository = mock(ExerciseSubmissionRepository.class);
        skipTestRepository = mock(SkipTestRepository.class);
        courseRepository = mock(CourseRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        service = new CourseJourneyServiceImpl(personalizationService, lessonRepository, progressRepository,
                documentRepository, exerciseRepository, submissionRepository, skipTestRepository,
                courseRepository, enrollmentRepository);

        // Khóa 1: chương 100 có bài 11 (đang học) và 12
        when(personalizationService.getRoadmap(USER_ID, 1L)).thenReturn(RoadmapResponse.builder()
                .courseId(1L)
                .chapters(List.of(new ChapterItem(100L, "Chương 1", 2, 0, 0, List.of(
                        new LessonItem(11L, "Truy vấn", LessonStatus.IN_PROGRESS, true, 45, 1, 0,
                                ExerciseState.PENDING),
                        new LessonItem(12L, "Chỉ mục", LessonStatus.NEXT, false, null, 0, 0, null)))))
                .build());
    }

    @Test
    void lessonOutsideCourse_throws2004() {
        assertThatThrownBy(() -> service.getLessonResources(USER_ID, 1L, 99L))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.LESSON_NOT_FOUND);
        verifyNoInteractions(lessonRepository, documentRepository, exerciseRepository);
    }

    @Test
    void notEnrolled_propagatesRoadmapError() {
        when(personalizationService.getRoadmap(USER_ID, 2L))
                .thenThrow(new AppException(ErrorCode.PERSONALIZATION_NOT_ENROLLED));

        assertThatThrownBy(() -> service.getLessonResources(USER_ID, 2L, 11L))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PERSONALIZATION_NOT_ENROLLED);
    }

    @Test
    void returnsContentSkipTestDocumentsAndExercises() {
        when(lessonRepository.findById(11L)).thenReturn(Optional.of(Lesson.builder().id(11L)
                .lessonType(LessonType.VIDEO).durationSeconds(1200).build()));
        when(progressRepository.findByUserIdAndLessonId(USER_ID, 11L)).thenReturn(Optional.of(
                LessonProgress.builder().watchedSeconds(540).isCompleted(false).build()));
        when(skipTestRepository.findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(
                USER_ID, 11L, SkipTestStatus.PASSED)).thenReturn(Optional.empty());
        when(documentRepository.findByLesson_IdOrderByCreatedAtAscIdAsc(11L)).thenReturn(List.of(
                LessonDocument.builder().id(5L).title("Tóm tắt").fileType(DocumentFileType.PDF)
                        .fileSize(419840L).fileUrl("https://secret").build()));
        when(exerciseRepository.findByLesson_IdAndStatusOrderByIdAsc(11L, ExerciseStatus.PUBLISHED)).thenReturn(
                List.of(Exercise.builder().id(9L).title("Giải thích").exerciseType(ExerciseType.ESSAY)
                        .maxScore(BigDecimal.TEN).build()));
        AttemptRow pending = row(9L, 11L, GradingStatus.PENDING, null, T2);
        AttemptRow otherLesson = row(10L, 12L, GradingStatus.GRADED, "9", T1);
        when(submissionRepository.findAttemptsInCourse(USER_ID, 1L, SubmissionStatus.COMPLETED))
                .thenReturn(List.of(pending, otherLesson));

        LessonResourcesResponse response = service.getLessonResources(USER_ID, 1L, 11L);

        assertThat(response.chapterName()).isEqualTo("Chương 1");
        assertThat(response.status()).isEqualTo(LessonStatus.IN_PROGRESS);
        assertThat(response.content().watchedPercent()).isEqualTo(45);
        assertThat(response.content().completedAt()).isNull();
        assertThat(response.skipTest().available()).isTrue();
        assertThat(response.skipTest().passed()).isFalse();
        assertThat(response.documents()).singleElement()
                .satisfies(d -> assertThat(d.documentId()).isEqualTo(5L));
        assertThat(response.exercises()).singleElement().satisfies(e -> {
            assertThat(e.status()).isEqualTo(ExerciseState.PENDING);
            assertThat(e.attempts()).isEqualTo(1);
            assertThat(e.bestScore()).isNull();
            assertThat(e.lastSubmittedAt()).isEqualTo(T2);
        });
    }

    @Test
    void readingLessonWithPassedSkipTest_hasNoWatchedPercent() {
        when(lessonRepository.findById(12L)).thenReturn(Optional.of(Lesson.builder().id(12L)
                .lessonType(LessonType.DOCUMENT).durationSeconds(0).build()));
        when(progressRepository.findByUserIdAndLessonId(USER_ID, 12L)).thenReturn(Optional.empty());
        when(skipTestRepository.findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(
                USER_ID, 12L, SkipTestStatus.PASSED)).thenReturn(Optional.of(SkipTest.builder()
                .correctCount(8).totalQuestions(10).submittedAt(T1).build()));
        when(exerciseRepository.findByLesson_IdAndStatusOrderByIdAsc(12L, ExerciseStatus.PUBLISHED))
                .thenReturn(List.of());

        LessonResourcesResponse response = service.getLessonResources(USER_ID, 1L, 12L);

        assertThat(response.content().watchedPercent()).isNull();
        assertThat(response.content().completed()).isFalse();
        assertThat(response.skipTest().passed()).isTrue();
        assertThat(response.skipTest().correctCount()).isEqualTo(8);
        assertThat(response.skipTest().passedAt()).isEqualTo(T1);
        assertThat(response.documents()).isEmpty();
        assertThat(response.exercises()).isEmpty();
        verifyNoInteractions(submissionRepository);
    }

    @Test
    void journey_notEnrolled_throws8001() {
        when(courseRepository.findById(1L)).thenReturn(Optional.of(course()));
        when(enrollmentRepository.findByUserIdAndCourseId(USER_ID, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getJourney(USER_ID, 1L, 20))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PERSONALIZATION_NOT_ENROLLED);
    }

    @Test
    void journey_resubmissionMakesOneMilestone_andOldProgressFallsBackToUpdatedAt() {
        givenJourneyCourse();
        LessonProgress old = LessonProgress.builder().lesson(lesson11()).isCompleted(true).build();
        old.setUpdatedAt(T1);
        LessonProgress watching = LessonProgress.builder().lesson(Lesson.builder().id(12L).build())
                .isCompleted(false).build();
        when(progressRepository.findByUserInCourses(eq(USER_ID), anyCollection())).thenReturn(List.of(old, watching));
        AttemptRow first = row(9L, 11L, GradingStatus.GRADED, "7", T1);
        AttemptRow again = row(9L, 11L, GradingStatus.GRADED, "9", T2);
        when(submissionRepository.findAttemptsInCourse(USER_ID, 1L, SubmissionStatus.COMPLETED))
                .thenReturn(List.of(first, again));
        when(exerciseRepository.findWithLessonByCourseIds(anyCollection(), eq(ExerciseStatus.PUBLISHED)))
                .thenReturn(List.of(Exercise.builder().id(9L).title("Giải thích").lesson(lesson11()).build()));
        when(skipTestRepository.findInCourseByStatus(USER_ID, 1L, SkipTestStatus.PASSED)).thenReturn(List.of());

        JourneyResponse response = service.getJourney(USER_ID, 1L, 500);

        // Cùng thời điểm T1: mốc bài học đứng trên mốc bài tập
        assertThat(response.events()).extracting(JourneyResponse.Event::type).containsExactly(
                JourneyEventType.LESSON_COMPLETED, JourneyEventType.EXERCISE_PASSED, JourneyEventType.ENROLLED);
        assertThat(response.events().get(0).at()).isEqualTo(T1);
        assertThat(response.events().get(1).score()).isEqualByComparingTo("7");
        assertThat(response.summary().exercisesPassed()).isEqualTo(1);
    }

    private void givenJourneyCourse() {
        when(courseRepository.findById(1L)).thenReturn(Optional.of(course()));
        Enrollment enrollment = Enrollment.builder().build();
        enrollment.setCreatedAt(Instant.parse("2026-11-30T00:00:00Z"));
        when(enrollmentRepository.findByUserIdAndCourseId(USER_ID, 1L)).thenReturn(Optional.of(enrollment));
        when(lessonRepository.findOrderedByCourseIds(anyCollection())).thenReturn(List.of(lesson11(),
                Lesson.builder().id(12L).lessonName("Chỉ mục").chapter(chapter()).build()));
    }

    private static Course course() {
        return Course.builder().id(1L).title("Khóa SQL").build();
    }

    private static Chapter chapter() {
        return Chapter.builder().id(100L).chapterName("Chương 1").course(course()).build();
    }

    private static Lesson lesson11() {
        return Lesson.builder().id(11L).lessonName("Truy vấn").chapter(chapter()).build();
    }

    private static AttemptRow row(Long exerciseId, Long lessonId, GradingStatus grading, String score, Instant at) {
        AttemptRow row = mock(AttemptRow.class);
        when(row.getExerciseId()).thenReturn(exerciseId);
        when(row.getLessonId()).thenReturn(lessonId);
        when(row.getGradingStatus()).thenReturn(grading);
        when(row.getScore()).thenReturn(score == null ? null : new BigDecimal(score));
        when(row.getMaxScore()).thenReturn(BigDecimal.TEN);
        when(row.getSubmittedAt()).thenReturn(at);
        return row;
    }
}
