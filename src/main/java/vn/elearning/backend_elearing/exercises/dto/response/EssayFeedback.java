package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;

// Nhận xét của AI cho một câu tự luận
@Builder
public record EssayFeedback(
        String strengths,
        String weaknesses,
        String improvements
) {
}
