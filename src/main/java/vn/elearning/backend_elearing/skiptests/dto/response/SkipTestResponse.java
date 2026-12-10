package vn.elearning.backend_elearing.skiptests.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionResultResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseQuestion;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;

import java.time.Instant;
import java.util.List;

// Một lượt kiểm tra vượt. Đang làm: questions (không kèm đáp án). Đã nộp: results + đạt/trượt.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SkipTestResponse(
        String testId,
        Long courseId,
        Long lessonId,
        String lessonName,
        SkipTestStatus status,
        int totalQuestions,
        Integer correctCount,
        int passPercent,
        Instant startedAt,
        Instant submittedAt,
        // Chỉ khi FAILED: thời điểm được làm lại
        Instant retryAt,
        List<StartExerciseQuestion> questions,
        List<QuestionResultResponse> results
) {
}
