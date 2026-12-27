package vn.elearning.backend_elearing.user.controller;

import com.nimbusds.jwt.JWT;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.user.dto.request.CreateUserRequest;
import vn.elearning.backend_elearing.user.dto.request.UpdateUserRequest;
import vn.elearning.backend_elearing.user.dto.response.MyProfileResponse;
import vn.elearning.backend_elearing.user.dto.response.UserResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import vn.elearning.backend_elearing.user.service.UserService;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "User", description = "User creation, retrieval, updates agnd soft deletion")
public class UserController {
    private final UserService userService;

    @PostMapping("/create")
    @Operation(summary = "Create a new user")
    public ApiResponse<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.success("Tạo tài khoản thành công", userService.createUser(request));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get a paginated list of users (admin only)")
    public ApiResponse<PageResponse<UserResponse>> getAllUser(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        return ApiResponse.success("Lấy danh sách người dùng thành công", userService.getAllUser(page, size, sortBy, direction));
    }

    @GetMapping("/me")
    @Operation(summary = "Get the authenticated user's profile")
    public ApiResponse<MyProfileResponse> getMe(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy hồ sơ của tôi thành công", userService.getMe(Long.valueOf(jwt.getSubject())));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID")
    public ApiResponse<UserResponse> getUserById(
            @PathVariable @Positive(message = "ID phải là số nguyên dương") Long id) {
        return ApiResponse.success("Lấy thông tin người dùng thành công", userService.getUserById(id));
    }

    @PutMapping()
    @Operation(summary = "Update user information")
    public ApiResponse<UserResponse> updateUser(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateUserRequest request) {
        long userId = Long.valueOf(jwt.getSubject());
        return ApiResponse.success("Cập nhật thông tin người dùng thành công", userService.updateUser(userId, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Soft delete a user (admin only)")
    public ApiResponse<UserResponse> deleteUser(
            @PathVariable @Positive(message = "ID phải là số nguyên dương") Long id) {
        return ApiResponse.success("Xóa người dùng thành công", userService.deleteUser(id));
    }
}
