package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.List;

// Câu hỏi khi làm bài: không có explanation, rubric
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StartExerciseQuestion(
        String id,
        String content,
        QuestionType questionType,
        BigDecimal score,
        int orderIndex,
        List<StartExerciseOption> options, // null với câu tự luận, CODE
        StartCodeQuestion code             // chỉ câu CODE
) {
}
