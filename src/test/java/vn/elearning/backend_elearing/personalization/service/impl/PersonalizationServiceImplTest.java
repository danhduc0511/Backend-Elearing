package vn.elearning.backend_elearing.personalization.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.LessonProgress;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotResult;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository.AttemptRow;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository.QuestionTag;
import vn.elearning.backend_elearing.mistakes.service.MistakeFinder;
import vn.elearning.backend_elearing.skiptests.service.SkipTestFinder;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules.Availability;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules.Reason;
import vn.elearning.backend_elearing.personalization.config.PersonalizationConfig;
import vn.elearning.backend_elearing.personalization.dto.response.OverviewResponse;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse.LessonItem;
import vn.elearning.backend_elearing.personalization.dto.response.WeakTopicsResponse;
import vn.elearning.backend_elearing.personalization.entity.LearningProfile;
import vn.elearning.backend_elearing.personalization.enums.ExerciseState;
import vn.elearning.backend_elearing.personalization.enums.LessonStatus;
import vn.elearning.backend_elearing.personalization.enums.MasteryLevel;
import vn.elearning.backend_elearing.personalization.enums.NextStepType;
import vn.elearning.backend_elearing.personalization.repository.LearningProfileRepository;
import vn.elearning.backend_elearing.personalization.service.LearningSnapshot;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.LessonMastery;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.NextStep;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PersonalizationServiceImplTest {

    private static final Long USER_ID = 42L;
    // Thứ Năm 03/12/2026 10:00 giờ VN → tuần bắt đầu thứ Hai 30/11 00:00 giờ VN
    private static final Instant NOW = Instant.parse("2026-12-03T03:00:00Z");
    private static final Instant MONDAY = Instant.parse("2026-11-29T17:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-02T00:00:00Z");

    private ExerciseSubmissionRepository submissionRepository;
    private QuestionRepository questionRepository;
    private ExerciseRepository exerciseRepository;
    private CourseRepository courseRepository;
    private EnrollmentRepository enrollmentRepository;
    private LessonRepository lessonRepository;
    private LessonProgressRepository progressRepository;
    private LearningProfileRepository profileRepository;
    private SkipTestFinder skipTestFinder;
    private PersonalizationServiceImpl service;

    // Khóa 1: chương 100 có bài 11 → 12 → 13; bài tập 201 thuộc bài 11
    private final Course course = Course.builder().id(1L).title("Khóa SQL")
            .courseLevel(CourseLevel.INTERMEDIATE).build();
    private final Chapter chapter = Chapter.builder().id(100L).chapterName("Chương 1").course(course).build();
    private final Lesson lesson11 = lesson(11L, "Truy vấn");
    private final Lesson lesson12 = lesson(12L, "Chỉ mục");
    private final Lesson lesson13 = lesson(13L, "Giao dịch");
    private final Exercise exercise201 = Exercise.builder().id(201L).title("Bài tập truy vấn")
            .lesson(lesson11).status(ExerciseStatus.PUBLISHED).build();

    @BeforeEach
    void setUp() {
        submissionRepository = mock(ExerciseSubmissionRepository.class);
        questionRepository = mock(QuestionRepository.class);
        exerciseRepository = mock(ExerciseRepository.class);
        courseRepository = mock(CourseRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        lessonRepository = mock(LessonRepository.class);
        progressRepository = mock(LessonProgressRepository.class);
        profileRepository = mock(LearningProfileRepository.class);
        skipTestFinder = mock(SkipTestFinder.class);
        service = new PersonalizationServiceImpl(submissionRepository, questionRepository, exerciseRepository,
                courseRepository, enrollmentRepository, lessonRepository, progressRepository, profileRepository,
                mock(MistakeFinder.class), skipTestFinder, Clock.fixed(NOW, PersonalizationConfig.ZONE));

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(enrollmentRepository.existsByUserIdAndCourseId(USER_ID, 1L)).thenReturn(true);
        Enrollment enrollment = Enrollment.builder().courseId(course).build();
        enrollment.setCreatedAt(T1);
        when(enrollmentRepository.findByUserIdAndCourseId(USER_ID, 1L)).thenReturn(Optional.of(enrollment));
        when(enrollmentRepository.findWithCourseByUser(USER_ID, EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(Enrollment.builder().courseId(course).build()));
        when(lessonRepository.findOrderedByCourseIds(anyCollection()))
                .thenReturn(List.of(lesson11, lesson12, lesson13));
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        when(submissionRepository.findExerciseIdsByUserAndStatus(USER_ID, SubmissionStatus.COMPLETED))
                .thenReturn(Set.of());
        when(exerciseRepository.findWithLessonByCourseIds(anyCollection(), eq(ExerciseStatus.PUBLISHED)))
                .thenReturn(List.of());
        when(questionRepository.findTagsByIds(anyCollection()))
                .thenReturn(List.of(tag(1L, "SQL"), tag(2L, "SQL"), tag(3L, null)));
    }

    @Test
    void weakTopics_usesLatestAttemptPerExercise() {
        // Lần đầu đạt 4/4, lần mới nhất chỉ 1/4 → tính theo lần mới nhất
        givenSubmissions(
                submission(T1, score(1L, "2", "2"), score(2L, "2", "2")),
                submission(T2, score(1L, "0", "2"), score(2L, "1", "2")));

        WeakTopicsResponse response = service.getWeakTopics(USER_ID, null);

        assertThat(response.lessons()).singleElement().satisfies(l -> {
            assertThat(l.lessonId()).isEqualTo(11L);
            assertThat(l.ratio()).isEqualTo(0.25);
            assertThat(l.level()).isEqualTo(MasteryLevel.WEAK);
        });
        assertThat(response.topics()).singleElement().satisfies(t -> {
            assertThat(t.tag()).isEqualToIgnoringCase("SQL");
            assertThat(t.questionCount()).isEqualTo(2);
        });
    }

    @Test
    void weakTopics_filtersByCourseAndSkipsTagLookupWhenEmpty() {
        givenSubmissions(submission(T1, score(1L, "0", "2"), score(2L, "0", "2")));

        WeakTopicsResponse response = service.getWeakTopics(USER_ID, 99L);

        assertThat(response.topics()).isEmpty();
        assertThat(response.lessons()).isEmpty();
        verify(questionRepository, never()).findTagsByIds(any());
    }

    @Test
    void weakTopics_untaggedQuestionGoesToDefaultTopic() {
        givenSubmissions(submission(T1, score(3L, "2", "2"), score(3L, "2", "2")));

        WeakTopicsResponse response = service.getWeakTopics(USER_ID, null);

        assertThat(response.topics()).singleElement()
                .satisfies(t -> assertThat(t.tag()).isEqualTo("Chưa phân loại"));
    }

    @Test
    void roadmap_unknownCourse_throws2002() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getRoadmap(USER_ID, 99L))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COURSE_NOT_FOUND);
    }

    @Test
    void roadmap_notEnrolled_throws8001() {
        when(enrollmentRepository.findByUserIdAndCourseId(USER_ID, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getRoadmap(USER_ID, 1L))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PERSONALIZATION_NOT_ENROLLED);
    }

    @Test
    void roadmap_marksWeakNextTodoAndProgress() {
        givenProgress(progress(lesson11, true, T1));
        givenSubmissions(submission(T1, score(1L, "0", "2"), score(2L, "1", "2")));

        RoadmapResponse response = service.getRoadmap(USER_ID, 1L);

        assertThat(response.totalLessons()).isEqualTo(3);
        assertThat(response.completedLessons()).isEqualTo(1);
        assertThat(response.progressPercent()).isEqualTo(33.3);
        assertThat(response.chapters()).singleElement().satisfies(c ->
                assertThat(c.lessons()).extracting(LessonItem::status)
                        .containsExactly(LessonStatus.WEAK, LessonStatus.NEXT, LessonStatus.TODO));
    }

    @Test
    void roadmap_provenLessonIsSkipped_andProgressUnchanged() {
        givenProgress(progress(lesson11, true, T1));
        when(skipTestFinder.availability(eq(USER_ID), anyCollection(), anySet())).thenReturn(Map.of(
                11L, new Availability(Reason.LESSON_DONE, null),
                12L, new Availability(Reason.ALREADY_PROVEN, null),
                13L, new Availability(Reason.AVAILABLE, null)));

        RoadmapResponse response = service.getRoadmap(USER_ID, 1L);

        // Bài 12 đã chứng minh → bài tiếp theo là 13; % hoàn thành chỉ tính bài 11
        assertThat(response.completedLessons()).isEqualTo(1);
        assertThat(response.chapters()).singleElement().satisfies(c -> {
            assertThat(c.lessons()).extracting(LessonItem::status)
                    .containsExactly(LessonStatus.DONE, LessonStatus.PROVEN, LessonStatus.NEXT);
            assertThat(c.lessons()).extracting(LessonItem::skipTestAvailable).containsExactly(false, false, true);
        });
    }

    @Test
    void roadmap_addsEnrolledAtCurrentNextChapterPercentWatchedAndExercises() {
        lesson12.setDurationSeconds(600);
        LessonProgress watching = progress(lesson12, false, T2);
        watching.setWatchedSeconds(300);
        givenProgress(progress(lesson11, true, T1), watching);
        when(exerciseRepository.findWithLessonByCourseIds(anyCollection(), eq(ExerciseStatus.PUBLISHED)))
                .thenReturn(List.of(exercise201));
        AttemptRow pending = attemptRow(201L, GradingStatus.PENDING, null, T2);
        when(submissionRepository.findAttemptsInCourse(USER_ID, 1L, SubmissionStatus.COMPLETED))
                .thenReturn(List.of(pending));

        RoadmapResponse response = service.getRoadmap(USER_ID, 1L);

        assertThat(response.enrolledAt()).isEqualTo(T1);
        assertThat(response.currentLessonId()).isEqualTo(12L);
        assertThat(response.nextLessonId()).isEqualTo(13L);
        assertThat(response.chapters()).singleElement().satisfies(c -> {
            assertThat(c.totalLessons()).isEqualTo(3);
            assertThat(c.completedLessons()).isEqualTo(1);
            assertThat(c.percent()).isEqualTo(33.3);
            LessonItem first = c.lessons().get(0);
            assertThat(first.exerciseCount()).isEqualTo(1);
            assertThat(first.exercisesPassed()).isZero();
            assertThat(first.exerciseState()).isEqualTo(ExerciseState.PENDING);
            assertThat(first.watchedPercent()).isNull();
            LessonItem second = c.lessons().get(1);
            assertThat(second.watchedPercent()).isEqualTo(50);
            assertThat(second.exerciseCount()).isZero();
            assertThat(second.exerciseState()).isNull();
        });
    }

    @Test
    void roadmap_nothingLearned_firstLessonIsNext() {
        RoadmapResponse response = service.getRoadmap(USER_ID, 1L);

        assertThat(response.completedLessons()).isZero();
        assertThat(response.currentLessonId()).isNull();
        assertThat(response.nextLessonId()).isEqualTo(11L);
        assertThat(response.chapters()).singleElement()
                .satisfies(c -> assertThat(c.percent()).isZero());
    }

    @Test
    void overview_withoutProfileOrEnrollment_usesDefaults() {
        when(enrollmentRepository.findWithCourseByUser(USER_ID, EnrollmentStatus.ACTIVE)).thenReturn(List.of());
        givenSubmissions();
        when(progressRepository.countByUser_IdAndIsCompletedTrueAndUpdatedAtGreaterThanEqual(USER_ID, MONDAY))
                .thenReturn(2L);

        OverviewResponse response = service.getOverview(USER_ID);

        assertThat(response.weeklyGoal()).isEqualTo(new OverviewResponse.WeeklyGoal(2, 5, 40));
        assertThat(response.nextSteps()).isEmpty();
        assertThat(response.weakTopics()).isEmpty();
        verifyNoInteractions(lessonRepository);
    }

    @Test
    void overview_appliesLevelBonusAndCapsWeeklyPercent() {
        LearningProfile profile = LearningProfile.builder()
                .targetLevel(CourseLevel.INTERMEDIATE).weeklyLessonGoal(2)
                .focusCourses(new HashSet<>(Set.of(course))).build();
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(profile));
        when(progressRepository.countByUser_IdAndIsCompletedTrueAndUpdatedAtGreaterThanEqual(USER_ID, MONDAY))
                .thenReturn(3L);
        givenProgress(progress(lesson11, true, T1));
        givenSubmissions(submission(T1, score(1L, "0", "2"), score(2L, "1", "2")));
        when(exerciseRepository.findWithLessonByCourseIds(anyCollection(), eq(ExerciseStatus.PUBLISHED)))
                .thenReturn(List.of(exercise201));
        // Đã nộp bài 201 nên không gợi ý PRACTICE cho bài này
        when(submissionRepository.findExerciseIdsByUserAndStatus(USER_ID, SubmissionStatus.COMPLETED))
                .thenReturn(Set.of(201L));

        OverviewResponse response = service.getOverview(USER_ID);

        assertThat(response.weeklyGoal().percent()).isEqualTo(100);
        assertThat(response.nextSteps()).extracting(NextStep::type)
                .containsExactly(NextStepType.REVIEW, NextStepType.NEXT_LESSON);
        // +5 đúng trình độ
        assertThat(response.nextSteps()).extracting(NextStep::priority).containsExactly(105, 65);
        assertThat(response.weakTopics()).hasSize(1);
    }

    @Test
    void overview_focusOnOtherCourse_hidesStepsAndTopicsOfThisCourse() {
        // Đang học cả khóa SQL (1) và Java (2), chỉ tập trung Java
        Course java = Course.builder().id(2L).title("Khóa Java").courseLevel(CourseLevel.BEGINNER).build();
        when(enrollmentRepository.findWithCourseByUser(USER_ID, EnrollmentStatus.ACTIVE)).thenReturn(List.of(
                Enrollment.builder().courseId(course).build(), Enrollment.builder().courseId(java).build()));
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(LearningProfile.builder()
                .focusCourses(new HashSet<>(Set.of(java))).build()));
        givenProgress(progress(lesson11, true, T1));
        givenSubmissions(submission(T1, score(1L, "0", "2"), score(2L, "1", "2")));

        OverviewResponse response = service.getOverview(USER_ID);

        assertThat(response.nextSteps()).extracting(NextStep::courseId).doesNotContain(1L);
        assertThat(response.weakTopics()).isEmpty();
        assertThat(service.getWeakTopics(USER_ID, null).topics()).isEmpty();
    }

    @Test
    void overview_focusCourseNoLongerEnrolled_fallsBackToAllCourses() {
        Course dropped = Course.builder().id(9L).title("Đã hủy").build();
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(LearningProfile.builder()
                .focusCourses(new HashSet<>(Set.of(dropped))).build()));
        givenSubmissions();

        OverviewResponse response = service.getOverview(USER_ID);

        assertThat(response.nextSteps()).extracting(NextStep::courseId).contains(1L);
    }

    @Test
    void snapshot_countsStartedAndCompletedLessons() {
        givenProgress(progress(lesson11, true, T1), progress(lesson12, false, T2));
        givenSubmissions(submission(T1, score(1L, "2", "2"), score(2L, "2", "2")));

        LearningSnapshot snapshot = service.getLearningSnapshot(USER_ID, 1L);

        assertThat(snapshot.courseId()).isEqualTo(1L);
        assertThat(snapshot.targetLevel()).isEqualTo(CourseLevel.BEGINNER);
        assertThat(snapshot.courses()).singleElement().satisfies(c -> {
            assertThat(c.totalLessons()).isEqualTo(3);
            assertThat(c.startedLessons()).isEqualTo(2);
            assertThat(c.completedLessons()).isEqualTo(1);
        });
        assertThat(snapshot.lessons()).extracting(LessonMastery::level).containsExactly(MasteryLevel.GOOD);
        assertThat(snapshot.nextSteps()).extracting(NextStep::type)
                .containsExactly(NextStepType.CONTINUE, NextStepType.NEXT_LESSON);
        assertThat(snapshot.hasActivity()).isTrue();
    }

    @Test
    void snapshot_forCourse_requiresEnrollment() {
        when(enrollmentRepository.existsByUserIdAndCourseId(USER_ID, 1L)).thenReturn(false);

        assertThatThrownBy(() -> service.getLearningSnapshot(USER_ID, 1L))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PERSONALIZATION_NOT_ENROLLED);
    }

    @Test
    void snapshot_withoutActivity_hasNoActivity() {
        givenProgress();
        givenSubmissions();

        LearningSnapshot snapshot = service.getLearningSnapshot(USER_ID, null);

        assertThat(snapshot.hasActivity()).isFalse();
        assertThat(snapshot.nextSteps()).extracting(NextStep::lessonId).containsExactly(11L);
    }

    private void givenSubmissions(ExerciseSubmission... submissions) {
        when(submissionRepository.findWithLessonByUser(USER_ID, SubmissionStatus.COMPLETED, GradingStatus.GRADED))
                .thenReturn(List.of(submissions));
    }

    private void givenProgress(LessonProgress... progress) {
        when(progressRepository.findByUserInCourses(eq(USER_ID), anyCollection())).thenReturn(List.of(progress));
    }

    private Lesson lesson(Long id, String name) {
        return Lesson.builder().id(id).lessonName(name).chapter(chapter).build();
    }

    private ExerciseSubmission submission(Instant submittedAt, SnapshotQuestion... questions) {
        return ExerciseSubmission.builder()
                .exercise(exercise201)
                .status(SubmissionStatus.COMPLETED)
                .gradingStatus(GradingStatus.GRADED)
                .submittedAt(submittedAt)
                .snapshot(new SubmissionSnapshot("Bài tập", null, null, null, null, null, List.of(questions)))
                .build();
    }

    private static SnapshotQuestion score(Long questionId, String earned, String max) {
        return SnapshotQuestion.builder()
                .questionId(questionId)
                .score(new BigDecimal(max))
                .result(SnapshotResult.builder().earnedScore(new BigDecimal(earned)).build())
                .build();
    }

    private static LessonProgress progress(Lesson lesson, boolean completed, Instant updatedAt) {
        LessonProgress p = LessonProgress.builder().lesson(lesson).isCompleted(completed).build();
        p.setUpdatedAt(updatedAt);
        return p;
    }

    private static AttemptRow attemptRow(Long exerciseId, GradingStatus grading, String score, Instant at) {
        AttemptRow row = mock(AttemptRow.class);
        when(row.getExerciseId()).thenReturn(exerciseId);
        when(row.getGradingStatus()).thenReturn(grading);
        when(row.getScore()).thenReturn(score == null ? null : new BigDecimal(score));
        when(row.getMaxScore()).thenReturn(BigDecimal.TEN);
        when(row.getSubmittedAt()).thenReturn(at);
        return row;
    }

    private static QuestionTag tag(Long id, String tag) {
        return new QuestionTag() {
            @Override
            public Long getId() {
                return id;
            }

            @Override
            public String getTag() {
                return tag;
            }
        };
    }
}
