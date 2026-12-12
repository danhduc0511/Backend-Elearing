package vn.elearning.backend_elearing.ai.dto.response;

import java.util.List;

// Lời chào và nút chọn nhanh khi mở khung chat
public record CourseAssistantStarterResponse(
        String greeting,
        List<String> quickReplies
) {
}
