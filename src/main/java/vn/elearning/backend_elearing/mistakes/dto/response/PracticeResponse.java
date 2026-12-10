package vn.elearning.backend_elearing.mistakes.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionResultResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseQuestion;
import vn.elearning.backend_elearing.mistakes.enums.PracticeStatus;

import java.time.Instant;
import java.util.List;

// Lượt ôn tập. Đang làm: questions (không kèm đáp án). Đã nộp: results + số câu đúng / đã sửa được.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PracticeResponse(
        String sessionId,
        Long courseId,
        String courseTitle,
        PracticeStatus status,
        int totalQuestions,
        Integer correctCount,
        Integer fixedCount,
        Instant startedAt,
        Instant submittedAt,
        List<StartExerciseQuestion> questions,
        List<QuestionResultResponse> results
) {
}
