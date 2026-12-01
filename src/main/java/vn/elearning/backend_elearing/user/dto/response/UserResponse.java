package vn.elearning.backend_elearing.user.dto.response;

import lombok.Builder;

import java.time.Instant;

@Builder
public record UserResponse(
        Long id,
        String email,
        String fullName ,
        String phoneNumber,
        String bio,
        String avatarUrl,
        String role,
        String userStatus,
        Instant createdAt
) {}
