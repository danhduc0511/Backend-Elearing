package vn.elearning.backend_elearing.exercises.service.impl;

import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import org.mockito.Spy;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseSubmissionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionResultResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.ai.dto.response.EssayGrade;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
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
class ExerciseSubmissionSubmitTest {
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

    // Đề trắc nghiệm: câu 12 chọn một (đáp án 30), câu 13 chọn nhiều (đáp án 33, 35)
    private ExerciseSubmission choiceSubmission() {
        return submission(ExerciseType.MULTIPLE_CHOICE, List.of(
                choiceQuestion(12L, 1, QuestionType.SINGLE_CHOICE, List.of(option(30L, true), option(31L, false))),
                choiceQuestion(13L, 2, QuestionType.MULTIPLE_CHOICE,
                        List.of(option(33L, true), option(34L, false), option(35L, true)))));
    }

    // Đề tự luận: câu 20, tối đa 10 điểm
    private ExerciseSubmission essaySubmission() {
        return submission(ExerciseType.ESSAY, List.of(essayQuestion(20L, 1)));
    }

    private SubmissionSnapshot.SnapshotQuestion essayQuestion(Long id, int orderIndex) {
        return SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(id).orderIndex(orderIndex).content("Trình bày OOP").questionType(QuestionType.ESSAY)
                .score(new BigDecimal("10")).rubric("Đủ 4 tính chất").build();
    }

    @Test
    void gradesChoiceExerciseByExactAnswerSet() {
        givenSubmission(choiceSubmission());

        ExerciseSubmissionResponse response = service.submitExercise(request(
                new UserAnswer("12", List.of("30"), null),
                new UserAnswer("13", List.of("33"), null)), 7L);

        // Câu 12 đúng, câu 13 chọn thiếu đáp án nên sai
        assertEquals(SubmissionStatus.COMPLETED, response.submissionStatus());
        assertEquals(GradingStatus.GRADED, response.gradingStatus());
        assertEquals(0, new BigDecimal("2").compareTo(response.totalScore()));
        assertEquals(1, response.correctCount());
        QuestionResultResponse second = response.results().get(1);
        assertFalse(second.isCorrect());
        assertEquals(List.of("33"), second.userSelectedOptionIds());
        assertEquals(List.of("33", "35"), second.correctOptionIds());
        assertEquals("Giải thích", second.explanation());
    }

    @Test
    void multipleChoiceNeedsAllCorrectOptions() {
        givenSubmission(choiceSubmission());

        ExerciseSubmissionResponse response = service.submitExercise(request(
                new UserAnswer("13", List.of("33", "35"), null)), 7L);

        assertTrue(response.results().get(1).isCorrect());
        assertEquals(0, new BigDecimal("2").compareTo(response.totalScore()));
    }

    @Test
    void blankAnswersScoreZero() {
        ExerciseSubmission submission = choiceSubmission();
        givenSubmission(submission);

        ExerciseSubmissionResponse response = service.submitExercise(request(), 7L);

        assertEquals(0, BigDecimal.ZERO.compareTo(response.totalScore()));
        assertEquals(0, response.correctCount());
        assertEquals(List.of(), response.results().getFirst().userSelectedOptionIds());
        assertNull(submission.getSnapshot().questions().getFirst().answer());
    }

    @Test
    void savesAnswersAndResultsIntoSnapshot() {
        ExerciseSubmission submission = choiceSubmission();
        givenSubmission(submission);

        service.submitExercise(request(new UserAnswer("12", List.of("30"), null)), 7L);

        SubmissionSnapshot.SnapshotQuestion first = submission.getSnapshot().questions().getFirst();
        assertEquals(List.of(30L), first.answer().optionIds());
        assertTrue(first.result().correct());
        assertNotNull(submission.getSubmittedAt());
        assertNotNull(submission.getGradedAt());
        verify(submissionRepository).save(submission);
    }

