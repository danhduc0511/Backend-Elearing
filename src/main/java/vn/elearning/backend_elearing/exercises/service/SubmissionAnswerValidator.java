package vn.elearning.backend_elearing.exercises.service;

import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

// Kiểm tra bài nộp theo bản chụp đề; sai thì ném SUBMISSION_INVALID_ANSWER
@Component
public class SubmissionAnswerValidator {

    // Trả câu trả lời theo id câu; câu phải thuộc đề, không trùng, đúng dạng theo loại câu
    public Map<Long, UserAnswer> validate(SubmissionSnapshot snapshot, List<UserAnswer> answers) {
        Map<Long, SubmissionSnapshot.SnapshotQuestion> questions = snapshot.questions().stream()
                .collect(Collectors.toMap(SubmissionSnapshot.SnapshotQuestion::questionId, Function.identity()));
        Map<Long, UserAnswer> result = new HashMap<>();
        for (UserAnswer answer : answers) {
            if (answer == null) {
                throw invalid();
            }
            Long questionId = Long.valueOf(answer.questionId());
            SubmissionSnapshot.SnapshotQuestion question = questions.get(questionId);
            if (question == null || result.put(questionId, answer) != null) {
                throw invalid();
            }
            checkAnswer(question, answer);
        }
        return result;
    }

    // Đổi id dạng chuỗi sang Long (định dạng đã kiểm tra ở request)
    public static List<Long> toLongIds(List<String> ids) {
        return ids == null ? List.of() : ids.stream().map(Long::valueOf).toList();
    }

    private void checkAnswer(SubmissionSnapshot.SnapshotQuestion question, UserAnswer answer) {
        List<Long> selected = toLongIds(answer.selectedOptionIds());
        boolean hasCode = answer.language() != null || answer.sourceCode() != null;

        // Câu CODE chỉ nhận ngôn ngữ + code; có code thì ngôn ngữ phải thuộc câu
        if (question.questionType() == QuestionType.CODE) {
            if (!selected.isEmpty() || (answer.answerText() != null && !answer.answerText().isBlank())) {
                throw invalid();
            }
            if (answer.sourceCode() != null && !answer.sourceCode().isBlank()) {
                if (answer.language() == null) {
                    throw invalid();
                }
                if (!question.code().languages().contains(answer.language())) {
                    throw new AppException(ErrorCode.CODE_LANGUAGE_NOT_ALLOWED);
                }
            }
            return;
        }
        if (hasCode) {
            throw invalid();
        }

        // Câu tự luận không nhận lựa chọn
        if (question.questionType() == QuestionType.ESSAY) {
            if (!selected.isEmpty()) {
                throw invalid();
            }
            return;
        }

        // Câu trắc nghiệm không nhận văn bản
        if (answer.answerText() != null && !answer.answerText().isBlank()) {
            throw invalid();
        }
        // Lựa chọn phải thuộc câu, không trùng; câu chọn một chỉ được chọn một
        Set<Long> optionIds = question.options().stream()
                .map(SubmissionSnapshot.SnapshotOption::optionId)
                .collect(Collectors.toSet());
        Set<Long> unique = new HashSet<>(selected);
        if (unique.size() != selected.size() || !optionIds.containsAll(unique)
                || (question.questionType() == QuestionType.SINGLE_CHOICE && unique.size() > 1)) {
            throw invalid();
        }
    }

    private static AppException invalid() {
        return new AppException(ErrorCode.SUBMISSION_INVALID_ANSWER);
    }
}
