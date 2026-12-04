package vn.elearning.backend_elearing.community.dto.response;

import lombok.Builder;

import java.time.Instant;
import java.util.List;

@Builder(toBuilder = true)
public record CommentResponse(
        Long id,
        Long userId,
        String fullName,
        String userAvatar,
        String userRole, // STUDENT / TEACHER / ADMIN
        Long parentId,
        String content,
        Instant createdAt,
        List<CommentResponse> replies
) {
}
