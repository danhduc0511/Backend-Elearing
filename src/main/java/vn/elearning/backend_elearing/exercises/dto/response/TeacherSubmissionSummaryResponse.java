package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;

import java.math.BigDecimal;
import java.time.Instant;

// Một lượt làm bài của học viên trong danh sách của giảng viên
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TeacherSubmissionSummaryResponse(
        String submissionId,
        String studentId,
        String studentName,
        String studentEmail,
        String courseId,
        String courseTitle,
        String exerciseId,
        String exerciseTitle,
        SubmissionStatus submissionStatus,
        GradingStatus gradingStatus,
        BigDecimal score,
        BigDecimal maxScore,
        Instant startedAt,
        Instant submittedAt
) {
}
