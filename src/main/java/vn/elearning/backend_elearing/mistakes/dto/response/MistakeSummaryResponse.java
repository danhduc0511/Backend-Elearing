package vn.elearning.backend_elearing.mistakes.dto.response;

import java.util.List;

// Đếm lỗi sai; topics xếp theo số câu chưa sửa giảm dần
public record MistakeSummaryResponse(
        int totalMistakes,
        int openCount,
        int fixedCount,
        List<TopicItem> topics
) {
    public record TopicItem(Long courseId, String courseTitle, String tag, int total, int open, int fixed) {
    }
}
