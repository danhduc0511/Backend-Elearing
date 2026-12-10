package vn.elearning.backend_elearing.skiptests.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules.Reason;

import java.time.Instant;

// Trạng thái kiểm tra vượt của một bài: có cho làm không, vì sao, lượt đang làm và kết quả gần nhất
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SkipTestStatusResponse(
        Long lessonId,
        String lessonName,
        boolean available,
        Reason reason,
        long questionCount,
        int maxQuestions,
        int passPercent,
        Instant retryAt,
        String inProgressTestId,
        LastResult lastResult
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LastResult(String testId, SkipTestStatus status, Integer correctCount, int totalQuestions,
                             Instant submittedAt) {
    }
}
