package vn.elearning.backend_elearing.admin.dto.request;

import jakarta.validation.constraints.NotNull;
import vn.elearning.backend_elearing.user.enums.UserRole;

/** Đổi vai trò tài khoản. */
public record UpdateUserRoleRequest(
        @NotNull(message = "Vai trò không được để trống")
        UserRole role
) {}
