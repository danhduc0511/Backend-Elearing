package vn.elearning.backend_elearing.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.auth.dto.ChangePasswordRequest;
import vn.elearning.backend_elearing.auth.dto.LoginRequest;
import vn.elearning.backend_elearing.auth.dto.LoginResponse;
import vn.elearning.backend_elearing.auth.dto.LogoutRequest;
import vn.elearning.backend_elearing.auth.service.AuthService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "User authentication")
public class AuthController {
    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "Log in with email and password")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success("Đăng nhập thành công", authService.login(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "Log out and revoke the refresh token")
    public ApiResponse<Void> logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request);
        return ApiResponse.success("Đăng xuất thành công", null);
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change the authenticated user's password")
    public ApiResponse<Void> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        Long userId = Long.valueOf(jwt.getSubject());
        authService.changePassword(userId, request);
        return ApiResponse.success("Đổi mật khẩu thành công. Vui lòng đăng nhập lại!", null);
    }
}
