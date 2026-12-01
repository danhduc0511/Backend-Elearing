package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;

// Lựa chọn khi làm bài: không có isCorrect để tránh lộ đáp án
@Builder
public record StartExerciseOption(
        String id,
        String content,
        int orderIndex
) {
}
