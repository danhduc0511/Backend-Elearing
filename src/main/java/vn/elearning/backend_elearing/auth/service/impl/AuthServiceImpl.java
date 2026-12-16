package vn.elearning.backend_elearing.auth.service.impl;

import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.auth.dto.ChangePasswordRequest;
import vn.elearning.backend_elearing.auth.dto.LoginRequest;
import vn.elearning.backend_elearing.auth.dto.LoginResponse;
import vn.elearning.backend_elearing.auth.entity.Token;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.auth.service.AuthService;
import vn.elearning.backend_elearing.auth.service.JwtService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;


@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final UserRepository userRepository;
    private final TokenRepository tokenRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration ;

    @Override
    @Transactional
    public LoginResponse login(LoginRequest loginRequest) {
        // 1. Xác thực email/mật khẩu (sai thông tin hoặc tài khoản không ACTIVE → AUTHENTICATION_FAILED)
        UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(loginRequest.email(),
                loginRequest.password());
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(authenticationToken);
        } catch (AuthenticationException e) {
            // Ghi lần đăng nhập sai (transaction riêng) rồi ném lại lỗi như cũ
            auditLogService.recordLoginFailed(loginRequest.email(), e instanceof AccountStatusException
                    ? "Tài khoản không còn hoạt động" : "Sai email hoặc mật khẩu");
            throw e;
        }
        User user = (User) authentication.getPrincipal();
        String role = user.getRole().name();

        // 2. Tạo cặp token. Thời hạn từ cấu hình JWT: access token tính bằng giây, refresh token tính bằng ngày.
        String accessToken = jwtService.generateAccessToken(user.getId(), role);
        String refreshToken = jwtService.generateRefreshToken(user.getId());

        // 3. Lưu refresh token để làm mới / thu hồi về sau
        Token token = Token.builder()
                .user(user)
                .token(refreshToken)
                .expiryDate(Instant.now().plus(refreshTokenExpiration, ChronoUnit.DAYS))
                .revoked(false)
                .build();
        tokenRepository.save(token);
        auditLogService.record(user, AuditAction.LOGIN_SUCCESS, AuditTargetType.USER, user.getId(), null);

        // 4. Trả về token và role để Frontend điều hướng (refresh token được controller đặt vào cookie)
        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .role(role)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse refreshToken(String refreshToken) {
        // 1. Cookie không có refresh token
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new AppException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 2. Chỉ refresh token đã lưu khi đăng nhập mới hợp lệ (access token không bao giờ được lưu)
        Token token = tokenRepository.findByToken(refreshToken)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_REFRESH_TOKEN));

        // 3. Token đã bị thu hồi hoặc hết hạn
        if (Boolean.TRUE.equals(token.getRevoked())
                || token.getExpiryDate() == null
                || token.getExpiryDate().isBefore(Instant.now())) {
            throw new AppException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 4. Tài khoản không còn hoạt động
        User user = token.getUser();
        if (!user.isEnabled()) {
            throw new AppException(ErrorCode.AUTHENTICATION_FAILED);
        }

        // 5. Cấp access token mới, giữ nguyên refresh token cũ
        String role = user.getRole().name();
        return LoginResponse.builder()
                .accessToken(jwtService.generateAccessToken(user.getId(), role))
                .refreshToken(refreshToken)
                .role(role)
                .build();
    }

    @Override
    @Transactional
    public void logout(String refreshToken) {
        // 1. Tìm refresh token lấy từ cookie
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new AppException(ErrorCode.REFRESH_TOKEN_NOT_FOUND);
        }
        Token token = tokenRepository.findByToken(refreshToken)
                .orElseThrow(() -> new AppException(ErrorCode.REFRESH_TOKEN_NOT_FOUND));

        // 2. Thu hồi token
        token.setRevoked(true);
        tokenRepository.save(token);
        User user = token.getUser();
        auditLogService.record(user, AuditAction.LOGOUT, AuditTargetType.USER, user.getId(), null);
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        // 1. Lấy người dùng hiện tại
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        // 2. Kiểm tra mật khẩu cũ đúng và mật khẩu mới khác mật khẩu cũ
        if (!passwordEncoder.matches(request.oldPassword(), user.getPassword())) {
            throw new AppException(ErrorCode.PASSWORD_NOT_MATCH);
        }

        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new AppException(ErrorCode.SAME_OLD_PASSWORD);
        }

        // 3. Lưu mật khẩu mới và xóa mọi refresh token → các phiên khác phải đăng nhập lại
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        tokenRepository.deleteByUser(user);
        auditLogService.record(user, AuditAction.PASSWORD_CHANGED, AuditTargetType.USER, userId, null);
    }
}
