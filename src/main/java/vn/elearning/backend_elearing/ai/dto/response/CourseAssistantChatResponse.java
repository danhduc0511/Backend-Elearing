package vn.elearning.backend_elearing.ai.dto.response;

import vn.elearning.backend_elearing.course.enums.CourseLevel;

import java.math.BigDecimal;
import java.util.List;

// Lời đáp, nút chọn nhanh (tối đa 4) và thẻ khóa học đề xuất (tối đa 3)
public record CourseAssistantChatResponse(
        String reply,
        List<String> quickReplies,
        List<CourseCard> courses
) {

    // Dữ liệu thẻ lấy từ DB; chỉ reason do AI viết
    public record CourseCard(
            Long id,
            String slug,
            String title,
            String thumbnailUrl,
            BigDecimal price,
            CourseLevel level,
            String categoryName,
            String teacherName,
            int durationHours,
            String reason
    ) {
    }
}
