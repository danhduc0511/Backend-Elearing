package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// Kết quả một lượt làm bài: trả khi nộp, khi xem lại và khi FE chờ AI chấm
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ExerciseSubmissionResponse(
        String submissionId,
        SubmissionStatus submissionStatus,
        GradingStatus gradingStatus,          // null khi chưa nộp hoặc TIMEOUT
        String exerciseId,
        String exerciseTitle,
        ExerciseType exerciseType,
        String courseId,                      // khóa chứa đề, để quay về đúng chỗ
        String lessonId,                      // bài học chứa đề
        BigDecimal totalScore,                // điểm đạt được; null khi chưa chấm xong
        BigDecimal maxScore,
        Integer correctCount,                 // trắc nghiệm
        Integer totalQuestions,
        Instant startedAt,
        Instant submittedAt,
        String failureMessage,                // chỉ khi gradingStatus = FAILED
        List<QuestionResultResponse> results
) {
}
