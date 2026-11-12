package vn.elearning.backend_elearing.comon.dto;

import lombok.Builder;

@Builder
public record FileResponse(
        String publicId,
        String secureUrl
) {
}
