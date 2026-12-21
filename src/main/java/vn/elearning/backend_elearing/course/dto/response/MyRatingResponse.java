package vn.elearning.backend_elearing.course.dto.response;

import vn.elearning.backend_elearing.course.enums.RatingBlockReason;

/** Đánh giá của người đang đăng nhập và việc họ có được viết đánh giá mới không. */
public record MyRatingResponse(
        RatingResponse rating,
        boolean canRate,
        RatingBlockReason reason
) {
}
