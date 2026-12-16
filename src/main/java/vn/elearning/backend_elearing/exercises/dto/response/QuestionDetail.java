package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.List;

// Câu hỏi đầy đủ cho giảng viên (có explanation, rubric, đáp án)
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuestionDetail(
        String id,
        String content,
        QuestionType questionType,
        BigDecimal score,
        int orderIndex,
        String explanation,
        String rubric,
        List<QuestionOptionDetail> options, // null với câu tự luận, CODE
        CodeQuestionDetail code             // chỉ câu CODE
) {
}
