package vn.elearning.backend_elearing.exercises.service.impl;

import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import org.mockito.Spy;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionStatisticsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.SubmissionCourseResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.SubmissionStatistics;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExerciseSubmissionHistoryTest {
    @Mock
    private ExerciseSubmissionRepository submissionRepository;
    @Mock
    private ExerciseRepository exerciseRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CourseRepository courseRepository = mock(CourseRepository.class);
    private final EssayGradingService essayGradingService = mock(EssayGradingService.class);
    @Spy
    private ExerciseAccess exerciseAccess = new ExerciseAccess(userRepository, courseRepository);
    @Spy
    private SubmissionAnswerValidator answerValidator = new SubmissionAnswerValidator();
    @Spy
    private SubmissionGrader grader = new SubmissionGrader(essayGradingService, null);
    @Spy
    private SubmissionMapper submissionMapper = new SubmissionMapper();
    @InjectMocks
    private ExerciseSubmissionServiceImpl service;

    @Test
    void returnsResultOfSubmittedAttempt() {
        when(submissionRepository.findByIdAndUser_Id(101L, 7L))
                .thenReturn(Optional.of(submission(SubmissionStatus.COMPLETED, GradingStatus.GRADED)));

        ExerciseSubmissionResponse response = service.getSubmission(101L, 7L);

        assertEquals("101", response.submissionId());
        assertEquals(GradingStatus.GRADED, response.gradingStatus());
        // Đủ để quay về bài học chứa đề
        assertEquals("99", response.courseId());
        assertEquals("11", response.lessonId());
        assertTrue(response.results().getFirst().isCorrect());
    }

    @Test
    void hidesAttemptOfAnotherUser() {
        when(submissionRepository.findByIdAndUser_Id(101L, 7L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.getSubmission(101L, 7L));

        assertEquals(ErrorCode.SUBMISSION_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    void rejectsAttemptStillInProgress() {
        when(submissionRepository.findByIdAndUser_Id(101L, 7L))
                .thenReturn(Optional.of(submission(SubmissionStatus.IN_PROGRESS, null)));

        AppException exception = assertThrows(AppException.class, () -> service.getSubmission(101L, 7L));

        assertEquals(ErrorCode.SUBMISSION_NOT_SUBMITTED, exception.getErrorCode());
    }

    @Test
    void listsAllAttemptsNewestFirst() {
        ExerciseSubmission submission = submission(SubmissionStatus.COMPLETED, GradingStatus.GRADED);
        when(submissionRepository.findByUser_Id(eq(7L), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(submission), invocation.getArgument(1), 11));

        PageResponse<ExerciseSubmissionSummaryResponse> response = service.getMySubmissions(7L, null, null, 2, 10);

        // Trang 2 (1-based) ứng với trang 1 của Spring, sắp startedAt giảm dần
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(submissionRepository).findByUser_Id(eq(7L), pageable.capture());
        assertEquals(PageRequest.of(1, 10, Sort.by("startedAt").descending()), pageable.getValue());
        verify(submissionRepository, never()).findByUser_IdAndExercise_Id(any(), any(), any());
        assertEquals(2, response.page());
        assertEquals(11, response.totalElements());
        assertEquals(2, response.totalPages());
        ExerciseSubmissionSummaryResponse summary = response.content().getFirst();
        assertEquals("101", summary.submissionId());
        assertEquals("10", summary.exerciseId());
        assertEquals("Đề", summary.exerciseTitle());
        assertEquals(Difficulty.EASY, summary.difficulty());
        assertEquals(ExerciseType.MULTIPLE_CHOICE, summary.exerciseType());
        assertEquals(30, summary.timeLimit());
        assertEquals(1, summary.correctCount());
    }

    @Test
    void filtersAttemptsByExercise() {
        when(submissionRepository.findByUser_IdAndExercise_Id(eq(7L), eq(10L), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(), invocation.getArgument(2), 0));

        PageResponse<ExerciseSubmissionSummaryResponse> response = service.getMySubmissions(7L, 10L, 99L, 1, 10);

        assertEquals(1, response.page());
        assertTrue(response.content().isEmpty());
        verify(submissionRepository, never()).findByUser_Id(any(), any());
        verify(submissionRepository, never()).findByUser_IdAndExercise_Lesson_Chapter_Course_Id(any(), any(), any());
    }

    @Test
    void filtersAttemptsByCourse() {
        ExerciseSubmission submission = submission(SubmissionStatus.COMPLETED, GradingStatus.GRADED);
        when(submissionRepository.findByUser_IdAndExercise_Lesson_Chapter_Course_Id(eq(7L), eq(99L), any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(submission), invocation.getArgument(2), 1));

        PageResponse<ExerciseSubmissionSummaryResponse> response = service.getMySubmissions(7L, null, 99L, 1, 10);

        assertEquals(1, response.totalElements());
        assertEquals("101", response.content().getFirst().submissionId());
        verify(submissionRepository, never()).findByUser_Id(any(), any());
    }

    @Test
    void listsCoursesWithAttemptCount() {
        when(submissionRepository.countByCourse(7L)).thenReturn(List.of(courseCount(99L, "Java OOP", 4)));

        List<SubmissionCourseResponse> response = service.getMySubmissionCourses(7L);

        assertEquals(1, response.size());
        assertEquals("99", response.getFirst().courseId());
        assertEquals("Java OOP", response.getFirst().courseTitle());
        assertEquals(4, response.getFirst().submissionCount());
    }

    private static ExerciseSubmissionRepository.CourseSubmissionCount courseCount(Long id, String title, long count) {
        return new ExerciseSubmissionRepository.CourseSubmissionCount() {
            @Override
            public Long getCourseId() {
                return id;
            }

            @Override
            public String getCourseTitle() {
                return title;
            }

            @Override
            public Long getSubmissionCount() {
                return count;
            }
        };
    }

    @Test
    void rejectsInvalidPaging() {
        AppException exception = assertThrows(AppException.class, () -> service.getMySubmissions(7L, null, null, 0, 10));

        assertEquals(ErrorCode.INVALID_REQUEST, exception.getErrorCode());
        verifyNoInteractions(submissionRepository);
    }

    @Test
    void computesStatisticsFromGradedAttempts() {
        when(submissionRepository.getStatistics(7L, SubmissionStatus.COMPLETED, GradingStatus.GRADED))
                .thenReturn(stats(5, 30, 20, 7.4567, 2));

        ExerciseSubmissionStatisticsResponse response = service.getMyStatistics(7L);

        assertEquals(5, response.totalSubmissions());
        assertEquals(30, response.totalQuestions());
        assertEquals(20, response.totalCorrect());
        assertEquals(10, response.totalWrong());
        assertEquals(new BigDecimal("7.46"), response.avgScore());
        assertEquals(new BigDecimal("66.67"), response.accuracy());
        assertEquals(2, response.perfectScores());
    }

    @Test
    void returnsZeroStatisticsWithoutGradedAttempts() {
        when(submissionRepository.getStatistics(7L, SubmissionStatus.COMPLETED, GradingStatus.GRADED))
                .thenReturn(stats(0, 0, 0, null, 0));

        ExerciseSubmissionStatisticsResponse response = service.getMyStatistics(7L);

        assertEquals(0, response.totalSubmissions());
        assertEquals(BigDecimal.ZERO, response.avgScore());
        assertEquals(BigDecimal.ZERO, response.accuracy());
    }

    // Lượt trắc nghiệm một câu, học viên chọn đúng đáp án 30
    private ExerciseSubmission submission(SubmissionStatus status, GradingStatus gradingStatus) {
        boolean submitted = status != SubmissionStatus.IN_PROGRESS;
        SubmissionSnapshot.SnapshotQuestion question = SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(12L).orderIndex(1).content("1 + 1 = ?").questionType(QuestionType.SINGLE_CHOICE)
                .score(new BigDecimal("2")).explanation("Giải thích")
                .options(List.of(SubmissionSnapshot.SnapshotOption.builder()
                        .optionId(30L).orderIndex(1).content("2").correct(true).build()))
                .answer(submitted ? new SubmissionSnapshot.SnapshotAnswer(List.of(30L), null) : null)
                .result(submitted ? SubmissionSnapshot.SnapshotResult.builder()
                        .correct(true).earnedScore(new BigDecimal("2")).build() : null)
                .build();
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder()
                .title("Đề").exerciseType(ExerciseType.MULTIPLE_CHOICE).difficulty(Difficulty.EASY)
                .timeLimit(30).maxScore(new BigDecimal("2")).questions(List.of(question)).build();
        Instant startedAt = Instant.parse("2026-11-25T08:00:00Z");
        return ExerciseSubmission.builder()
                .id(101L).exercise(Exercise.builder().id(10L).lesson(Lesson.builder().id(11L)
                        .chapter(Chapter.builder().id(100L).course(Course.builder().id(99L).build()).build())
                        .build()).build())
                .status(status).gradingStatus(gradingStatus)
                .startedAt(startedAt).expiresAt(startedAt.plusSeconds(1800))
                .submittedAt(submitted ? startedAt.plusSeconds(600) : null)
                .score(submitted ? new BigDecimal("2") : null).maxScore(new BigDecimal("2"))
                .totalQuestions(1).correctCount(submitted ? 1 : null).snapshot(snapshot)
                .build();
    }

    private SubmissionStatistics stats(long submissions, long questions, long correct, Double avg, long perfect) {
        return new SubmissionStatistics() {
            public Number getTotalSubmissions() { return submissions; }
            public Number getTotalQuestions() { return questions; }
            public Number getTotalCorrect() { return correct; }
            public Number getAvgScore() { return avg; }
            public Number getPerfectScores() { return perfect; }
        };
    }
}
