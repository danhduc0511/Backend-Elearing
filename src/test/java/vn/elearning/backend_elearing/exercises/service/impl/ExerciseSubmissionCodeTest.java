package vn.elearning.backend_elearing.exercises.service.impl;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.coderunner.service.CodeExecutor;
import vn.elearning.backend_elearing.coderunner.service.CodeRunInput;
import vn.elearning.backend_elearing.coderunner.service.TestInput;
import vn.elearning.backend_elearing.coderunner.service.TestRun;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseSubmissionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionResultResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.CodeConfig;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.entity.QuestionTestCase;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// Câu CODE khi làm bài: chụp đề, ẩn test ẩn, chấm theo test, xem kết quả
class ExerciseSubmissionCodeTest {

    private final ExerciseSubmissionRepository submissionRepository = mock(ExerciseSubmissionRepository.class);
    private final CodeExecutor codeExecutor = mock(CodeExecutor.class);
    private final SubmissionMapper mapper = new SubmissionMapper();
    private final ExerciseSubmissionServiceImpl service = new ExerciseSubmissionServiceImpl(
            submissionRepository, mock(ExerciseRepository.class), mock(EnrollmentRepository.class),
            mock(ExerciseAccess.class), new SubmissionAnswerValidator(),
            new SubmissionGrader(mock(EssayGradingService.class), codeExecutor), mapper);

    // Câu 9: Python/C++, 10 điểm, test 1 mẫu, test 2–3 ẩn
    private static SubmissionSnapshot.SnapshotQuestion codeQuestion() {
        return SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(9L).orderIndex(1).content("Bình phương").questionType(QuestionType.CODE)
                .score(new BigDecimal("10")).explanation("Dùng n*n")
                .code(SubmissionSnapshot.SnapshotCode.builder()
                        .languages(List.of(CodeLanguage.PYTHON, CodeLanguage.CPP))
                        .starterCode(Map.of(CodeLanguage.PYTHON, "n = int(input())\n"))
                        .timeLimitMs(2000)
                        .testCases(List.of(
                                new SubmissionSnapshot.SnapshotTestCase(1, "2", "4", true),
                                new SubmissionSnapshot.SnapshotTestCase(2, "3", "9", false),
                                new SubmissionSnapshot.SnapshotTestCase(3, "", "0", false)))
                        .build())
                .build();
    }

    private ExerciseSubmission givenSubmission() {
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder()
                .title("Đề code").exerciseType(ExerciseType.CODING).difficulty(Difficulty.EASY).timeLimit(30)
                .maxScore(new BigDecimal("10")).questions(List.of(codeQuestion())).build();
        Instant startedAt = Instant.now().minus(Duration.ofMinutes(5));
        ExerciseSubmission submission = ExerciseSubmission.builder()
                .id(101L).exercise(Exercise.builder().id(10L).build())
                .status(SubmissionStatus.IN_PROGRESS)
                .startedAt(startedAt).expiresAt(startedAt.plus(Duration.ofMinutes(30)))
                .maxScore(new BigDecimal("10")).totalQuestions(1).snapshot(snapshot)
                .build();
        when(submissionRepository.findByIdAndUser_Id(101L, 7L)).thenReturn(Optional.of(submission));
        when(submissionRepository.save(any(ExerciseSubmission.class))).thenAnswer(invocation -> invocation.getArgument(0));
        return submission;
    }

    private static ExerciseSubmissionRequest request(UserAnswer... answers) {
        return new ExerciseSubmissionRequest("101", List.of(answers));
    }

    private static UserAnswer code(CodeLanguage language, String sourceCode) {
        return new UserAnswer("9", null, null, language, sourceCode);
    }