    @Test
    void gradesEssayWithAiBeforeResponding() {
        ExerciseSubmission submission = essaySubmission();
        givenSubmission(submission);
        when(essayGradingService.grade("Trình bày OOP", "Đủ 4 tính chất", new BigDecimal("10"), "Đóng gói là ..."))
                .thenReturn(new EssayGrade(new BigDecimal("7.5"), "Đủ ý", "Thiếu ví dụ", "Thêm ví dụ"));

        ExerciseSubmissionResponse response = service.submitExercise(request(
                new UserAnswer("20", null, "  Đóng gói là ...  ")), 7L);

        // AI chấm xong mới trả kết quả
        assertEquals(SubmissionStatus.COMPLETED, response.submissionStatus());
        assertEquals(GradingStatus.GRADED, response.gradingStatus());
        assertEquals(0, new BigDecimal("7.5").compareTo(response.totalScore()));
        assertNull(response.correctCount());
        assertNull(response.failureMessage());
        assertNotNull(submission.getGradedAt());
        QuestionResultResponse result = response.results().getFirst();
        assertEquals("Đóng gói là ...", result.answerText());
        assertEquals(0, new BigDecimal("7.5").compareTo(result.score()));
        assertEquals("Đủ ý", result.feedback().strengths());
        assertEquals("Thiếu ví dụ", result.feedback().weaknesses());
        assertEquals("Thêm ví dụ", result.feedback().improvements());
        assertNull(result.options());
    }

    @Test
    void clampsAiScoreIntoQuestionRange() {
        givenSubmission(essaySubmission());
        when(essayGradingService.grade(any(), any(), any(), any()))
                .thenReturn(new EssayGrade(new BigDecimal("12"), "a", "b", "c"));

        ExerciseSubmissionResponse response = service.submitExercise(request(
                new UserAnswer("20", null, "Bài làm")), 7L);

        assertEquals(0, new BigDecimal("10").compareTo(response.totalScore()));
    }

    @Test
    void clampsNegativeAiScoreToZero() {
        givenSubmission(essaySubmission());
        when(essayGradingService.grade(any(), any(), any(), any()))
                .thenReturn(new EssayGrade(new BigDecimal("-3"), "a", "b", "c"));

        ExerciseSubmissionResponse response = service.submitExercise(request(
                new UserAnswer("20", null, "Bài làm")), 7L);

        assertEquals(0, BigDecimal.ZERO.compareTo(response.totalScore()));
    }

    @Test
    void blankEssayScoresZeroWithoutCallingAi() {
        ExerciseSubmission submission = essaySubmission();
        givenSubmission(submission);

        ExerciseSubmissionResponse response = service.submitExercise(request(
                new UserAnswer("20", null, "   ")), 7L);

        assertEquals(GradingStatus.GRADED, response.gradingStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(response.totalScore()));
        assertNull(response.results().getFirst().answerText());
        assertNull(response.results().getFirst().feedback());
        assertNull(submission.getSnapshot().questions().getFirst().answer());
        verifyNoInteractions(essayGradingService);
    }

    @Test
    void marksFailedWhenAiErrors() {
        ExerciseSubmission submission = essaySubmission();
        givenSubmission(submission);
        when(essayGradingService.grade(any(), any(), any(), any()))
                .thenThrow(new RuntimeException("Gemini 503"));

        ExerciseSubmissionResponse response = service.submitExercise(request(
                new UserAnswer("20", null, "Đóng gói là ...")), 7L);

        // Vẫn nộp thành công, bài làm được giữ
        assertEquals(SubmissionStatus.COMPLETED, response.submissionStatus());
        assertEquals(GradingStatus.FAILED, response.gradingStatus());
        assertNull(response.totalScore());
        assertNotNull(response.failureMessage());
        assertFalse(response.failureMessage().contains("Gemini"));
        assertEquals("RuntimeException: Gemini 503", submission.getGradingError());
        assertNull(submission.getGradedAt());
        assertEquals("Đóng gói là ...", submission.getSnapshot().questions().getFirst().answer().text());
        verify(submissionRepository).save(submission);
    }

    @Test
    void stopsCallingAiAfterFirstError() {
        givenSubmission(submission(ExerciseType.ESSAY, List.of(essayQuestion(20L, 1), essayQuestion(21L, 2))));
        when(essayGradingService.grade(any(), any(), any(), any()))
                .thenThrow(new RuntimeException("timeout"));

        ExerciseSubmissionResponse response = service.submitExercise(request(
                new UserAnswer("20", null, "Bài 1"),
                new UserAnswer("21", null, "Bài 2")), 7L);

        assertEquals(GradingStatus.FAILED, response.gradingStatus());
        verify(essayGradingService, times(1)).grade(any(), any(), any(), any());
    }

    @Test
    void rejectsQuestionOutsideExercise() {
        givenSubmission(choiceSubmission());

        assertError(ErrorCode.SUBMISSION_INVALID_ANSWER, request(new UserAnswer("99", List.of("30"), null)));
    }

    @Test
    void rejectsOptionOfAnotherQuestion() {
        givenSubmission(choiceSubmission());

        assertError(ErrorCode.SUBMISSION_INVALID_ANSWER, request(new UserAnswer("12", List.of("33"), null)));
    }

