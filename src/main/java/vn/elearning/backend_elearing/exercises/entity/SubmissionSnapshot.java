package vn.elearning.backend_elearing.exercises.entity;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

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
            SnapshotCode code,
            SnapshotAnswer answer,
            SnapshotResult result
    ) {
    }

    // Câu CODE: cấu hình chạy và mọi test; không lưu lời giải mẫu
    @Builder
    public record SnapshotCode(
            List<CodeLanguage> languages,
            Map<CodeLanguage, String> starterCode,
            String sqlSetup,
            Integer timeLimitMs,
            List<SnapshotTestCase> testCases
    ) {
    }

    @Builder
    public record SnapshotTestCase(
            Integer orderIndex,
            String input,
            String expectedOutput,
            boolean sample
    ) {
    }

    // Kết quả một test lúc chấm; stdout/stderr đã cắt 8 KB
    @Builder
    public record SnapshotTestResult(
            Integer orderIndex,
            RunStatus status,
            String stdout,
            String stderr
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
            String text,
            CodeLanguage language,
            String sourceCode
    ) {

        public SnapshotAnswer(List<Long> optionIds, String text) {
            this(optionIds, text, null, null);
        }
    }

    @Builder
    public record SnapshotResult(
            Boolean correct,
            BigDecimal earnedScore,
            String strengths,
            String weaknesses,
            String improvements,
            Integer passedTests,
            Integer totalTests,
            List<SnapshotTestResult> testResults
    ) {

        public SnapshotResult(Boolean correct, BigDecimal earnedScore, String strengths, String weaknesses,
                              String improvements) {
            this(correct, earnedScore, strengths, weaknesses, improvements, null, null, null);
        }
    }
}
