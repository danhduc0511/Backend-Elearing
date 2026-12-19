package vn.elearning.backend_elearing.exercises.mapper;

import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.exercises.dto.response.EssayFeedback;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionOptionDetail;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionResultResponse;
import vn.elearning.backend_elearing.exercises.dto.response.SampleTestCase;
import vn.elearning.backend_elearing.exercises.dto.response.StartCodeQuestion;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseDetail;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseOption;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseQuestion;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.TeacherSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.TestResultDetail;
import vn.elearning.backend_elearing.exercises.entity.CodeConfig;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// Chuyển đổi đề ↔ bản chụp và lượt làm bài → response
@Component
public class SubmissionMapper {

    // Thông báo cho FE khi AI chấm lỗi, không lộ lỗi nội bộ
    static final String GRADING_FAILED_MESSAGE =
            "Hệ thống AI chưa chấm được bài tự luận. Bài làm đã được lưu, vui lòng thử chấm lại sau.";

    // Chụp đề, giữ đáp án và rubric để chấm
    public SubmissionSnapshot toSnapshot(Exercise exercise) {
        return SubmissionSnapshot.builder()
                .title(exercise.getTitle())
                .description(exercise.getDescription())
                .exerciseType(exercise.getExerciseType())
                .difficulty(exercise.getDifficulty())
                .timeLimit(exercise.getTimeLimit())
                .maxScore(exercise.getMaxScore())
                .questions(exercise.getExerciseQuestions().stream().map(this::toSnapshotQuestion).toList())
                .build();
    }

    // Đề cho học viên: lấy từ bản chụp, ẩn đáp án và rubric
    public StartExerciseSubmissionResponse toStartResponse(ExerciseSubmission submission, Long exerciseId, Instant now,
                                                           boolean resumed) {
        SubmissionSnapshot snapshot = submission.getSnapshot();
        StartExerciseDetail detail = StartExerciseDetail.builder()
                .id(String.valueOf(exerciseId))
                .title(snapshot.title())
                .description(snapshot.description())
                .exerciseType(snapshot.exerciseType())
                .difficulty(snapshot.difficulty())
                .timeLimit(snapshot.timeLimit())
                .maxScore(snapshot.maxScore())
                .questions(snapshot.questions().stream().map(this::toStartQuestion).toList())
                .build();

        // Số giây còn lại, không âm
        long remainingSeconds = Math.max(0, Duration.between(now, submission.getExpiresAt()).toSeconds());
        return StartExerciseSubmissionResponse.builder()
                .submissionId(String.valueOf(submission.getId()))
                .submissionStatus(submission.getStatus())
                .resumed(resumed)
                .exercise(detail)
                .startedAt(submission.getStartedAt())
                .expiresAt(submission.getExpiresAt())
                .remainingSeconds(remainingSeconds)
                .build();
    }

    // Một dòng lịch sử, không kèm đáp án
    public ExerciseSubmissionSummaryResponse toSummaryResponse(ExerciseSubmission submission) {
        SubmissionSnapshot snapshot = submission.getSnapshot();
        return ExerciseSubmissionSummaryResponse.builder()
                .submissionId(String.valueOf(submission.getId()))
                .submissionStatus(submission.getStatus())
                .gradingStatus(submission.getGradingStatus())
                // Lấy id từ proxy, không query bảng đề
                .exerciseId(String.valueOf(submission.getExercise().getId()))
                .exerciseTitle(snapshot.title())
                .difficulty(snapshot.difficulty())
                .exerciseType(snapshot.exerciseType())
                .timeLimit(snapshot.timeLimit())
                .score(submission.getScore())
                .maxScore(submission.getMaxScore())
                .correctCount(submission.getCorrectCount())
                .totalQuestions(submission.getTotalQuestions())
                .submittedAt(submission.getSubmittedAt())
                .build();
    }

    // Một dòng trong danh sách lượt của giảng viên; học viên, đề, khóa đã được fetch cùng query
    public TeacherSubmissionSummaryResponse toTeacherSummaryResponse(ExerciseSubmission submission) {
        User student = submission.getUser();
        Exercise exercise = submission.getExercise();
        Course course = exercise.getLesson().getChapter().getCourse();
        return TeacherSubmissionSummaryResponse.builder()
                .submissionId(String.valueOf(submission.getId()))
                .studentId(String.valueOf(student.getId()))
                .studentName(student.getFullName())
                .studentEmail(student.getEmail())
                .courseId(String.valueOf(course.getId()))
                .courseTitle(course.getTitle())
                .exerciseId(String.valueOf(exercise.getId()))
                .exerciseTitle(submission.getSnapshot().title())
                .submissionStatus(submission.getStatus())
                .gradingStatus(submission.getGradingStatus())
                .score(submission.getScore())
                .maxScore(submission.getMaxScore())
                .startedAt(submission.getStartedAt())
                .submittedAt(submission.getSubmittedAt())
                .build();
    }