    @Test
    void snapshotCopiesAllTestsAndStartShowsSamplesOnly() {
        Question question = Question.builder().id(9L).questionType(QuestionType.CODE).content("Bình phương")
                .codeConfig(new CodeConfig(List.of(CodeLanguage.SQL), null, CodeLanguage.SQL, "SELECT 1;",
                        "CREATE TABLE t(a);", null))
                .build();
        question.getTestCases().add(QuestionTestCase.builder().orderIndex(1).input("").expectedOutput("1").isSample(true).build());
        question.getTestCases().add(QuestionTestCase.builder().orderIndex(2).input("").expectedOutput("2").isSample(false).build());
        Exercise exercise = Exercise.builder().id(10L).exerciseType(ExerciseType.CODING).build();
        exercise.getExerciseQuestions().add(ExerciseQuestion.builder()
                .question(question).orderIndex(1).score(new BigDecimal("5")).build());

        SubmissionSnapshot.SnapshotQuestion snapshot = mapper.toSnapshot(exercise).questions().getFirst();
        assertThat(snapshot.options()).isNull();
        assertThat(snapshot.code().sqlSetup()).isEqualTo("CREATE TABLE t(a);");
        assertThat(snapshot.code().timeLimitMs()).isEqualTo(2000);
        assertThat(snapshot.code().testCases()).hasSize(2);

        StartExerciseQuestion start = mapper.toStartQuestion(snapshot);
        assertThat(start.options()).isNull();
        assertThat(start.code().languages()).containsExactly(CodeLanguage.SQL);
        assertThat(start.code().sampleTests()).singleElement()
                .satisfies(test -> assertThat(test.expectedOutput()).isEqualTo("1"));
    }

    @Test
    void gradesByPassedTestRatioAndHidesHiddenTests() {
        ExerciseSubmission submission = givenSubmission();
        when(codeExecutor.runTests(any(), any())).thenReturn(List.of(
                new TestRun(1, RunStatus.ACCEPTED, "4\n", "", 10L),
                new TestRun(2, RunStatus.ACCEPTED, "9\n", "", 11L),
                new TestRun(3, RunStatus.WRONG_ANSWER, "1\n", "", 9L)));

        ExerciseSubmissionResponse response = service.submitExercise(
                request(code(CodeLanguage.PYTHON, "n=int(input())\nprint(n*n)")), 7L);

        verify(codeExecutor).runTests(
                new CodeRunInput(CodeLanguage.PYTHON, "n=int(input())\nprint(n*n)", null, 2000),
                List.of(new TestInput(1, "2", "4"), new TestInput(2, "3", "9"), new TestInput(3, "", "0")));
        assertThat(response.submissionStatus()).isEqualTo(SubmissionStatus.COMPLETED);
        assertThat(response.gradingStatus()).isEqualTo(GradingStatus.GRADED);
        assertThat(response.totalScore()).isEqualByComparingTo("6.67");
        assertThat(response.correctCount()).isZero();

        QuestionResultResponse result = response.results().getFirst();
        assertThat(result.isCorrect()).isFalse();
        assertThat(result.language()).isEqualTo(CodeLanguage.PYTHON);
        assertThat(result.passedTests()).isEqualTo(2);
        assertThat(result.totalTests()).isEqualTo(3);
        assertThat(result.options()).isNull();
        assertThat(result.testResults().get(0).input()).isEqualTo("2");
        assertThat(result.testResults().get(0).stdout()).isEqualTo("4\n");
        assertThat(result.testResults().get(2).sample()).isFalse();
        assertThat(result.testResults().get(2).status()).isEqualTo(RunStatus.WRONG_ANSWER);
        assertThat(result.testResults().get(2).input()).isNull();
        assertThat(result.testResults().get(2).stdout()).isNull();
        assertThat(submission.getSnapshot().questions().getFirst().result().testResults()).hasSize(3);
    }

