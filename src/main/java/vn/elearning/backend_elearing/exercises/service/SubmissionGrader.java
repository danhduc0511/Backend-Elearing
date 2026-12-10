package vn.elearning.backend_elearing.exercises.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.ai.dto.response.EssayGrade;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// Chấm bài: trắc nghiệm chấm ngay, tự luận gọi AI; ghi kết quả vào lượt làm bài
@Slf4j
@Component
@RequiredArgsConstructor
public class SubmissionGrader {

    private final EssayGradingService essayGradingService;

    // Chấm mọi câu theo câu trả lời đã kiểm tra, rồi ghi bản chụp đã chấm, trạng thái chấm, điểm vào submission
    public void grade(ExerciseSubmission submission, SubmissionSnapshot snapshot, Map<Long, UserAnswer> answers,
                      String logRef, Instant now) {
        // 1. Chấm từng câu; AI lỗi thì dừng chấm các câu tự luận sau
        List<SubmissionSnapshot.SnapshotQuestion> graded = new ArrayList<>();
        String gradingError = null;
        for (SubmissionSnapshot.SnapshotQuestion question : snapshot.questions()) {
            SubmissionSnapshot.SnapshotAnswer answer = toSnapshotAnswer(question, answers.get(question.questionId()));
            SubmissionSnapshot.SnapshotResult result = null;
            if (question.questionType() != QuestionType.ESSAY) {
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
        if (snapshot.exerciseType() == ExerciseType.MULTIPLE_CHOICE) {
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
            if (question.questionType() == QuestionType.ESSAY) {
                throw new IllegalArgumentException("gradeChoices không chấm câu tự luận");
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
