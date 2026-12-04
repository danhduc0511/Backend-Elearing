package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.time.Instant;

// Một dòng trong danh sách ngân hàng
@Builder
public record BankQuestionSummaryResponse(
        String id,
        String courseId,
        String courseTitle,
        QuestionType questionType,
        String content,
        BigDecimal score,
        Difficulty difficulty,
        String tag,
        long exerciseCount, // số đề đang dùng câu này
        Instant updatedAt
) {
}
