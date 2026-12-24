package vn.elearning.backend_elearing.auth.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.auth.dto.ForgotPasswordRequest;
import vn.elearning.backend_elearing.auth.dto.ResetPasswordRequest;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpRequest;
import vn.elearning.backend_elearing.auth.dto.VerifyOtpResponse;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.auth.service.PasswordResetMailer;
import vn.elearning.backend_elearing.auth.service.PasswordResetService;
import vn.elearning.backend_elearing.auth.service.PasswordResetStore;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.security.SecureRandom;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class PasswordResetServiceImpl implements PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int OTP_BOUND = 1_000_000;
    private static final int RESET_TOKEN_BYTES = 32;

    private final UserRepository userRepository;
    private final TokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final PasswordResetStore store;
    private final PasswordResetMailer mailer;

    @Override
    public void sendOtp(ForgotPasswordRequest request) {
        String email = request.email();
        // 1. Giới hạn gửi lại, áp dụng cho cả email không tồn tại
        if (!store.tryAcquireSend(email)) {
            throw new AppException(ErrorCode.OTP_REQUEST_TOO_SOON);
        }

        // 2. Tạo và lưu OTP cho mọi email để phản hồi và thời gian xử lý như nhau, không lộ email nào có tài khoản
        String otp = String.format("%06d", RANDOM.nextInt(OTP_BOUND));
        store.saveOtp(email, passwordEncoder.encode(otp));

        // 3. Chỉ gửi mail cho tài khoản đang hoạt động
        userRepository.findUserByEmail(email)
                .filter(User::isEnabled)
                .ifPresent(user -> mailer.sendOtpAsync(user.getEmail(), user.getFullName(), otp));
    }

    @Override
    public VerifyOtpResponse verifyOtp(VerifyOtpRequest request) {
        String email = request.email();
        // 1. So khớp OTP (mỗi lần gọi tính một lượt thử), khớp thì hủy OTP
        String otpHash = store.startOtpAttempt(email)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_OTP));
        if (!passwordEncoder.matches(request.otp(), otpHash) || !store.consumeOtp(email)) {
            throw new AppException(ErrorCode.INVALID_OTP);
        }

        // 2. Tài khoản không tồn tại hoặc bị khóa trong lúc chờ
        User user = userRepository.findUserByEmail(email)
                .filter(User::isEnabled)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_OTP));

        // 3. Cấp resetToken cho bước đặt mật khẩu mới
        byte[] bytes = new byte[RESET_TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String resetToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        store.saveResetToken(resetToken, user.getId());
        return new VerifyOtpResponse(resetToken, PasswordResetStore.RESET_TOKEN_TTL.toSeconds());
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        // 1. Kiểm tra xác nhận trước khi dùng resetToken, để người dùng nhập lại được
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new AppException(ErrorCode.PASSWORD_CONFIRM_NOT_MATCH);
        }

        // 2. resetToken chỉ dùng được một lần
        User user = store.consumeResetToken(request.resetToken())
                .flatMap(userRepository::findById)
                .filter(User::isEnabled)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_RESET_TOKEN));

        // 3. Lưu mật khẩu mới và xóa mọi refresh token → các phiên khác phải đăng nhập lại
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        tokenRepository.deleteByUser(user);
        auditLogService.record(user, AuditAction.PASSWORD_CHANGED, AuditTargetType.USER, user.getId(), null);
    }
}