    // Kết quả lượt làm bài từ bản chụp đã chấm, lúc này được lộ đáp án
    public ExerciseSubmissionResponse toSubmissionResponse(ExerciseSubmission submission) {
        SubmissionSnapshot snapshot = submission.getSnapshot();
        return ExerciseSubmissionResponse.builder()
                // Làm thử không có id lượt, để null thay vì chuỗi "null"
                .submissionId(submission.getId() == null ? null : String.valueOf(submission.getId()))
                .submissionStatus(submission.getStatus())
                .gradingStatus(submission.getGradingStatus())
                .exerciseId(String.valueOf(submission.getExercise().getId()))
                .exerciseTitle(snapshot.title())
                .exerciseType(snapshot.exerciseType())
                .courseId(courseIdOf(submission.getExercise()))
                .lessonId(lessonIdOf(submission.getExercise()))
                .totalScore(submission.getScore())
                .maxScore(submission.getMaxScore())
                .correctCount(submission.getCorrectCount())
                .totalQuestions(submission.getTotalQuestions())
                .startedAt(submission.getStartedAt())
                .submittedAt(submission.getSubmittedAt())
                .failureMessage(submission.getGradingStatus() == GradingStatus.FAILED ? GRADING_FAILED_MESSAGE : null)
                .results(snapshot.questions().stream().map(this::toQuestionResult).toList())
                .build();
    }

    private static String lessonIdOf(Exercise exercise) {
        return exercise.getLesson() == null ? null : String.valueOf(exercise.getLesson().getId());
    }

    private static String courseIdOf(Exercise exercise) {
        Lesson lesson = exercise.getLesson();
        if (lesson == null || lesson.getChapter() == null || lesson.getChapter().getCourse() == null) {
            return null;
        }
        return String.valueOf(lesson.getChapter().getCourse().getId());
    }

    // Chụp câu trong đề (thứ tự, điểm theo đề; nội dung theo câu), tự luận không có lựa chọn
    private SubmissionSnapshot.SnapshotQuestion toSnapshotQuestion(ExerciseQuestion exerciseQuestion) {
        Question question = exerciseQuestion.getQuestion();
        List<SubmissionSnapshot.SnapshotOption> options = hasOptions(question.getQuestionType())
                ? question.getOptions().stream().map(this::toSnapshotOption).toList()
                : null;
        return SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(question.getId())
                .orderIndex(exerciseQuestion.getOrderIndex())
                .content(question.getContent())
                .questionType(question.getQuestionType())
                .score(exerciseQuestion.getScore())
                .rubric(question.getRubric())
                .explanation(question.getExplanation())
                .options(options)
                .code(toSnapshotCode(question))
                .build();
    }

    // Chụp câu ngân hàng (không qua đề) cho lượt ôn tập; điểm lấy điểm mặc định của câu
    public SubmissionSnapshot.SnapshotQuestion toSnapshotQuestion(Question question, int orderIndex) {
        List<SubmissionSnapshot.SnapshotOption> options = hasOptions(question.getQuestionType())
                ? question.getOptions().stream().map(this::toSnapshotOption).toList()
                : null;
        return SubmissionSnapshot.SnapshotQuestion.builder()
                .questionId(question.getId())
                .orderIndex(orderIndex)
                .content(question.getContent())
                .questionType(question.getQuestionType())
                .score(question.getScore())
                .rubric(question.getRubric())
                .explanation(question.getExplanation())
                .options(options)
                .code(toSnapshotCode(question))
                .build();
    }

    private static boolean hasOptions(QuestionType type) {
        return type != QuestionType.ESSAY && type != QuestionType.CODE;
    }

    // Câu CODE: chép cấu hình chạy và mọi test, không chép lời giải mẫu
    private SubmissionSnapshot.SnapshotCode toSnapshotCode(Question question) {
        CodeConfig config = question.getCodeConfig();
        if (question.getQuestionType() != QuestionType.CODE || config == null) {
            return null;
        }
        return SubmissionSnapshot.SnapshotCode.builder()
                .languages(config.languages())
                .starterCode(config.starterCode())
                .sqlSetup(config.sqlSetup())
                .timeLimitMs(config.effectiveTimeLimitMs())
                .testCases(question.getTestCases().stream()
                        .map(test -> SubmissionSnapshot.SnapshotTestCase.builder()
                                .orderIndex(test.getOrderIndex())
                                .input(test.getInput())
                                .expectedOutput(test.getExpectedOutput())
                                .sample(Boolean.TRUE.equals(test.getIsSample()))
                                .build())
                        .toList())
                .build();
    }

    private SubmissionSnapshot.SnapshotOption toSnapshotOption(Option option) {
        return SubmissionSnapshot.SnapshotOption.builder()
                .optionId(option.getId())
                .orderIndex(option.getOrderIndex())
                .content(option.getContent())
                .correct(Boolean.TRUE.equals(option.getIsCorrect()))
                .build();
    }

