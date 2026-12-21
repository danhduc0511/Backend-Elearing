package vn.elearning.backend_elearing.course.dto.response;

import vn.elearning.backend_elearing.course.entity.CourseRating;

import java.time.Instant;

/** Một đánh giá khóa học, kèm người viết và câu trả lời của giảng viên. */
public record RatingResponse(
        Long id,
        Long courseId,
        Author author,
        int stars,
        String comment,
        Instant createdAt,
        Instant updatedAt,
        Reply reply,
        boolean hidden
) {
    public record Author(Long id, String fullName) {
    }

    public record Reply(String content, Instant repliedAt) {
    }

    // Cần nạp sẵn user (JOIN FETCH); course chỉ lấy id nên không nạp thêm
    public static RatingResponse from(CourseRating r) {
        return new RatingResponse(
                r.getId(),
                r.getCourse().getId(),
                new Author(r.getUser().getId(), r.getUser().getFullName()),
                r.getStars(),
                r.getComment(),
                r.getCreatedAt(),
                r.getUpdatedAt(),
                r.getReply() == null ? null : new Reply(r.getReply(), r.getRepliedAt()),
                r.isHidden());
    }
}
