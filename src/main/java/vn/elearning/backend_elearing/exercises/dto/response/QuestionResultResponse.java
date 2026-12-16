package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.List;

// Kết quả từng câu sau khi nộp, đọc từ snapshot
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuestionResultResponse(
        String questionId,
        int orderIndex,
        String content,
        QuestionType questionType,
        BigDecimal maxScore,
        BigDecimal score,                     // điểm đạt được; null khi tự luận chưa chấm
        Boolean isCorrect,                    // trắc nghiệm, CODE (qua hết test); null với tự luận
        List<QuestionOptionDetail> options,   // trắc nghiệm
        List<String> userSelectedOptionIds,
        List<String> correctOptionIds,
        String explanation,
        String answerText,                    // tự luận
        EssayFeedback feedback,               // tự luận khi đã chấm xong
        CodeLanguage language,                // CODE; null khi bỏ trống
        String sourceCode,
        Integer passedTests,
        Integer totalTests,
        List<TestResultDetail> testResults
) {
}
