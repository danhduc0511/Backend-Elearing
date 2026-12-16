package vn.elearning.backend_elearing.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Từ chối access token của tài khoản đã bị khóa, đã bị xóa hoặc mang vai trò cũ (401).
 * Nhờ vậy khóa / đổi vai trò có hiệu lực ở request kế tiếp; FE gặp 401 sẽ tự refresh để lấy vai trò mới.
 */
@RequiredArgsConstructor
public class ActiveUserJwtValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error INACTIVE = new OAuth2Error(
            "invalid_token", "The account is locked or its role has changed", null);

    private final UserAccessChecker userAccessChecker;

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Long userId;
        try {
            userId = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException e) {
            return OAuth2TokenValidatorResult.failure(INACTIVE);
        }
        return userAccessChecker.isAllowed(userId, jwt.getClaimAsString("authorities"))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(INACTIVE);
    }
}
