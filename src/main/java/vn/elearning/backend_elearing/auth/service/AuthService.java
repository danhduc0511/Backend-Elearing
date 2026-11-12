package vn.elearning.backend_elearing.auth.service;

import vn.elearning.backend_elearing.auth.dto.ChangePasswordRequest;
import vn.elearning.backend_elearing.auth.dto.LoginRequest;
import vn.elearning.backend_elearing.auth.dto.LoginResponse;
import vn.elearning.backend_elearing.auth.dto.LogoutRequest;

public interface AuthService {
    LoginResponse login(LoginRequest loginRequest);

    void logout(LogoutRequest request);

    void changePassword(Long userId, ChangePasswordRequest request);
}
