package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// Chi tiết câu ngân hàng kèm đáp án, chỉ cho giảng viên chủ khóa
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BankQuestionResponse(
        String id,
        String courseId,
        String chapterId,   // null khi chưa gắn bài
        String lessonId,
        String lessonTitle,
        QuestionType questionType,
        String content,
        BigDecimal score,
        Difficulty difficulty,
        String tag,
        String explanation,
        String rubric,
        List<QuestionOptionDetail> options, // null với câu tự luận, CODE
        CodeQuestionDetail code,            // chỉ câu CODE
        long exerciseCount,
        Instant createdAt,
        Instant updatedAt
) {
}
