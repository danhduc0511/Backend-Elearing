package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;

import java.math.BigDecimal;
import java.time.Instant;

// Một dòng trong lịch sử làm bài của học viên
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ExerciseSubmissionSummaryResponse(
        String submissionId,
        SubmissionStatus submissionStatus,
        GradingStatus gradingStatus,
        String exerciseId,
        String exerciseTitle,
        Difficulty difficulty,
        ExerciseType exerciseType,
        Integer timeLimit,
        BigDecimal score,
        BigDecimal maxScore,
        Integer correctCount,
        Integer totalQuestions,
        Instant submittedAt
) {
}
