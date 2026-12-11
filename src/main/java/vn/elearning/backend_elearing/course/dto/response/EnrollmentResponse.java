package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;

import java.math.BigDecimal;
import java.time.Instant;

@Builder
public record EnrollmentResponse(
        Long id,
        Long userId,
        String userEmail,
        Long courseId,
        String courseTitle,
        String courseSlug,
        String thumbnailUrl,
        BigDecimal pricePaid,
        EnrollmentStatus status,
        Instant enrolledAt
) {
}
