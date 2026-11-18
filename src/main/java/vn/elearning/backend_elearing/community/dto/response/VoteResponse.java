package vn.elearning.backend_elearing.community.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record VoteResponse(
        Long userId,
        Long postId,
        Long commentId
) {
}
