package vn.elearning.backend_elearing.user.dto.response;

import lombok.Builder;

import java.time.Instant;
import java.time.LocalDate;

// Hồ sơ của chính người đăng nhập; có ngày sinh nên tách khỏi UserResponse (người khác xem được)
@Builder
public record MyProfileResponse(
        Long id,
        String email,
        String fullName,
        String phoneNumber,
        LocalDate birthDate,
        String bio,
        String avatarUrl,
        String role,
        String userStatus,
        Instant createdAt,
        Instant updatedAt
) {}
