package vn.elearning.backend_elearing.community.dto.response;

import lombok.Builder;

@Builder
public record HashtagResponse(
        Long id,
        String name
) {
}
