package vn.elearning.backend_elearing.exercises.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.exercises.dto.response.CourseExerciseStatsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsRowResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository.ExerciseScoreAggregate;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository.ScoreAggregate;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExerciseStatisticsServiceImplTest {
    private static final long TEACHER_ID = 7L;
    private static final long COURSE_ID = 99L;
    private static final long EXERCISE_ID = 10L;

    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private ExerciseRepository exerciseRepository;
    @Mock
    private ExerciseSubmissionRepository submissionRepository;
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CourseRepository courseRepository = mock(CourseRepository.class);
    @Spy
    private ExerciseAccess exerciseAccess = new ExerciseAccess(userRepository, courseRepository);
    @InjectMocks
    private ExerciseStatisticsServiceImpl service;

    private User teacher;
    private Course course;
    private Lesson lesson;

    @BeforeEach
    void setUp() {
        teacher = User.builder().id(TEACHER_ID).role(UserRole.TEACHER).build();
        course = Course.builder().id(COURSE_ID).title("Java OOP").teacher(teacher).build();
        lesson = Lesson.builder().id(11L).lessonName("Kế thừa")
                .chapter(Chapter.builder().id(100L).course(course).build()).build();
        when(userRepository.findById(TEACHER_ID)).thenReturn(Optional.of(teacher));
        when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
    }

    @Test
    void courseStatsFillsEveryEnumAndComputesPassRate() {
        when(questionRepository.countByTypeAndDifficulty(COURSE_ID)).thenReturn(List.of(
                typeCount(QuestionType.SINGLE_CHOICE, Difficulty.EASY, 3),
                typeCount(QuestionType.SINGLE_CHOICE, Difficulty.HARD, 1),
                typeCount(QuestionType.ESSAY, Difficulty.EASY, 2)));
        when(exerciseRepository.countByStatusOfCourse(COURSE_ID)).thenReturn(List.of(
                statusCount(ExerciseStatus.PUBLISHED, 2), statusCount(ExerciseStatus.DRAFT, 1)));
        when(submissionRepository.aggregateByCourse(eq(COURSE_ID), eq(SubmissionStatus.COMPLETED),
                eq(GradingStatus.GRADED), eq(new BigDecimal("5"))))
                .thenReturn(aggregate(null, 3, 2, 6.666666, 10, 2, 2));
        when(submissionRepository.countByExercise_Lesson_Chapter_Course_IdAndStatusAndGradingStatusIn(
                eq(COURSE_ID), eq(SubmissionStatus.COMPLETED), any())).thenReturn(1L);

        CourseExerciseStatsResponse response = service.getCourseStats(COURSE_ID, TEACHER_ID);

        assertEquals("99", response.courseId());
        assertEquals(6, response.questions().total());
        assertEquals(4L, response.questions().byType().get(QuestionType.SINGLE_CHOICE));
        assertEquals(0L, response.questions().byType().get(QuestionType.CODE));
        assertEquals(5L, response.questions().byDifficulty().get(Difficulty.EASY));
        assertEquals(0L, response.questions().byDifficulty().get(Difficulty.MEDIUM));
        assertEquals(3, response.exercises().total());
        assertEquals(0L, response.exercises().byStatus().get(ExerciseStatus.ARCHIVED));
        assertEquals(3, response.submissions().attempts());
        assertEquals(new BigDecimal("6.67"), response.submissions().avgScore());
        assertEquals(new BigDecimal("66.67"), response.submissions().passRate());
        assertEquals(1, response.submissions().pendingGrading());
    }

    @Test
    void courseWithoutAttemptsHasNullScores() {
        when(submissionRepository.aggregateByCourse(anyLong(), any(), any(), any()))
                .thenReturn(aggregate(null, 0, 0, null, null, null, 0));

        CourseExerciseStatsResponse response = service.getCourseStats(COURSE_ID, TEACHER_ID);

        assertEquals(0, response.submissions().attempts());
        assertNull(response.submissions().avgScore());
        assertNull(response.submissions().passRate());
        assertEquals(0, response.questions().total());
    }

    @Test
    void rejectsStudentAndCourseOfOtherTeacher() {
        when(userRepository.findById(8L)).thenReturn(Optional.of(User.builder().id(8L).role(UserRole.STUDENT).build()));
        AppException forbidden = assertThrows(AppException.class, () -> service.getCourseStats(COURSE_ID, 8L));
        assertEquals(ErrorCode.FORBIDDEN, forbidden.getErrorCode());

        when(userRepository.findById(9L)).thenReturn(Optional.of(User.builder().id(9L).role(UserRole.TEACHER).build()));
        AppException notFound = assertThrows(AppException.class, () -> service.getCourseStats(COURSE_ID, 9L));
        assertEquals(ErrorCode.COURSE_NOT_FOUND, notFound.getErrorCode());

        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(EXERCISE_ID, 9L)).thenReturn(Optional.empty());
        AppException noExercise = assertThrows(AppException.class, () -> service.getExerciseDetail(EXERCISE_ID, 9L));
        assertEquals(ErrorCode.EXERCISE_NOT_FOUND, noExercise.getErrorCode());
    }

    @Test
    void exerciseRowsMergeCountsAndScoresOfPage() {
        Exercise withAttempts = exercise(EXERCISE_ID);
        Exercise withoutAttempts = exercise(12L);
        when(exerciseRepository.search(eq(TEACHER_ID), eq(COURSE_ID), eq(null), eq(ExerciseStatus.PUBLISHED),
                eq(null), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of(withAttempts, withoutAttempts), PageRequest.of(0, 10), 2));
        when(exerciseRepository.countQuestionsByExerciseIds(List.of(EXERCISE_ID, 12L)))
                .thenReturn(List.of(questionCount(EXERCISE_ID, 4)));
        when(submissionRepository.aggregateByExercises(eq(List.of(EXERCISE_ID, 12L)), any(), any(), any()))
                .thenReturn(List.of((ExerciseScoreAggregate) aggregate(EXERCISE_ID, 4, 3, 5.0, 10, 0, 2)));

        PageResponse<ExerciseStatsRowResponse> page =
                service.getExerciseRows(COURSE_ID, ExerciseStatus.PUBLISHED, null, 1, 10, TEACHER_ID);

        ExerciseStatsRowResponse first = page.content().get(0);
        assertEquals(4, first.questionCount());
        assertEquals(4, first.attempts());
        assertEquals(new BigDecimal("5.00"), first.avgScore());
        assertEquals(new BigDecimal("10.00"), first.highestScore());
        assertEquals(new BigDecimal("0.00"), first.lowestScore());
        assertEquals(new BigDecimal("50.00"), first.passRate());
        assertEquals("Kế thừa", first.lessonName());

        ExerciseStatsRowResponse second = page.content().get(1);
        assertEquals(0, second.questionCount());
        assertEquals(0, second.attempts());
        assertNull(second.avgScore());
        assertNull(second.passRate());
    }

    @Test
    void exerciseRowsRejectsPageSizeOverLimit() {
        AppException ex = assertThrows(AppException.class,
                () -> service.getExerciseRows(COURSE_ID, null, null, 1, 51, TEACHER_ID));
        assertEquals(ErrorCode.INVALID_REQUEST, ex.getErrorCode());
    }

    @Test
    void distributionPutsTenInLastBucketAndFiveInSixthBucket() {
        List<ExerciseStatsDetailResponse.ScoreBucket> buckets = ExerciseStatisticsServiceImpl.distribution(List.of(
                scored("10", "10"), scored("5", "10"), scored("4.99", "10"), scored("0", "10"), scored("2", "4")));

        assertEquals(10, buckets.size());
        assertEquals(1, buckets.get(0).count());
        assertEquals(1, buckets.get(4).count());
        assertEquals(2, buckets.get(5).count());
        assertEquals(1, buckets.get(9).count());
        assertEquals(9, buckets.get(9).from());
        assertEquals(10, buckets.get(9).to());
    }

    @Test
    void detailCountsCorrectAnswersAndOptionPicksFromSnapshots() {
        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(EXERCISE_ID, TEACHER_ID))
                .thenReturn(Optional.of(exercise(EXERCISE_ID)));
        when(exerciseRepository.countQuestionsByExerciseIds(List.of(EXERCISE_ID)))
                .thenReturn(List.of(questionCount(EXERCISE_ID, 2)));
        when(submissionRepository.aggregateByExercises(eq(List.of(EXERCISE_ID)), any(), any(), any()))
                .thenReturn(List.of((ExerciseScoreAggregate) aggregate(EXERCISE_ID, 2, 2, 5.0, 7.5, 2.5, 1)));
        // Lượt mới nhất trước: lượt 1 chọn đúng cả hai đáp án, lượt 2 chỉ chọn một
        when(submissionRepository.findByExercise_IdAndStatusAndGradingStatusOrderByStartedAtDesc(
                EXERCISE_ID, SubmissionStatus.COMPLETED, GradingStatus.GRADED))
                .thenReturn(List.of(
                        attempt("7.5", List.of(30L, 31L), true, "2", "5.5"),
                        attempt("2.5", List.of(30L), false, "0", "2.5")));

        ExerciseStatsDetailResponse response = service.getExerciseDetail(EXERCISE_ID, TEACHER_ID);

        assertEquals(2, response.exercise().questionCount());
        assertEquals(new BigDecimal("50.00"), response.exercise().passRate());
        assertEquals(2, response.questions().size());

        ExerciseStatsDetailResponse.QuestionStats choice = response.questions().get(0);
        assertEquals("12", choice.questionId());
        assertEquals(QuestionType.MULTIPLE_CHOICE, choice.questionType());
        assertEquals(2, choice.answered());
        assertEquals(1, choice.correctCount());
        assertEquals(new BigDecimal("50.00"), choice.correctRate());
        assertEquals(new BigDecimal("25.00"), choice.avgScoreRate());
        assertEquals(2, choice.options().get(0).pickCount());
        assertEquals(1, choice.options().get(1).pickCount());
        assertEquals(0, choice.options().get(2).pickCount());

        ExerciseStatsDetailResponse.QuestionStats essay = response.questions().get(1);
        assertEquals(QuestionType.ESSAY, essay.questionType());
        assertNull(essay.correctRate());
        assertNull(essay.options());
        assertEquals(new BigDecimal("66.67"), essay.avgScoreRate());
        assertTrue(essay.content().length() <= 200);
    }

    @Test
    void detailOfExerciseWithoutAttemptsIsEmpty() {
        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(EXERCISE_ID, TEACHER_ID))
                .thenReturn(Optional.of(exercise(EXERCISE_ID)));
        when(submissionRepository.aggregateByExercises(any(), any(), any(), any())).thenReturn(List.of());
        when(submissionRepository.findByExercise_IdAndStatusAndGradingStatusOrderByStartedAtDesc(
                anyLong(), any(), any())).thenReturn(List.of());

        ExerciseStatsDetailResponse response = service.getExerciseDetail(EXERCISE_ID, TEACHER_ID);

        assertEquals(0, response.exercise().attempts());
        assertNull(response.exercise().avgScore());
        assertTrue(response.questions().isEmpty());
        assertTrue(response.distribution().stream().allMatch(bucket -> bucket.count() == 0));
    }

    private Exercise exercise(long id) {
        return Exercise.builder().id(id).title("Đề " + id).lesson(lesson).status(ExerciseStatus.PUBLISHED)
                .exerciseType(ExerciseType.MULTIPLE_CHOICE).difficulty(Difficulty.EASY)
                .timeLimit(30).maxScore(BigDecimal.TEN).build();
    }

    private static ExerciseSubmission scored(String score, String max) {
        return ExerciseSubmission.builder().score(new BigDecimal(score)).maxScore(new BigDecimal(max)).build();
    }

    // Đề 2 câu: câu chọn nhiều (điểm 4) và câu tự luận (điểm 6)
    private static ExerciseSubmission attempt(String score, List<Long> picked, boolean correct,
                                              String choiceEarned, String essayEarned) {
        List<SubmissionSnapshot.SnapshotOption> options = List.of(
                option(30L, 1, true), option(31L, 2, true), option(32L, 3, false));
        SubmissionSnapshot.SnapshotQuestion choice = SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(12L).orderIndex(1).content("Chọn các từ khóa Java").questionType(QuestionType.MULTIPLE_CHOICE)
                .score(new BigDecimal("4")).options(options)
                .answer(new SubmissionSnapshot.SnapshotAnswer(picked, null))
                .result(SubmissionSnapshot.SnapshotResult.builder()
                        .correct(correct).earnedScore(new BigDecimal(choiceEarned)).build())
                .build();
        SubmissionSnapshot.SnapshotQuestion essay = SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(20L).orderIndex(2).content("x".repeat(300)).questionType(QuestionType.ESSAY)
                .score(new BigDecimal("6"))
                .answer(new SubmissionSnapshot.SnapshotAnswer(null, "bài làm"))
                .result(SubmissionSnapshot.SnapshotResult.builder()
                        .earnedScore(new BigDecimal(essayEarned)).build())
                .build();
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder().title("Đề").questions(List.of(choice, essay)).build();
        return ExerciseSubmission.builder().score(new BigDecimal(score)).maxScore(BigDecimal.TEN)
                .status(SubmissionStatus.COMPLETED).gradingStatus(GradingStatus.GRADED)
                .startedAt(Instant.parse("2026-12-18T08:00:00Z")).snapshot(snapshot).build();
    }

    private static SubmissionSnapshot.SnapshotOption option(long id, int order, boolean correct) {
        return SubmissionSnapshot.SnapshotOption.builder()
                .optionId(id).orderIndex(order).content("Đáp án " + id).correct(correct).build();
    }

    private static QuestionRepository.TypeDifficultyCount typeCount(QuestionType type, Difficulty difficulty, long count) {
        return new QuestionRepository.TypeDifficultyCount() {
            public QuestionType getQuestionType() { return type; }
            public Difficulty getDifficulty() { return difficulty; }
            public Long getQuestionCount() { return count; }
        };
    }

    private static ExerciseRepository.StatusCount statusCount(ExerciseStatus status, long count) {
        return new ExerciseRepository.StatusCount() {
            public ExerciseStatus getStatus() { return status; }
            public Long getExerciseCount() { return count; }
        };
    }

    private static ExerciseRepository.QuestionCount questionCount(long exerciseId, long count) {
        return new ExerciseRepository.QuestionCount() {
            public Long getExerciseId() { return exerciseId; }
            public Long getQuestionCount() { return count; }
        };
    }

    private static ScoreAggregate aggregate(Long exerciseId, long attempts, long students, Number avg,
                                            Number highest, Number lowest, long passed) {
        return new ExerciseScoreAggregate() {
            public Long getExerciseId() { return exerciseId; }
            public Long getAttempts() { return attempts; }
            public Long getStudents() { return students; }
            public Number getAvgScore() { return avg; }
            public Number getHighestScore() { return highest; }
            public Number getLowestScore() { return lowest; }
            public Number getPassed() { return passed; }
        };
    }
}
