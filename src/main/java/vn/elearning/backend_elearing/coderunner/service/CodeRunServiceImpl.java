package vn.elearning.backend_elearing.coderunner.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.coderunner.config.CodeRunnerProperties;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.CodeQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.RunCodeRequest;
import vn.elearning.backend_elearing.exercises.dto.request.TestCaseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.VerifyCodeRequest;
import vn.elearning.backend_elearing.exercises.dto.response.CodeLanguageResponse;
import vn.elearning.backend_elearing.exercises.dto.response.RunCaseResult;
import vn.elearning.backend_elearing.exercises.dto.response.RunCodeResponse;
import vn.elearning.backend_elearing.exercises.entity.CodeConfig;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CodeRunServiceImpl implements CodeRunService {

    private final CodeRunnerProperties properties;
    private final ExerciseAccess exerciseAccess;
    private final QuestionRules questionRules;
    private final CodeRunRateLimiter rateLimiter;
    private final CodeExecutor codeExecutor;
    private final ExerciseSubmissionRepository submissionRepository;
    private final ExerciseRepository exerciseRepository;
    private final SubmissionMapper submissionMapper;

    // Ngôn ngữ đang bật theo thứ tự cấu hình
    @Override
    public List<CodeLanguageResponse> getLanguages(Long userId) {
        exerciseAccess.requireTeacherOrStudent(userId);
        return properties.languages().entrySet().stream()
                .map(entry -> new CodeLanguageResponse(entry.getKey(), entry.getValue().name(), entry.getValue().version()))
                .toList();
    }

    // Chạy lời giải mẫu của câu đang soạn qua mọi test; không lưu gì
    @Override
    public RunCodeResponse verify(VerifyCodeRequest request, Long userId) {
        // 1. Chỉ giảng viên
        exerciseAccess.requireTeacher(userId);

        // 2. Câu đúng luật và có lời giải mẫu
        CodeQuestionRequest code = request.code();
        if (questionRules.findCodeViolation(code) != null || code.solutionCode() == null || code.solutionCode().isBlank()) {
            throw new AppException(ErrorCode.EXERCISE_INVALID_QUESTION);
        }

        // 3. Tính vào giới hạn tần suất rồi chạy
        rateLimiter.acquire(userId);
        List<TestCaseRequest> testCases = code.testCases();
        List<TestInput> tests = new ArrayList<>(testCases.size());
        for (int i = 0; i < testCases.size(); i++) {
            TestCaseRequest testCase = testCases.get(i);
            tests.add(new TestInput(i + 1, testCase.input() == null ? "" : testCase.input(), testCase.expectedOutput()));
        }
        int timeLimitMs = code.timeLimitMs() == null ? CodeConfig.DEFAULT_TIME_LIMIT_MS : code.timeLimitMs();
        CodeRunInput input = new CodeRunInput(code.solutionLanguage(), code.solutionCode(), code.sqlSetup(), timeLimitMs);

        // 4. Trả đủ input/output từng test (giảng viên được xem cả test ẩn)
        return new RunCodeResponse(toResults(tests, codeExecutor.runTests(input, tests)));
    }

    // Chạy thử trong lượt: lượt của người gọi, đang làm, còn hạn; không ghi gì vào lượt
    @Override
    public RunCodeResponse runInSubmission(Long submissionId, RunCodeRequest request, Long userId) {
        ExerciseSubmission submission = submissionRepository.findByIdAndUser_Id(submissionId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.SUBMISSION_NOT_FOUND));
        if (submission.getStatus() != SubmissionStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.SUBMISSION_NOT_IN_PROGRESS);
        }
        if (Instant.now().isAfter(submission.getExpiresAt())) {
            throw new AppException(ErrorCode.SUBMISSION_EXPIRED);
        }
        return run(submission.getSnapshot(), request, userId);
    }

    // Chạy thử khi giảng viên làm thử: câu lấy từ đề hiện tại thuộc khóa của giảng viên
    @Override
    @Transactional(readOnly = true)
    public RunCodeResponse runInPreview(Long exerciseId, RunCodeRequest request, Long userId) {
        Exercise exercise = exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(exerciseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));
        return run(submissionMapper.toSnapshot(exercise), request, userId);
    }

    // Có input tự nhập thì chạy một lần; không thì chạy các test mẫu
    private RunCodeResponse run(SubmissionSnapshot snapshot, RunCodeRequest request, Long userId) {
        // 1. Câu phải thuộc đề và là câu CODE; ngôn ngữ thuộc câu
        Long questionId = Long.valueOf(request.questionId());
        SubmissionSnapshot.SnapshotCode code = snapshot.questions().stream()
                .filter(question -> questionId.equals(question.questionId()))
                .filter(question -> question.questionType() == QuestionType.CODE && question.code() != null)
                .map(SubmissionSnapshot.SnapshotQuestion::code)
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.SUBMISSION_INVALID_ANSWER));
        if (!code.languages().contains(request.language())) {
            throw new AppException(ErrorCode.CODE_LANGUAGE_NOT_ALLOWED);
        }

        // 2. Tính vào giới hạn tần suất rồi chạy
        rateLimiter.acquire(userId);
        int timeLimitMs = code.timeLimitMs() == null ? CodeConfig.DEFAULT_TIME_LIMIT_MS : code.timeLimitMs();
        CodeRunInput input = new CodeRunInput(request.language(), request.sourceCode(), code.sqlSetup(), timeLimitMs);
        if (request.customInput() != null) {
            TestRun run = codeExecutor.runCustom(input, request.customInput());
            return new RunCodeResponse(List.of(new RunCaseResult(null, run.status(), request.customInput(), null,
                    run.stdout(), run.stderr(), run.timeMs())));
        }
        List<TestInput> samples = code.testCases().stream()
                .filter(SubmissionSnapshot.SnapshotTestCase::sample)
                .map(test -> new TestInput(test.orderIndex(), test.input() == null ? "" : test.input(),
                        test.expectedOutput()))
                .toList();
        return new RunCodeResponse(toResults(samples, codeExecutor.runTests(input, samples)));
    }

    private static List<RunCaseResult> toResults(List<TestInput> tests, List<TestRun> runs) {
        List<RunCaseResult> results = new ArrayList<>(runs.size());
        for (int i = 0; i < runs.size(); i++) {
            TestRun run = runs.get(i);
            TestInput test = tests.get(i);
            results.add(new RunCaseResult(run.orderIndex(), run.status(), test.input(), test.expectedOutput(),
                    run.stdout(), run.stderr(), run.timeMs()));
        }
        return results;
    }
}
