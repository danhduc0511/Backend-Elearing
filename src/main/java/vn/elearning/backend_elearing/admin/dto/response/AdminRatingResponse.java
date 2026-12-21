package vn.elearning.backend_elearing.admin.dto.response;

import vn.elearning.backend_elearing.course.dto.response.RatingResponse;
import vn.elearning.backend_elearing.course.entity.CourseRating;

import java.time.Instant;

/** Đánh giá khóa học cho trang quản trị: như RatingResponse, kèm tên khóa. */
public record AdminRatingResponse(
        Long id,
        Long courseId,
        String courseTitle,
        RatingResponse.Author author,
        int stars,
        String comment,
        Instant createdAt,
        Instant updatedAt,
        RatingResponse.Reply reply,
        boolean hidden
) {
    // Cần nạp sẵn user và course (JOIN FETCH)
    public static AdminRatingResponse from(CourseRating r) {
        RatingResponse base = RatingResponse.from(r);
        return new AdminRatingResponse(base.id(), base.courseId(), r.getCourse().getTitle(), base.author(),
                base.stars(), base.comment(), base.createdAt(), base.updatedAt(), base.reply(), base.hidden());
    }
}
