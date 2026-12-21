package vn.elearning.backend_elearing.course.dto.response;

import java.util.List;

/** Điểm tổng hợp của một khóa; chỉ tính đánh giá đang hiện. */
public record RatingSummaryResponse(
        Double average,
        long count,
        List<StarCount> distribution,
        long unrepliedCount
) {
    public record StarCount(int stars, long count) {
    }
}
