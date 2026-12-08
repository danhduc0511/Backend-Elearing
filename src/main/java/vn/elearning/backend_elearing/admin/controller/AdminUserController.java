package vn.elearning.backend_elearing.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.admin.dto.request.UpdateUserRoleRequest;
import vn.elearning.backend_elearing.admin.dto.request.UpdateUserStatusRequest;
import vn.elearning.backend_elearing.admin.dto.response.AdminUserResponse;
import vn.elearning.backend_elearing.admin.service.AdminUserService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;

/**
 * Quản lý tài khoản cho admin. Quyền ADMIN được chặn ở SecurityConfig (/api/v1/admin/**).
 */
@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@Tag(name = "Admin - Users", description = "Quản lý tài khoản (chỉ ADMIN)")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    @Operation(summary = "Danh sách tài khoản, lọc theo từ khóa (họ tên/email), vai trò, trạng thái; mới tạo trước")
    public ApiResponse<PageResponse<AdminUserResponse>> getUsers(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "role", required = false) UserRole role,
            @RequestParam(value = "status", required = false) UserStatus status,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size
    ) {
        return ApiResponse.success("Lấy danh sách tài khoản thành công",
                adminUserService.getUsers(keyword, role, status, page, size));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Khóa (INACTIVE) hoặc mở khóa (ACTIVE) tài khoản; khóa thì thu hồi refresh token")
    public ApiResponse<AdminUserResponse> updateStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id,
            @Valid @RequestBody UpdateUserStatusRequest request
    ) {
        return ApiResponse.success("Cập nhật trạng thái tài khoản thành công",
                adminUserService.updateStatus(JwtUser.userId(jwt), id, request.status()));
    }

    @PatchMapping("/{id}/role")
    @Operation(summary = "Đổi vai trò tài khoản; giảng viên còn khóa học thì không đổi được")
    public ApiResponse<AdminUserResponse> updateRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id,
            @Valid @RequestBody UpdateUserRoleRequest request
    ) {
        return ApiResponse.success("Cập nhật vai trò tài khoản thành công",
                adminUserService.updateRole(JwtUser.userId(jwt), id, request.role()));
    }
}
