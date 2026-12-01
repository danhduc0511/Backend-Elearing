package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;

// Lựa chọn có đáp án: dùng cho giảng viên và khi xem lại kết quả sau khi nộp
@Builder
public record QuestionOptionDetail(
        String id,
        int orderIndex,
        String content,
        boolean isCorrect
) {
}
