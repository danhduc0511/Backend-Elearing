package vn.elearning.backend_elearing.coderunner.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.coderunner.client.PistonClient;
import vn.elearning.backend_elearing.coderunner.client.PistonExecuteRequest;
import vn.elearning.backend_elearing.coderunner.client.PistonExecuteResponse;
import vn.elearning.backend_elearing.coderunner.client.PistonExecuteResponse.Stage;
import vn.elearning.backend_elearing.coderunner.config.CodeRunnerProperties;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CodeExecutorTest {

    private final PistonClient pistonClient = mock(PistonClient.class);
    private ExecutorService executor;
    private CodeExecutor codeExecutor;

    private static final CodeRunInput PY = new CodeRunInput(CodeLanguage.PYTHON, "print(1)", null, 2000);

    @BeforeEach
    void setUp() {
        executor = Executors.newVirtualThreadPerTaskExecutor();
        CodeRunnerProperties properties = new CodeRunnerProperties("http://piston", Duration.ofSeconds(5), 2, 10, Map.of(
                CodeLanguage.PYTHON, new CodeRunnerProperties.LanguageConfig("python", "3.12.0", "main.py", "Python 3.12"),
                CodeLanguage.SQL, new CodeRunnerProperties.LanguageConfig("sqlite3", "3.36.0", "main.sql", "SQL")));
        codeExecutor = new CodeExecutor(pistonClient, properties, executor);
    }

    @AfterEach
    void tearDown() {
        executor.close();
    }

    private static PistonExecuteResponse ok(String stdout) {
        return new PistonExecuteResponse("python", "3.12.0", null,
                new Stage(stdout, "", stdout, 0, null, null, null, 15L));
    }

    @Test
    void classify_mapsPistonOutcomes() {
        assertThat(CodeExecutor.classify(ok("6\n"), "6")).isEqualTo(RunStatus.ACCEPTED);
        assertThat(CodeExecutor.classify(ok("7\n"), "6")).isEqualTo(RunStatus.WRONG_ANSWER);
        assertThat(CodeExecutor.classify(ok("7\n"), null)).isNull();

        Stage compileFail = new Stage("", "error: x", "error: x", 1, null, "RE", "Exited", 10L);
        assertThat(CodeExecutor.classify(new PistonExecuteResponse("c++", "10", compileFail, compileFail), "6"))
                .isEqualTo(RunStatus.COMPILE_ERROR);

        Stage timeout = new Stage("", "", "", null, "SIGKILL", "TO", "Time limit", 2001L);
        assertThat(CodeExecutor.classify(new PistonExecuteResponse("python", "3", null, timeout), "6"))
                .isEqualTo(RunStatus.TIME_LIMIT_EXCEEDED);

        Stage crash = new Stage("", "Traceback", "Traceback", 1, null, "RE", "Exited", 20L);
        assertThat(CodeExecutor.classify(new PistonExecuteResponse("python", "3", null, crash), null))
                .isEqualTo(RunStatus.RUNTIME_ERROR);

        Stage internal = new Stage("", "", "", null, null, "XX", "boom", 0L);
        assertThatThrownBy(() -> CodeExecutor.classify(new PistonExecuteResponse("python", "3", null, internal), "6"))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CODE_RUNNER_UNAVAILABLE));
    }

    @Test
    void runTests_runsEveryTestInOrder() {
        when(pistonClient.execute(any())).thenAnswer(inv -> {
            PistonExecuteRequest req = inv.getArgument(0);
            return ok(req.stdin().equals("1") ? "1" : "x");
        });

        List<TestRun> runs = codeExecutor.runTests(PY, List.of(
                new TestInput(1, "1", "1"), new TestInput(2, "2", "2"), new TestInput(3, "3", "3")));

        assertThat(runs).extracting(TestRun::orderIndex).containsExactly(1, 2, 3);
        assertThat(runs).extracting(TestRun::status)
                .containsExactly(RunStatus.ACCEPTED, RunStatus.WRONG_ANSWER, RunStatus.WRONG_ANSWER);
    }

    @Test
    void runTests_compileErrorStopsAfterFirstTest() {
        Stage compileFail = new Stage("", "error: x", "error: x", 1, null, "RE", "Exited", 10L);
        when(pistonClient.execute(any())).thenReturn(new PistonExecuteResponse("c++", "10", compileFail, compileFail));

        List<TestRun> runs = codeExecutor.runTests(PY, List.of(new TestInput(1, "", "1"), new TestInput(2, "", "2")));

        verify(pistonClient, times(1)).execute(any());
        assertThat(runs).extracting(TestRun::status).containsOnly(RunStatus.COMPILE_ERROR);
        assertThat(runs.get(1).stderr()).isEqualTo("error: x");
    }

    @Test
    void sql_prependsSetupAndIgnoresStdin() {
        when(pistonClient.execute(any())).thenReturn(ok("1|x"));
        CodeRunInput sql = new CodeRunInput(CodeLanguage.SQL, "SELECT * FROM t;", "CREATE TABLE t(a,b);", 2000);

        codeExecutor.runCustom(sql, "ignored");

        ArgumentCaptor<PistonExecuteRequest> captor = ArgumentCaptor.forClass(PistonExecuteRequest.class);
        verify(pistonClient).execute(captor.capture());
        assertThat(captor.getValue().files().getFirst().content()).isEqualTo("CREATE TABLE t(a,b);\nSELECT * FROM t;");
        assertThat(captor.getValue().stdin()).isEmpty();
        assertThat(captor.getValue().language()).isEqualTo("sqlite3");
    }

    @Test
    void disabledLanguage_isRejected() {
        CodeRunInput java = new CodeRunInput(CodeLanguage.JAVA, "class Main{}", null, 2000);
        assertThatThrownBy(() -> codeExecutor.runCustom(java, ""))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CODE_LANGUAGE_NOT_ALLOWED));
    }
}
