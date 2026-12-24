package vn.elearning.backend_elearing.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record VerifyOtpRequest(
        @NotBlank(message = "Email không được để trống")
        @Email(message = "Định dạng email không hợp lệ")
        @Size(max = 254, message = "Email không được quá 254 ký tự")
        String email,

        @NotBlank(message = "Mã OTP không được để trống")
        @Pattern(regexp = "[0-9]{6}", message = "Mã OTP gồm 6 chữ số")
        String otp
) {
}
