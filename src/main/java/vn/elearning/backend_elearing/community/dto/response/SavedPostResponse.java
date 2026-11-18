package vn.elearning.backend_elearing.community.dto.response;

import lombok.Builder;

@Builder
public record SavedPostResponse(
        Long userId,
        Long postId
) {
}
