package vn.elearning.backend_elearing.exercises.service.impl;

import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import org.mockito.Spy;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseQuestion;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExerciseSubmissionServiceImplTest {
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

    private User student;
    private Exercise exercise;

    @BeforeEach
    void setUp() {
        student = User.builder().id(7L).role(UserRole.STUDENT).build();
        Course course = Course.builder().id(3L).build();
        Chapter chapter = Chapter.builder().id(2L).course(course).build();
        Lesson lesson = Lesson.builder().id(1L).chapter(chapter).build();
        exercise = Exercise.builder()
                .id(10L).lesson(lesson).title("Java cơ bản").description("Mô tả")
                .exerciseType(ExerciseType.MULTIPLE_CHOICE).difficulty(Difficulty.EASY)
                .timeLimit(30).status(ExerciseStatus.PUBLISHED).maxScore(new BigDecimal("2"))
                .build();
        Question question = Question.builder()
                .id(12L).content("1 + 1 = ?")
                .questionType(QuestionType.SINGLE_CHOICE).score(new BigDecimal("2"))
                .explanation("Phép cộng").build();
        question.getOptions().add(Option.builder().id(30L).question(question).orderIndex(1).content("2").isCorrect(true).build());
        question.getOptions().add(Option.builder().id(31L).question(question).orderIndex(2).content("3").isCorrect(false).build());
        exercise.getExerciseQuestions().add(ExerciseQuestion.builder()
                .exercise(exercise).question(question).orderIndex(1).score(new BigDecimal("2")).build());

        when(userRepository.findById(7L)).thenReturn(Optional.of(student));
        when(exerciseRepository.findWithChapterById(10L)).thenReturn(Optional.of(exercise));
        when(enrollmentRepository.findByUserIdAndCourseId(7L, 3L))
                .thenReturn(Optional.of(Enrollment.builder().status(EnrollmentStatus.ACTIVE).build()));
        when(submissionRepository.findByUser_IdAndExercise_IdAndStatus(7L, 10L, SubmissionStatus.IN_PROGRESS))
                .thenReturn(Optional.empty());
        when(submissionRepository.save(any(ExerciseSubmission.class))).thenAnswer(invocation -> {
            ExerciseSubmission submission = invocation.getArgument(0);
            if (submission.getId() == null) {
                submission.setId(101L);
            }
            return submission;
        });
    }

    @Test
    void createsNewSubmissionWithSnapshotAndHidesAnswers() {
        Instant before = Instant.now();

        StartExerciseSubmissionResponse response = service.startExercise(10L, 7L);

        // Lớp ngoài: thông tin phiên
        assertEquals("101", response.submissionId());
        assertEquals(SubmissionStatus.IN_PROGRESS, response.submissionStatus());
        assertFalse(response.startedAt().isBefore(before.minusMillis(1)));
        assertEquals(response.startedAt().plus(Duration.ofMinutes(30)), response.expiresAt());
        assertTrue(response.remainingSeconds() > 1790 && response.remainingSeconds() <= 1800);

        // Thông tin chung + nội dung đề
        assertEquals("10", response.exercise().id());
        assertEquals("Java cơ bản", response.exercise().title());
        assertEquals(30, response.exercise().timeLimit());
        StartExerciseQuestion question = response.exercise().questions().getFirst();
        assertEquals("12", question.id());
        assertEquals(List.of("30", "31"), question.options().stream().map(o -> o.id()).toList());

        // Snapshot giữ đáp án để chấm sau này
        verify(submissionRepository).save(argThat(submission -> {
            SubmissionSnapshot.SnapshotQuestion snapshotQuestion = submission.getSnapshot().questions().getFirst();
            return submission.getUser() == student
                    && submission.getTotalQuestions() == 1
                    && snapshotQuestion.options().getFirst().correct()
                    && "Phép cộng".equals(snapshotQuestion.explanation());
        }));
    }

    @Test
    void returnsExistingSubmissionWhenStillInProgress() {
        ExerciseSubmission existing = existingSubmission(Instant.now().plus(Duration.ofMinutes(10)));
        when(submissionRepository.findByUser_IdAndExercise_IdAndStatus(7L, 10L, SubmissionStatus.IN_PROGRESS))
                .thenReturn(Optional.of(existing));

        StartExerciseSubmissionResponse response = service.startExercise(10L, 7L);

        assertEquals("55", response.submissionId());
        assertEquals(existing.getExpiresAt(), response.expiresAt());
        assertTrue(response.remainingSeconds() > 590 && response.remainingSeconds() <= 600);
        // Đề trả về lấy từ snapshot cũ, không phải đề hiện tại
        assertEquals("Đề cũ", response.exercise().title());
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void timesOutExpiredSubmissionThenCreatesNewOne() {
        ExerciseSubmission expired = existingSubmission(Instant.now().minusSeconds(5));
        when(submissionRepository.findByUser_IdAndExercise_IdAndStatus(7L, 10L, SubmissionStatus.IN_PROGRESS))
                .thenReturn(Optional.of(expired));

        StartExerciseSubmissionResponse response = service.startExercise(10L, 7L);

        assertEquals(SubmissionStatus.TIMEOUT, expired.getStatus());
        assertEquals("101", response.submissionId());
        assertEquals("Java cơ bản", response.exercise().title());
        verify(submissionRepository, times(2)).save(any());
        verify(submissionRepository).flush();
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"TEACHER", "ADMIN"})
    void rejectsNonStudent(UserRole role) {
        student.setRole(role);

        assertError(ErrorCode.FORBIDDEN);
    }

    @ParameterizedTest
    @EnumSource(value = ExerciseStatus.class, names = {"DRAFT", "ARCHIVED"})
    void rejectsExerciseNotPublished(ExerciseStatus status) {
        exercise.setStatus(status);

        assertError(ErrorCode.EXERCISE_NOT_AVAILABLE);
    }

    @Test
    void rejectsMissingExercise() {
        when(exerciseRepository.findWithChapterById(10L)).thenReturn(Optional.empty());

        assertError(ErrorCode.EXERCISE_NOT_FOUND);
    }

    @Test
    void rejectsStudentNotEnrolled() {
        when(enrollmentRepository.findByUserIdAndCourseId(7L, 3L)).thenReturn(Optional.empty());

        assertError(ErrorCode.EXERCISE_NOT_ENROLLED);
    }

    @Test
    void acceptsCompletedEnrollment() {
        when(enrollmentRepository.findByUserIdAndCourseId(7L, 3L))
                .thenReturn(Optional.of(Enrollment.builder().status(EnrollmentStatus.COMPLETED).build()));

        assertEquals("101", service.startExercise(10L, 7L).submissionId());
    }

    private ExerciseSubmission existingSubmission(Instant expiresAt) {
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder()
                .title("Đề cũ").exerciseType(ExerciseType.MULTIPLE_CHOICE).difficulty(Difficulty.EASY)
                .timeLimit(30).maxScore(new BigDecimal("2"))
                .questions(List.of(SubmissionSnapshot.SnapshotQuestion.builder()
                        .questionId(12L).orderIndex(1).content("Câu cũ")
                        .questionType(QuestionType.SINGLE_CHOICE).score(new BigDecimal("2"))
                        .options(List.of(SubmissionSnapshot.SnapshotOption.builder()
                                .optionId(30L).orderIndex(1).content("2").correct(true).build()))
                        .build()))
                .build();
        return ExerciseSubmission.builder()
                .id(55L).user(student).exercise(exercise).status(SubmissionStatus.IN_PROGRESS)
                .startedAt(expiresAt.minus(Duration.ofMinutes(30))).expiresAt(expiresAt)
                .maxScore(new BigDecimal("2")).totalQuestions(1).snapshot(snapshot)
                .build();
    }

    private void assertError(ErrorCode errorCode) {
        AppException exception = assertThrows(AppException.class, () -> service.startExercise(10L, 7L));
        assertEquals(errorCode, exception.getErrorCode());
        verify(submissionRepository, never()).save(any());
    }
}
