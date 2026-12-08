package vn.elearning.backend_elearing.admin.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;

import java.time.Instant;

/**
 * Một dòng trong bảng quản lý tài khoản của admin.
 *
 * @param coursesCount học viên: số khóa đã đăng ký (trừ lượt đã hủy);
 *                     giảng viên: số khóa đang phụ trách; admin: 0
 */
@Builder
public record AdminUserResponse(
        Long id,
        String fullName,
        String email,
        String avatarUrl,
        String phoneNumber,
        UserRole role,
        UserStatus status,
        long coursesCount,
        Instant createdAt
) {}
