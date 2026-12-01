package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;

import java.time.Instant;

// Kết quả khi bắt đầu (hoặc làm tiếp) một lượt làm bài
@Builder
public record StartExerciseSubmissionResponse(
        String submissionId,
        SubmissionStatus submissionStatus,
        boolean resumed, // true: làm tiếp lượt còn hạn, FE khôi phục bài nháp; false: lượt mới
        StartExerciseDetail exercise,
        Instant startedAt,
        Instant expiresAt,
        long remainingSeconds // số giây còn lại do backend tính, FE đếm ngược không phụ thuộc đồng hồ máy
) {
}
