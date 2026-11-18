package vn.elearning.backend_elearing.community.dto.response;

import lombok.Builder;

import java.util.List;

@Builder
public record PostResponse(
        Long id,
        Long userId,
        String fullName,
        String title,
        String content,
        String linkUrl,
        Boolean isPinned,
        List<HashtagResponse> hashtags,
        List<Long> courseId
) {
}
