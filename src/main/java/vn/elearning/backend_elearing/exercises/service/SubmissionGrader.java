package vn.elearning.backend_elearing.exercises.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.ai.dto.response.EssayGrade;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.coderunner.service.CodeExecutor;
import vn.elearning.backend_elearing.coderunner.service.CodeRunInput;
import vn.elearning.backend_elearing.coderunner.service.TestInput;
import vn.elearning.backend_elearing.coderunner.service.TestRun;
import vn.elearning.backend_elearing.exercises.entity.CodeConfig;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// Chấm bài: trắc nghiệm chấm ngay, lập trình chạy test qua Piston, tự luận gọi AI; ghi kết quả vào lượt làm bài
@Slf4j
@Component
@RequiredArgsConstructor
public class SubmissionGrader {

    private final EssayGradingService essayGradingService;
    private final CodeExecutor codeExecutor;

    // Chấm mọi câu theo câu trả lời đã kiểm tra, rồi ghi bản chụp đã chấm, trạng thái chấm, điểm vào submission
    public void grade(ExerciseSubmission submission, SubmissionSnapshot snapshot, Map<Long, UserAnswer> answers,
                      String logRef, Instant now) {
        // 1. Chấm từng câu; AI lỗi thì dừng chấm các câu tự luận sau
        List<SubmissionSnapshot.SnapshotQuestion> graded = new ArrayList<>();
        String gradingError = null;
        for (SubmissionSnapshot.SnapshotQuestion question : snapshot.questions()) {
            SubmissionSnapshot.SnapshotAnswer answer = toSnapshotAnswer(question, answers.get(question.questionId()));
            SubmissionSnapshot.SnapshotResult result = null;
            if (question.questionType() == QuestionType.CODE) {
                // Máy chấm lỗi thì ném 5017, lượt chưa bị đổi
                result = gradeCode(question, answer);
            } else if (question.questionType() != QuestionType.ESSAY) {
                result = gradeChoice(question, answer);
            } else if (gradingError == null) {
                try {
                    result = gradeEssay(question, answer);
                } catch (RuntimeException e) {
                    log.warn("AI chấm tự luận lỗi, {}", logRef, e);
                    gradingError = e.getClass().getSimpleName() + ": " + e.getMessage();
                }
            }
            graded.add(question.toBuilder().answer(answer).result(result).build());
        }

        // 2. Ghi kết quả vào lượt
        submission.setSnapshot(snapshot.toBuilder().questions(graded).build());
        if (snapshot.exerciseType() == ExerciseType.MULTIPLE_CHOICE || snapshot.exerciseType() == ExerciseType.CODING) {
            submission.setGradingStatus(GradingStatus.GRADED);
            submission.setScore(sumScore(graded));
            submission.setCorrectCount(countCorrect(graded));
            submission.setGradedAt(now);
        } else if (gradingError == null) {
            submission.setGradingStatus(GradingStatus.GRADED);
            submission.setScore(sumScore(graded));
            submission.setGradedAt(now);
        } else {
            // AI lỗi: giữ bài, chờ chấm lại
            submission.setGradingStatus(GradingStatus.FAILED);
            submission.setGradingError(gradingError);
        }
    }

    // Chấm đề chỉ có trắc nghiệm (bộ ôn tập), không ghi vào lượt làm bài; trả các câu đã chấm theo thứ tự đề
    public List<SubmissionSnapshot.SnapshotQuestion> gradeChoices(SubmissionSnapshot snapshot,
                                                                  Map<Long, UserAnswer> answers) {
        List<SubmissionSnapshot.SnapshotQuestion> graded = new ArrayList<>();
        for (SubmissionSnapshot.SnapshotQuestion question : snapshot.questions()) {
            if (question.questionType() == QuestionType.ESSAY || question.questionType() == QuestionType.CODE) {
                throw new IllegalArgumentException("gradeChoices chỉ chấm câu trắc nghiệm");
            }
            SubmissionSnapshot.SnapshotAnswer answer = toSnapshotAnswer(question, answers.get(question.questionId()));
            graded.add(question.toBuilder().answer(answer).result(gradeChoice(question, answer)).build());
        }
        return graded;
    }

    // Đổi câu trả lời sang dạng lưu; bỏ trống trả null
    private SubmissionSnapshot.SnapshotAnswer toSnapshotAnswer(SubmissionSnapshot.SnapshotQuestion question,
                                                               UserAnswer answer) {
        if (answer == null) {
            return null;
        }
        if (question.questionType() == QuestionType.CODE) {
            String code = answer.sourceCode();
            return code == null || code.isBlank()
                    ? null
                    : SubmissionSnapshot.SnapshotAnswer.builder().language(answer.language()).sourceCode(code).build();
        }
        if (question.questionType() == QuestionType.ESSAY) {
            String text = answer.answerText() == null ? "" : answer.answerText().strip();
            return text.isEmpty() ? null : SubmissionSnapshot.SnapshotAnswer.builder().text(text).build();
        }
        List<Long> selected = SubmissionAnswerValidator.toLongIds(answer.selectedOptionIds());
        return selected.isEmpty()
                ? null
                : SubmissionSnapshot.SnapshotAnswer.builder().optionIds(List.copyOf(selected)).build();
    }

