package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.List;

// Thống kê chi tiết một đề: số liệu chung, phân bố điểm, từng câu
@Builder
public record ExerciseStatsDetailResponse(
        ExerciseStatsRowResponse exercise,
        List<ScoreBucket> distribution,
        List<QuestionStats> questions
) {

    // Khoảng điểm [from, to); khoảng cuối gồm cả điểm 10
    public record ScoreBucket(int from, int to, long count) {
    }

    // Thống kê một câu lấy từ bản chụp đề; correctRate null với câu tự luận, options chỉ có ở câu chọn đáp án
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record QuestionStats(
            String questionId,
            Integer orderIndex,
            String content,
            QuestionType questionType,
            BigDecimal score,
            long answered,
            long correctCount,
            BigDecimal correctRate,
            BigDecimal avgScoreRate,
            List<OptionStats> options
    ) {
    }

    public record OptionStats(String optionId, String content, boolean correct, long pickCount) {
    }
}
