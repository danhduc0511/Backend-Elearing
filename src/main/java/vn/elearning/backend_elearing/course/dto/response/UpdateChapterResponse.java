package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;

import java.time.Instant;

@Builder
public record UpdateChapterResponse(
        Long id,
        String title,
        String description,
        Instant createdAt,
        Instant updatedAt

) {
}
