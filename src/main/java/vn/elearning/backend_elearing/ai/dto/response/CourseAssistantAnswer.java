package vn.elearning.backend_elearing.ai.dto.response;

import java.util.List;

// JSON model trả về; BE dùng picks để nạp thẻ khóa học từ DB
public record CourseAssistantAnswer(
        String reply,
        List<String> quickReplies,
        List<Pick> picks
) {

    public record Pick(Long courseId, String reason) {
    }
}