    // Trắc nghiệm: khớp đúng tập đáp án mới có điểm
    private SubmissionSnapshot.SnapshotResult gradeChoice(SubmissionSnapshot.SnapshotQuestion question,
                                                          SubmissionSnapshot.SnapshotAnswer answer) {
        Set<Long> selected = answer == null ? Set.of() : new HashSet<>(answer.optionIds());
        boolean correct = !selected.isEmpty() && selected.equals(correctOptionIds(question));
        return SubmissionSnapshot.SnapshotResult.builder()
                .correct(correct)
                .earnedScore(correct ? question.score() : BigDecimal.ZERO)
                .build();
    }

    // Lập trình: chạy mọi test, điểm theo tỉ lệ test qua; bỏ trống thì 0 điểm, không chạy
    private SubmissionSnapshot.SnapshotResult gradeCode(SubmissionSnapshot.SnapshotQuestion question,
                                                        SubmissionSnapshot.SnapshotAnswer answer) {
        SubmissionSnapshot.SnapshotCode code = question.code();
        int total = code.testCases().size();
        if (answer == null) {
            return SubmissionSnapshot.SnapshotResult.builder()
                    .correct(false)
                    .earnedScore(BigDecimal.ZERO)
                    .passedTests(0)
                    .totalTests(total)
                    .testResults(List.of())
                    .build();
        }
        List<TestInput> tests = code.testCases().stream()
                .map(test -> new TestInput(test.orderIndex(), test.input() == null ? "" : test.input(),
                        test.expectedOutput()))
                .toList();
        CodeRunInput input = new CodeRunInput(answer.language(), answer.sourceCode(), code.sqlSetup(),
                code.timeLimitMs() == null ? CodeConfig.DEFAULT_TIME_LIMIT_MS : code.timeLimitMs());
        List<TestRun> runs = codeExecutor.runTests(input, tests);
        int passed = (int) runs.stream().filter(run -> run.status() == RunStatus.ACCEPTED).count();
        BigDecimal score = total == 0
                ? BigDecimal.ZERO
                : question.score().multiply(BigDecimal.valueOf(passed))
                        .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        return SubmissionSnapshot.SnapshotResult.builder()
                .correct(total > 0 && passed == total)
                .earnedScore(score)
                .passedTests(passed)
                .totalTests(total)
                .testResults(runs.stream()
                        .map(run -> SubmissionSnapshot.SnapshotTestResult.builder()
                                .orderIndex(run.orderIndex())
                                .status(run.status())
                                .stdout(run.stdout())
                                .stderr(run.stderr())
                                .build())
                        .toList())
                .build();
    }

    // Tự luận: bỏ trống 0 điểm, có bài thì AI chấm; điểm kẹp vào [0, điểm câu]
    private SubmissionSnapshot.SnapshotResult gradeEssay(SubmissionSnapshot.SnapshotQuestion question,
                                                         SubmissionSnapshot.SnapshotAnswer answer) {
        if (answer == null) {
            return SubmissionSnapshot.SnapshotResult.builder().earnedScore(BigDecimal.ZERO).build();
        }
        EssayGrade grade = essayGradingService.grade(question.content(), question.rubric(), question.score(), answer.text());
        if (grade == null || grade.score() == null) {
            throw new IllegalStateException("AI không trả điểm");
        }
        BigDecimal score = grade.score().max(BigDecimal.ZERO).min(question.score()).setScale(2, RoundingMode.HALF_UP);
        return SubmissionSnapshot.SnapshotResult.builder()
                .earnedScore(score)
                .strengths(grade.strengths())
                .weaknesses(grade.weaknesses())
                .improvements(grade.improvements())
                .build();
    }

    private Set<Long> correctOptionIds(SubmissionSnapshot.SnapshotQuestion question) {
        return question.options().stream()
                .filter(SubmissionSnapshot.SnapshotOption::correct)
                .map(SubmissionSnapshot.SnapshotOption::optionId)
                .collect(Collectors.toSet());
    }

    private BigDecimal sumScore(List<SubmissionSnapshot.SnapshotQuestion> questions) {
        return questions.stream()
                .map(q -> q.result() == null ? BigDecimal.ZERO : q.result().earnedScore())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private int countCorrect(List<SubmissionSnapshot.SnapshotQuestion> questions) {
        return (int) questions.stream()
                .filter(q -> q.result() != null && Boolean.TRUE.equals(q.result().correct()))
                .count();
    }
}
