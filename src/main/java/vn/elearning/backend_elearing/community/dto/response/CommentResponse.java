package vn.elearning.backend_elearing.community.dto.response;

import lombok.Builder;

import java.time.Instant;

@Builder
public record CommentResponse(
        Long id,
        String fullName,
        String content,
        Instant createdAt
) {
}
