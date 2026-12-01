package vn.elearning.backend_elearing.auth.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Builder;

@Builder
public record LoginResponse(
        String accessToken,
        // Refresh token chỉ gửi qua cookie HttpOnly, không trả trong body.
        @JsonIgnore
        String refreshToken,
        String role
) {
}
