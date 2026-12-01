package vn.elearning.backend_elearing.exercises.entity;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.List;

// Bản chụp đề lúc bắt đầu (lưu JSONB); answer/result null tới khi nộp/chấm.
// Chứa cả đáp án, rubric nên chỉ dùng nội bộ, không trả thẳng cho client.
@Builder(toBuilder = true)
public record SubmissionSnapshot(
        String title,
        String description,
        ExerciseType exerciseType,
        Difficulty difficulty,
        Integer timeLimit,
        BigDecimal maxScore,
        List<SnapshotQuestion> questions
) {

    @Builder(toBuilder = true)
    public record SnapshotQuestion(
            Long questionId,
            Integer orderIndex,
            String content,
            QuestionType questionType,
            BigDecimal score,
            String rubric,
            String explanation,
            List<SnapshotOption> options,
            SnapshotAnswer answer,
            SnapshotResult result
    ) {
    }

    @Builder
    public record SnapshotOption(
            Long optionId,
            Integer orderIndex,
            String content,
            boolean correct
    ) {
    }

    @Builder
    public record SnapshotAnswer(
            List<Long> optionIds,
            String text
    ) {
    }

    @Builder
    public record SnapshotResult(
            Boolean correct,
            BigDecimal earnedScore,
            String strengths,
            String weaknesses,
            String improvements
    ) {
    }
}
