package vn.elearning.backend_elearing.community.dto.response;

import lombok.Builder;

import java.time.Instant;
import java.util.List;

@Builder
public record PostResponse(
        Long id,
        Long userId,
        String fullName,
        String userAvatar,
        String userRole, // STUDENT / TEACHER / ADMIN
        String title,
        String content,
        String linkUrl,
        Boolean isPinned,
        Instant createdAt,
        List<HashtagResponse> hashtags,
        List<Long> courseId,
        long upvoteCount,
        long commentCount,
        boolean isUpvoted,
        boolean isSaved
) {
}
