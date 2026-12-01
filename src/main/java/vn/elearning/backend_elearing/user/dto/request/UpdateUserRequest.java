package vn.elearning.backend_elearing.user.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

import java.time.LocalDate;

public record UpdateUserRequest(
        @Size(max = 100, message = "Full name must not exceed 100 characters")
        @Pattern(regexp = "(?s).*\\S.*", message = "Full name must not be blank")
        String fullName,

        @Email(message = "Email must be valid")
        @Size(max = 254, message = "Email must not exceed 254 characters")
        @Pattern(regexp = "(?s).*\\S.*", message = "Email must not be blank")
        String email,

        @PastOrPresent(message = "Birth date must not be in the future")
        LocalDate birthDate,

        @Size(max = 20, message = "Phone number must not exceed 20 characters")
        String phoneNumber,

        String bio,

        // URL ảnh lấy từ POST /api/v1/files/upload/image
        @URL(message = "Avatar URL must be valid")
        @Size(max = 2048, message = "Avatar URL must not exceed 2048 characters")
        String avatarUrl
) {
}