    @Test
    void rejectsTwoOptionsForSingleChoice() {
        givenSubmission(choiceSubmission());

        assertError(ErrorCode.SUBMISSION_INVALID_ANSWER, request(new UserAnswer("12", List.of("30", "31"), null)));
    }

    @Test
    void rejectsDuplicateQuestion() {
        givenSubmission(choiceSubmission());

        assertError(ErrorCode.SUBMISSION_INVALID_ANSWER, request(
                new UserAnswer("12", List.of("30"), null),
                new UserAnswer("12", List.of("31"), null)));
    }

    @Test
    void rejectsTextForChoiceQuestion() {
        givenSubmission(choiceSubmission());

        assertError(ErrorCode.SUBMISSION_INVALID_ANSWER, request(new UserAnswer("12", null, "A")));
    }

    @Test
    void rejectsSubmissionOfAnotherStudent() {
        when(submissionRepository.findByIdAndUser_Id(101L, 7L)).thenReturn(Optional.empty());

        assertError(ErrorCode.SUBMISSION_NOT_FOUND, request());
    }

    @Test
    void rejectsSecondSubmit() {
        ExerciseSubmission submission = choiceSubmission();
        submission.setStatus(SubmissionStatus.COMPLETED);
        givenSubmission(submission);

        assertError(ErrorCode.SUBMISSION_NOT_IN_PROGRESS, request());
    }

    @Test
    void acceptsSubmitWithinGracePeriod() {
        ExerciseSubmission submission = choiceSubmission();
        submission.setExpiresAt(Instant.now().minusSeconds(10));
        givenSubmission(submission);

        assertEquals(SubmissionStatus.COMPLETED, service.submitExercise(request(), 7L).submissionStatus());
    }

    @Test
    void timesOutLateSubmit() {
        ExerciseSubmission submission = choiceSubmission();
        submission.setExpiresAt(Instant.now().minusSeconds(31));
        givenSubmission(submission);

        AppException exception = assertThrows(AppException.class, () -> service.submitExercise(request(), 7L));

        assertEquals(ErrorCode.SUBMISSION_EXPIRED, exception.getErrorCode());
        assertEquals(SubmissionStatus.TIMEOUT, submission.getStatus());
        verify(submissionRepository).save(submission);
    }

    private void givenSubmission(ExerciseSubmission submission) {
        when(submissionRepository.findByIdAndUser_Id(101L, 7L)).thenReturn(Optional.of(submission));
        when(submissionRepository.save(any(ExerciseSubmission.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private ExerciseSubmission submission(ExerciseType type, List<SubmissionSnapshot.SnapshotQuestion> questions) {
        BigDecimal maxScore = questions.stream().map(SubmissionSnapshot.SnapshotQuestion::score)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder()
                .title("Đề").exerciseType(type).difficulty(Difficulty.EASY).timeLimit(30)
                .maxScore(maxScore).questions(questions).build();
        Instant startedAt = Instant.now().minus(Duration.ofMinutes(5));
        return ExerciseSubmission.builder()
                .id(101L).exercise(Exercise.builder().id(10L).build())
                .status(SubmissionStatus.IN_PROGRESS)
                .startedAt(startedAt).expiresAt(startedAt.plus(Duration.ofMinutes(30)))
                .maxScore(maxScore).totalQuestions(questions.size()).snapshot(snapshot)
                .build();
    }

    private SubmissionSnapshot.SnapshotQuestion choiceQuestion(Long id, int orderIndex, QuestionType type,
                                                               List<SubmissionSnapshot.SnapshotOption> options) {
        return SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(id).orderIndex(orderIndex).content("Câu " + id).questionType(type)
                .score(new BigDecimal("2")).explanation("Giải thích").options(options).build();
    }

    private SubmissionSnapshot.SnapshotOption option(Long id, boolean correct) {
        return SubmissionSnapshot.SnapshotOption.builder()
                .optionId(id).orderIndex(id.intValue()).content("Lựa chọn " + id).correct(correct).build();
    }

    private ExerciseSubmissionRequest request(UserAnswer... answers) {
        return new ExerciseSubmissionRequest("101", List.of(answers));
    }

    private void assertError(ErrorCode errorCode, ExerciseSubmissionRequest request) {
        AppException exception = assertThrows(AppException.class, () -> service.submitExercise(request, 7L));
        assertEquals(errorCode, exception.getErrorCode());
        verify(submissionRepository, never()).save(any());
    }
}
