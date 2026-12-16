package vn.elearning.backend_elearing.coderunner.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vn.elearning.backend_elearing.coderunner.client.PistonClient;
import vn.elearning.backend_elearing.coderunner.client.PistonExecuteRequest;
import vn.elearning.backend_elearing.coderunner.client.PistonExecuteResponse;
import vn.elearning.backend_elearing.coderunner.config.CodeRunnerProperties;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

// Chạy code qua Piston và chấm từng test; dùng chung cho chạy thử, kiểm tra lời giải mẫu và chấm bài
@Service
@RequiredArgsConstructor
public class CodeExecutor {

    static final long COMPILE_TIMEOUT_MS = 10_000;
    static final long MEMORY_LIMIT_BYTES = 256L * 1024 * 1024;

    private final PistonClient pistonClient;
    private final CodeRunnerProperties properties;
    private final ExecutorService codeRunnerExecutor;

    // Chạy mọi test. Test đầu chạy trước: lỗi biên dịch thì mọi test cùng nhận COMPILE_ERROR, không chạy tiếp
    public List<TestRun> runTests(CodeRunInput input, List<TestInput> tests) {
        if (tests.isEmpty()) return List.of();
        TestRun first = runTest(input, tests.getFirst());
        List<TestRun> results = new ArrayList<>(tests.size());
        results.add(first);
        if (first.status() == RunStatus.COMPILE_ERROR) {
            for (TestInput test : tests.subList(1, tests.size())) {
                results.add(new TestRun(test.orderIndex(), RunStatus.COMPILE_ERROR, null, first.stderr(), null));
            }
            return results;
        }

        Semaphore slots = new Semaphore(properties.maxParallel());
        List<Future<TestRun>> futures = new ArrayList<>();
        for (TestInput test : tests.subList(1, tests.size())) {
            futures.add(codeRunnerExecutor.submit(() -> {
                slots.acquire();
                try {
                    return runTest(input, test);
                } finally {
                    slots.release();
                }
            }));
        }
        for (Future<TestRun> future : futures) {
            results.add(await(future));
        }
        return results;
    }

    // Chạy một lần với input tự nhập: không có đáp án nên status null khi chạy xong không lỗi
    public TestRun runCustom(CodeRunInput input, String stdin) {
        PistonExecuteResponse response = execute(input, stdin);
        return toRun(null, response, classify(response, null));
    }

    private TestRun runTest(CodeRunInput input, TestInput test) {
        PistonExecuteResponse response = execute(input, test.input());
        return toRun(test.orderIndex(), response, classify(response, test.expectedOutput()));
    }

    private PistonExecuteResponse execute(CodeRunInput input, String stdin) {
        CodeRunnerProperties.LanguageConfig language = properties.language(input.language());
        if (language == null) {
            throw new AppException(ErrorCode.CODE_LANGUAGE_NOT_ALLOWED);
        }
        boolean sql = input.language() == CodeLanguage.SQL;
        String content = sql
                ? (input.sqlSetup() == null ? "" : input.sqlSetup()) + "\n" + input.sourceCode()
                : input.sourceCode();
        PistonExecuteRequest request = new PistonExecuteRequest(
                language.piston(),
                language.version(),
                List.of(new PistonExecuteRequest.PistonFile(language.file(), content)),
                sql || stdin == null ? "" : stdin,
                COMPILE_TIMEOUT_MS,
                input.timeLimitMs(),
                MEMORY_LIMIT_BYTES,
                MEMORY_LIMIT_BYTES);
        return pistonClient.execute(request);
    }

    // expected null: chạy input tự nhập, trả null nếu chạy xong không lỗi
    static RunStatus classify(PistonExecuteResponse response, String expected) {
        PistonExecuteResponse.Stage compile = response.compile();
        if (compile != null) {
            if ("XX".equals(compile.status())) throw new AppException(ErrorCode.CODE_RUNNER_UNAVAILABLE);
            if (compile.status() != null || (compile.code() != null && compile.code() != 0)) {
                return RunStatus.COMPILE_ERROR;
            }
        }
        PistonExecuteResponse.Stage run = response.run();
        if ("XX".equals(run.status())) throw new AppException(ErrorCode.CODE_RUNNER_UNAVAILABLE);
        if ("TO".equals(run.status())) return RunStatus.TIME_LIMIT_EXCEEDED;
        if (run.status() != null || run.signal() != null || (run.code() != null && run.code() != 0)) {
            return RunStatus.RUNTIME_ERROR;
        }
        if (expected == null) return null;
        return OutputComparator.matches(run.stdout(), expected) ? RunStatus.ACCEPTED : RunStatus.WRONG_ANSWER;
    }

    private static TestRun toRun(Integer orderIndex, PistonExecuteResponse response, RunStatus status) {
        PistonExecuteResponse.Stage run = response.run();
        if (status == RunStatus.COMPILE_ERROR) {
            PistonExecuteResponse.Stage compile = response.compile();
            String message = compile.stderr() == null || compile.stderr().isBlank() ? compile.output() : compile.stderr();
            return new TestRun(orderIndex, status, null, OutputComparator.cut(message), null);
        }
        return new TestRun(orderIndex, status, OutputComparator.cut(run.stdout()),
                OutputComparator.cut(run.stderr()), run.wallTime());
    }

    private static TestRun await(Future<TestRun> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AppException(ErrorCode.CODE_RUNNER_UNAVAILABLE);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof AppException appException) throw appException;
            throw new AppException(ErrorCode.CODE_RUNNER_UNAVAILABLE);
        }
    }
}
