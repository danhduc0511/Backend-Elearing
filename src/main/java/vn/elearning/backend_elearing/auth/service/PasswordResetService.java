package vn.elearning.backend_elearing.auth.service;

import vn.elearning.backend_elearing.auth.dto.ForgotPasswordRequest;
import vn.elearning.backend_elearing.auth.dto.ResetPasswordRequest;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpRequest;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpResponse;

public interface PasswordResetService {
    void sendOtp(ForgotPasswordRequest request);

    VerifyOtpResponse verifyOtp(VerifyOtpRequest request);

    void resetPassword(ResetPasswordRequest request);
}
