package vn.elearning.backend_elearing.mistakes.dto.response;

import java.time.Instant;

// Giải thích AI cho lần sai gần nhất của câu; cached = lấy từ bản đã lưu
public record MistakeExplanationResponse(
        String questionId,
        String whyWrong,
        String correctReasoning,
        String keyTakeaway,
        Instant generatedAt,
        boolean cached
) {
}
