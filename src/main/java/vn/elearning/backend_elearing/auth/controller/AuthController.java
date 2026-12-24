package vn.elearning.backend_elearing.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.auth.dto.ChangePasswordRequest;
import vn.elearning.backend_elearing.auth.dto.ForgotPasswordRequest;
import vn.elearning.backend_elearing.auth.dto.LoginRequest;
import vn.elearning.backend_elearing.auth.dto.LoginResponse;
import vn.elearning.backend_elearing.auth.dto.ResetPasswordRequest;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpRequest;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpResponse;
import vn.elearning.backend_elearing.auth.service.AuthService;
import vn.elearning.backend_elearing.auth.service.PasswordResetService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "User authentication")
public class AuthController {
    static final String REFRESH_TOKEN_COOKIE = "refreshToken";
    private static final String REFRESH_TOKEN_COOKIE_PATH = "/api/v1/auth";

    private final AuthService authService;

    private final PasswordResetService passwordResetService;

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpirationDays;

    @Value("${jwt.refresh-token-cookie-secure}")
    private boolean refreshTokenCookieSecure;

    @PostMapping("/login")
    @Operation(summary = "Log in with email and password; the refresh token is set as an HttpOnly cookie")
    public ApiResponse<LoginResponse> login(
            @Valid @RequestBody LoginRequest request, HttpServletResponse servletResponse) {
        LoginResponse response = authService.login(request);
        addCookie(servletResponse, refreshTokenCookie(response.refreshToken()));
        return ApiResponse.success("Đăng nhập thành công", response);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Get a new access token using the refresh token cookie")
    public ApiResponse<LoginResponse> refreshToken(
            @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken) {
        return ApiResponse.success("Làm mới token thành công", authService.refreshToken(refreshToken));
    }

    @PostMapping("/logout")
    @Operation(summary = "Log out, revoke the refresh token and clear its cookie")
    public ApiResponse<Void> logout(
            @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken,
            HttpServletResponse servletResponse) {
        authService.logout(refreshToken);
        addCookie(servletResponse, clearRefreshTokenCookie());
        return ApiResponse.success("Đăng xuất thành công", null);
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change the authenticated user's password")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletResponse servletResponse
    ) {
        if (jwt == null) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        authService.changePassword(Long.valueOf(jwt.getSubject()), request);
        addCookie(servletResponse, clearRefreshTokenCookie());
        return ApiResponse.success("Đổi mật khẩu thành công. Vui lòng đăng nhập lại!", null);
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Send a password reset OTP; the response is the same whether or not the email exists")
    public ApiResponse<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.sendOtp(request);
        return ApiResponse.success("Nếu email đã đăng ký, mã OTP sẽ được gửi đến hộp thư của bạn", null);
    }

    @PostMapping("/verify-otp")
    @Operation(summary = "Verify the password reset OTP and get a one-time reset token")
    public ApiResponse<VerifyOtpResponse> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return ApiResponse.success("Xác thực OTP thành công", passwordResetService.verifyOtp(request));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Set a new password using the reset token")
    public ApiResponse<Void> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request, HttpServletResponse servletResponse) {
        passwordResetService.resetPassword(request);
        addCookie(servletResponse, clearRefreshTokenCookie());
        return ApiResponse.success("Đặt lại mật khẩu thành công. Vui lòng đăng nhập lại!", null);
    }

    // Gắn cookie vào header Set-Cookie; body vẫn là ApiResponse như các API khác.
    private void addCookie(HttpServletResponse servletResponse, ResponseCookie cookie) {
        servletResponse.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private ResponseCookie refreshTokenCookie(String refreshToken) {
        return buildRefreshTokenCookie(refreshToken, Duration.ofDays(refreshTokenExpirationDays));
    }

    private ResponseCookie clearRefreshTokenCookie() {
        return buildRefreshTokenCookie("", Duration.ZERO);
    }

    private ResponseCookie buildRefreshTokenCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_TOKEN_COOKIE, value)
                .httpOnly(true)
                .secure(refreshTokenCookieSecure)
                .sameSite("Strict")
                .path(REFRESH_TOKEN_COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}
