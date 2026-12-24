package vn.elearning.backend_elearing.auth.dto;

/** resetToken dùng một lần cho bước đặt mật khẩu mới. */
public record VerifyOtpResponse(
        String resetToken,
        long expiresInSeconds
) {
}
