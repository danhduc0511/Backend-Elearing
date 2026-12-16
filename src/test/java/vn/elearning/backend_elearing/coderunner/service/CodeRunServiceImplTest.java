package vn.elearning.backend_elearing.coderunner.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.coderunner.config.CodeRunnerProperties;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.CodeQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.RunCodeRequest;
import vn.elearning.backend_elearing.exercises.dto.request.TestCaseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.VerifyCodeRequest;
import vn.elearning.backend_elearing.exercises.dto.response.RunCodeResponse;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CodeRunServiceImplTest {

    private final ExerciseAccess access = mock(ExerciseAccess.class);
    private final CodeRunRateLimiter limiter = mock(CodeRunRateLimiter.class);
    private final CodeExecutor executor = mock(CodeExecutor.class);
    private final ExerciseSubmissionRepository submissionRepository = mock(ExerciseSubmissionRepository.class);
    private final ExerciseRepository exerciseRepository = mock(ExerciseRepository.class);
    private final CodeRunnerProperties properties;
    private final CodeRunServiceImpl service;

    CodeRunServiceImplTest() {
        Map<CodeLanguage, CodeRunnerProperties.LanguageConfig> languages = new LinkedHashMap<>();
        languages.put(CodeLanguage.PYTHON, new CodeRunnerProperties.LanguageConfig("python", "3.12.0", "main.py", "Python 3.12"));
        languages.put(CodeLanguage.CPP, new CodeRunnerProperties.LanguageConfig("c++", "10.2.0", "main.cpp", "C++ (GCC 10)"));
        properties = new CodeRunnerProperties(null, Duration.ofSeconds(5), 2, 10, languages);
        service = new CodeRunServiceImpl(properties, access, new QuestionRules(properties), limiter, executor,
                submissionRepository, exerciseRepository, new SubmissionMapper());
    }

    private static VerifyCodeRequest request(String solution) {
        return new VerifyCodeRequest(new CodeQuestionRequest(List.of(CodeLanguage.PYTHON), null,
                solution == null ? null : CodeLanguage.PYTHON, solution, null, null,
                List.of(new TestCaseRequest(null, "1", true), new TestCaseRequest("2", "2", false))));
    }

    @Test
    void languages_keepConfigOrder() {
        assertThat(service.getLanguages(3L))
                .extracting(r -> r.id() + " " + r.name() + " " + r.version())
                .containsExactly("PYTHON Python 3.12 3.12.0", "CPP C++ (GCC 10) 10.2.0");
        verify(access).requireTeacherOrStudent(3L);
    }

    @Test
    void verify_runsSolutionOnEveryTest() {
        when(executor.runTests(any(), any())).thenReturn(List.of(
                new TestRun(1, RunStatus.ACCEPTED, "1\n", "", 10L),
                new TestRun(2, RunStatus.WRONG_ANSWER, "3\n", "", 12L)));

        RunCodeResponse response = service.verify(request("print(input())"), 5L);

        verify(access).requireTeacher(5L);
        verify(limiter).acquire(5L);
        ArgumentCaptor<CodeRunInput> input = ArgumentCaptor.forClass(CodeRunInput.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<TestInput>> tests = ArgumentCaptor.forClass(List.class);
        verify(executor).runTests(input.capture(), tests.capture());
        assertThat(input.getValue()).isEqualTo(new CodeRunInput(CodeLanguage.PYTHON, "print(input())", null, 2000));
        assertThat(tests.getValue()).containsExactly(new TestInput(1, "", "1"), new TestInput(2, "2", "2"));
        assertThat(response.results()).extracting(r -> r.orderIndex() + ":" + r.status() + ":" + r.input())
                .containsExactly("1:ACCEPTED:", "2:WRONG_ANSWER:2");
    }

    @Test
    void verify_requiresSolution() {
        assertThatThrownBy(() -> service.verify(request(null), 5L))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXERCISE_INVALID_QUESTION));
        verifyNoInteractions(limiter, executor);
    }

    @Test
    void verify_rateLimitedDoesNotRun() {
        doThrow(new AppException(ErrorCode.CODE_RUN_RATE_LIMITED)).when(limiter).acquire(eq(5L));
        assertThatThrownBy(() -> service.verify(request("print(1)"), 5L)).isInstanceOf(AppException.class);
        verifyNoInteractions(executor);
    }

    // Lượt có câu 9 (CODE: test 1 mẫu, test 2 ẩn) và câu 8 (trắc nghiệm)
    private ExerciseSubmission submission(SubmissionStatus status, Instant expiresAt) {
        SubmissionSnapshot.SnapshotCode code = SubmissionSnapshot.SnapshotCode.builder()
                .languages(List.of(CodeLanguage.PYTHON))
                .timeLimitMs(1500)
                .testCases(List.of(
                        new SubmissionSnapshot.SnapshotTestCase(1, "2", "4", true),
                        new SubmissionSnapshot.SnapshotTestCase(2, "3", "9", false)))
                .build();
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder()
                .questions(List.of(
                        SubmissionSnapshot.SnapshotQuestion.builder().questionId(8L)
                                .questionType(QuestionType.SINGLE_CHOICE).build(),
                        SubmissionSnapshot.SnapshotQuestion.builder().questionId(9L)
                                .questionType(QuestionType.CODE).code(code).build()))
                .build();
        ExerciseSubmission submission = ExerciseSubmission.builder()
                .status(status)
                .expiresAt(expiresAt)
                .snapshot(snapshot)
                .build();
        when(submissionRepository.findByIdAndUser_Id(50L, 7L)).thenReturn(Optional.of(submission));
        return submission;
    }

    private static RunCodeRequest run(String questionId, CodeLanguage language, String customInput) {
        return new RunCodeRequest(questionId, language, "n=int(input())\nprint(n*n)", customInput);
    }

    private static Instant later() {
        return Instant.now().plusSeconds(600);
    }

    @Test
    void runInSubmission_runsSampleTestsOnly() {
        submission(SubmissionStatus.IN_PROGRESS, later());
        when(executor.runTests(any(), any())).thenReturn(List.of(new TestRun(1, RunStatus.ACCEPTED, "4\n", "", 8L)));

        RunCodeResponse response = service.runInSubmission(50L, run("9", CodeLanguage.PYTHON, null), 7L);

        verify(limiter).acquire(7L);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<TestInput>> tests = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<CodeRunInput> input = ArgumentCaptor.forClass(CodeRunInput.class);
        verify(executor).runTests(input.capture(), tests.capture());
        assertThat(tests.getValue()).containsExactly(new TestInput(1, "2", "4"));
        assertThat(input.getValue().timeLimitMs()).isEqualTo(1500);
        assertThat(response.results()).extracting(r -> r.orderIndex() + ":" + r.status() + ":" + r.input() + ":" + r.expectedOutput())
                .containsExactly("1:ACCEPTED:2:4");
    }

    @Test
    void runInSubmission_customInputRunsOnce() {
        submission(SubmissionStatus.IN_PROGRESS, later());
        when(executor.runCustom(any(), eq("5"))).thenReturn(new TestRun(null, null, "25\n", "", 9L));

        RunCodeResponse response = service.runInSubmission(50L, run("9", CodeLanguage.PYTHON, "5"), 7L);

        assertThat(response.results()).singleElement().satisfies(r -> {
            assertThat(r.orderIndex()).isNull();
            assertThat(r.status()).isNull();
            assertThat(r.input()).isEqualTo("5");
            assertThat(r.stdout()).isEqualTo("25\n");
        });
        verify(executor, never()).runTests(any(), any());
    }

    @Test
    void runInSubmission_rejectsLanguageOutsideQuestion() {
        submission(SubmissionStatus.IN_PROGRESS, later());
        assertError(() -> service.runInSubmission(50L, run("9", CodeLanguage.CPP, null), 7L),
                ErrorCode.CODE_LANGUAGE_NOT_ALLOWED);
        verifyNoInteractions(limiter, executor);
    }

    @Test
    void runInSubmission_rejectsNonCodeOrUnknownQuestion() {
        submission(SubmissionStatus.IN_PROGRESS, later());
        assertError(() -> service.runInSubmission(50L, run("8", CodeLanguage.PYTHON, null), 7L),
                ErrorCode.SUBMISSION_INVALID_ANSWER);
        assertError(() -> service.runInSubmission(50L, run("99", CodeLanguage.PYTHON, null), 7L),
                ErrorCode.SUBMISSION_INVALID_ANSWER);
        verifyNoInteractions(executor);
    }

    @Test
    void runInSubmission_requiresOpenOwnAttempt() {
        assertError(() -> service.runInSubmission(51L, run("9", CodeLanguage.PYTHON, null), 7L),
                ErrorCode.SUBMISSION_NOT_FOUND);
        submission(SubmissionStatus.COMPLETED, later());
        assertError(() -> service.runInSubmission(50L, run("9", CodeLanguage.PYTHON, null), 7L),
                ErrorCode.SUBMISSION_NOT_IN_PROGRESS);
        submission(SubmissionStatus.IN_PROGRESS, Instant.now().minusSeconds(1));
        assertError(() -> service.runInSubmission(50L, run("9", CodeLanguage.PYTHON, null), 7L),
                ErrorCode.SUBMISSION_EXPIRED);
        verifyNoInteractions(executor);
    }

    @Test
    void runInPreview_requiresOwnedExercise() {
        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(3L, 7L)).thenReturn(Optional.empty());
        assertError(() -> service.runInPreview(3L, run("9", CodeLanguage.PYTHON, null), 7L),
                ErrorCode.EXERCISE_NOT_FOUND);
        verifyNoInteractions(executor);
    }

    private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}
