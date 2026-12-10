package vn.elearning.backend_elearing.course.dto.response;

import vn.elearning.backend_elearing.course.entity.CourseReview;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.ReviewAction;

import java.time.Instant;

// Một bước duyệt khóa học, kèm trạng thái hiện tại của khóa
public record CourseReviewResponse(
        Long id,
        Long courseId,
        CourseStaus courseStatus,
        ReviewAction action,
        String reason,
        Long actorId,
        String actorName,
        Instant createdAt
) {
    public static CourseReviewResponse from(CourseReview review) {
        return new CourseReviewResponse(
                review.getId(),
                review.getCourse().getId(),
                review.getCourse().getCourseStaus(),
                review.getAction(),
                review.getReason(),
                review.getActor().getId(),
                review.getActor().getFullName(),
                review.getCreatedAt());
    }
}
