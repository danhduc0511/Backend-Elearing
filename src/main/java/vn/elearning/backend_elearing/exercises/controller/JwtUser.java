package vn.elearning.backend_elearing.exercises.controller;

import org.springframework.security.oauth2.jwt.Jwt;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

// Lấy id người dùng từ subject của JWT; thiếu hoặc sai định dạng thì UNAUTHENTICATED
final class JwtUser {

    private JwtUser() {
    }

    static Long userId(Jwt jwt) {
        if (jwt == null) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
    }
}
