package vn.elearning.backend_elearing.auth.service;

import vn.elearning.backend_elearing.auth.dto.ChangePasswordRequest;
import vn.elearning.backend_elearing.auth.dto.LoginRequest;
import vn.elearning.backend_elearing.auth.dto.LoginResponse;

public interface AuthService {
    LoginResponse login(LoginRequest loginRequest);

    LoginResponse refreshToken(String refreshToken);

    void logout(String refreshToken);

    void changePassword(Long userId, ChangePasswordRequest request);
}
