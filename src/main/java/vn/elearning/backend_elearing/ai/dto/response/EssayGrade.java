package vn.elearning.backend_elearing.ai.dto.response;

import java.math.BigDecimal;

// Kết quả AI chấm một câu tự luận
public record EssayGrade(
        BigDecimal score,
        String strengths,
        String weaknesses,
        String improvements) {
}