    @Test
    void allTestsPassedCountsCorrect() {
        givenSubmission();
        when(codeExecutor.runTests(any(), any())).thenReturn(List.of(
                new TestRun(1, RunStatus.ACCEPTED, "4", "", 1L),
                new TestRun(2, RunStatus.ACCEPTED, "9", "", 1L),
                new TestRun(3, RunStatus.ACCEPTED, "0", "", 1L)));

        ExerciseSubmissionResponse response = service.submitExercise(request(code(CodeLanguage.CPP, "int main(){}")), 7L);

        assertThat(response.totalScore()).isEqualByComparingTo("10");
        assertThat(response.correctCount()).isEqualTo(1);
        assertThat(response.results().getFirst().isCorrect()).isTrue();
    }

    @Test
    void blankCodeScoresZeroWithoutRunning() {
        ExerciseSubmission submission = givenSubmission();

        ExerciseSubmissionResponse response = service.submitExercise(request(code(CodeLanguage.PYTHON, "  ")), 7L);

        verifyNoInteractions(codeExecutor);
        QuestionResultResponse result = response.results().getFirst();
        assertThat(result.score()).isEqualByComparingTo("0");
        assertThat(result.passedTests()).isZero();
        assertThat(result.totalTests()).isEqualTo(3);
        assertThat(result.testResults()).isEmpty();
        assertThat(result.language()).isNull();
        assertThat(submission.getSnapshot().questions().getFirst().answer()).isNull();
    }

    @Test
    void runnerFailureKeepsAttemptOpen() {
        ExerciseSubmission submission = givenSubmission();
        when(codeExecutor.runTests(any(), any())).thenThrow(new AppException(ErrorCode.CODE_RUNNER_UNAVAILABLE));

        assertThatThrownBy(() -> service.submitExercise(request(code(CodeLanguage.PYTHON, "print(1)")), 7L))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CODE_RUNNER_UNAVAILABLE));
        assertThat(submission.getStatus()).isEqualTo(SubmissionStatus.IN_PROGRESS);
        assertThat(submission.getSubmittedAt()).isNull();
        assertThat(submission.getSnapshot().questions().getFirst().result()).isNull();
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void rejectsWrongAnswerShapes() {
        givenSubmission();
        assertError(request(code(CodeLanguage.JAVA, "class Main{}")), ErrorCode.CODE_LANGUAGE_NOT_ALLOWED);
        assertError(request(code(null, "print(1)")), ErrorCode.SUBMISSION_INVALID_ANSWER);
        assertError(request(new UserAnswer("9", List.of("1"), null)), ErrorCode.SUBMISSION_INVALID_ANSWER);
        assertError(request(new UserAnswer("9", null, "văn bản")), ErrorCode.SUBMISSION_INVALID_ANSWER);
        verifyNoInteractions(codeExecutor);
    }

    @Test
    void choiceQuestionRejectsCodeFields() {
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder().questions(List.of(
                SubmissionSnapshot.SnapshotQuestion.builder().questionId(5L).questionType(QuestionType.SINGLE_CHOICE)
                        .options(List.of(new SubmissionSnapshot.SnapshotOption(1L, 1, "A", true))).build())).build();
        assertThatThrownBy(() -> new SubmissionAnswerValidator().validate(snapshot,
                List.of(new UserAnswer("5", List.of("1"), null, CodeLanguage.PYTHON, "print(1)"))))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SUBMISSION_INVALID_ANSWER));
    }

    @Test
    void codeQuestionsStayOutOfMistakes() {
        SubmissionSnapshot.SnapshotQuestion graded = codeQuestion().toBuilder()
                .result(SubmissionSnapshot.SnapshotResult.builder().correct(false).earnedScore(BigDecimal.ZERO).build())
                .build();
        List<MistakeCollector.Mistake> mistakes = MistakeCollector.collect(List.of(new MistakeCollector.Attempt(
                MistakeCollector.Source.EXERCISE, 1L, "Khóa", 2L, "Bài", Instant.now(), List.of(graded))), Map.of());
        assertThat(mistakes).isEmpty();
    }

    private void assertError(ExerciseSubmissionRequest request, ErrorCode code) {
        assertThatThrownBy(() -> service.submitExercise(request, 7L))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}