    // Câu hỏi cho học viên, bỏ cờ đúng/sai
    public StartExerciseQuestion toStartQuestion(SubmissionSnapshot.SnapshotQuestion question) {
        List<StartExerciseOption> options = question.options() == null
                ? null
                : question.options().stream()
                .map(option -> StartExerciseOption.builder()
                        .id(String.valueOf(option.optionId()))
                        .content(option.content())
                        .orderIndex(option.orderIndex())
                        .build())
                .toList();
        return StartExerciseQuestion.builder()
                .id(String.valueOf(question.questionId()))
                .content(question.content())
                .questionType(question.questionType())
                .score(question.score())
                .orderIndex(question.orderIndex())
                .options(options)
                .code(toStartCode(question.code()))
                .build();
    }

    // Phần code cho học viên: chỉ test mẫu, không có SQL khởi tạo
    private StartCodeQuestion toStartCode(SubmissionSnapshot.SnapshotCode code) {
        if (code == null) {
            return null;
        }
        List<SampleTestCase> samples = code.testCases().stream()
                .filter(SubmissionSnapshot.SnapshotTestCase::sample)
                .map(test -> new SampleTestCase(test.orderIndex(), test.input(), test.expectedOutput()))
                .toList();
        return new StartCodeQuestion(code.languages(), code.starterCode(), code.timeLimitMs(), samples);
    }

    // Kết quả từng test theo thứ tự đề; test ẩn chỉ trả trạng thái
    private List<TestResultDetail> toTestResults(SubmissionSnapshot.SnapshotCode code,
                                                 List<SubmissionSnapshot.SnapshotTestResult> runs) {
        if (runs == null || runs.isEmpty() || code == null) {
            return List.of();
        }
        Map<Integer, SubmissionSnapshot.SnapshotTestCase> tests = code.testCases().stream()
                .collect(Collectors.toMap(SubmissionSnapshot.SnapshotTestCase::orderIndex, Function.identity()));
        return runs.stream()
                .map(run -> {
                    SubmissionSnapshot.SnapshotTestCase test = tests.get(run.orderIndex());
                    boolean sample = test != null && test.sample();
                    return sample
                            ? new TestResultDetail(run.orderIndex(), true, run.status(), test.input(),
                                    test.expectedOutput(), run.stdout(), run.stderr())
                            : new TestResultDetail(run.orderIndex(), false, run.status(), null, null, null, null);
                })
                .toList();
    }

    // Kết quả một câu: tự luận kèm nhận xét AI, trắc nghiệm kèm đáp án và giải thích
    public QuestionResultResponse toQuestionResult(SubmissionSnapshot.SnapshotQuestion question) {
        SubmissionSnapshot.SnapshotAnswer answer = question.answer();
        SubmissionSnapshot.SnapshotResult result = question.result();

        QuestionResultResponse.QuestionResultResponseBuilder builder = QuestionResultResponse.builder()
                .questionId(String.valueOf(question.questionId()))
                .orderIndex(question.orderIndex())
                .content(question.content())
                .questionType(question.questionType())
                .maxScore(question.score())
                .score(result == null ? null : result.earnedScore());

        if (question.questionType() == QuestionType.ESSAY) {
            boolean hasFeedback = result != null && result.strengths() != null;
            return builder
                    .answerText(answer == null ? null : answer.text())
                    .feedback(hasFeedback
                            ? EssayFeedback.builder()
                                    .strengths(result.strengths())
                                    .weaknesses(result.weaknesses())
                                    .improvements(result.improvements())
                                    .build()
                            : null)
                    .build();
        }

        if (question.questionType() == QuestionType.CODE) {
            return builder
                    .isCorrect(result == null ? null : result.correct())
                    .language(answer == null ? null : answer.language())
                    .sourceCode(answer == null ? null : answer.sourceCode())
                    .passedTests(result == null ? null : result.passedTests())
                    .totalTests(result == null ? null : result.totalTests())
                    .testResults(result == null ? null : toTestResults(question.code(), result.testResults()))
                    .explanation(question.explanation())
                    .build();
        }

        return builder
                .isCorrect(result == null ? null : result.correct())
                .options(question.options().stream()
                        .map(option -> QuestionOptionDetail.builder()
                                .id(String.valueOf(option.optionId()))
                                .orderIndex(option.orderIndex())
                                .content(option.content())
                                .isCorrect(option.correct())
                                .build())
                        .toList())
                .userSelectedOptionIds(answer == null
                        ? List.of()
                        : answer.optionIds().stream().map(String::valueOf).toList())
                .correctOptionIds(question.options().stream()
                        .filter(SubmissionSnapshot.SnapshotOption::correct)
                        .map(option -> String.valueOf(option.optionId()))
                        .toList())
                .explanation(question.explanation())
                .build();
    }
}
