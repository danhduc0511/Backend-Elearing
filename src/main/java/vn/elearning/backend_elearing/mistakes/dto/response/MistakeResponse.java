package vn.elearning.backend_elearing.mistakes.dto.response;

import vn.elearning.backend_elearing.exercises.dto.response.QuestionResultResponse;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.mistakes.enums.MistakeStatus;

import java.time.Instant;

// Một câu đã từng sai. lastWrongAttempt: câu, đáp án đã chọn, đáp án đúng, giải thích (hoặc nhận xét AI với tự luận)
public record MistakeResponse(
        String questionId,
        Long courseId,
        String courseTitle,
        Long lessonId,          // null nếu câu chỉ được làm trong lượt ôn tập
        String lessonName,
        String tag,
        QuestionType questionType,
        MistakeStatus status,
        int wrongCount,
        int attemptCount,
        Instant lastWrongAt,
        QuestionResultResponse lastWrongAttempt
) {
}
