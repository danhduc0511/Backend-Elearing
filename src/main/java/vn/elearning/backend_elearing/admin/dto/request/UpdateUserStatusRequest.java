package vn.elearning.backend_elearing.admin.dto.request;

import jakarta.validation.constraints.NotNull;
import vn.elearning.backend_elearing.user.enums.UserStatus;

/** Khóa (INACTIVE) hoặc mở khóa (ACTIVE) tài khoản. */
public record UpdateUserStatusRequest(
        @NotNull(message = "Trạng thái không được để trống")
        UserStatus status
) {}
