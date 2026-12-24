package vn.elearning.backend_elearing.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Dữ liệu tạm của luồng quên mật khẩu trên Redis, tự hết hạn.
 * Khóa dùng bản băm của email và resetToken, không lưu giá trị gốc.
 */
@Component
@RequiredArgsConstructor
public class PasswordResetStore {

    public static final Duration OTP_TTL = Duration.ofMinutes(5);
    public static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(10);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    static final Duration SEND_WINDOW = Duration.ofHours(1);
    static final int MAX_SENDS_PER_WINDOW = 5;
    static final int MAX_OTP_ATTEMPTS = 5;

    private static final String PREFIX = "elearning:pwreset:";

    private final StringRedisTemplate redis;

    /** Giữ lượt gửi OTP cho email; false nếu vừa gửi xong hoặc đã gửi quá nhiều lần trong 1 giờ. */
    public boolean tryAcquireSend(String email) {
        String id = sha256(email);
        if (!Boolean.TRUE.equals(redis.opsForValue()
                .setIfAbsent(PREFIX + "cooldown:" + id, "1", RESEND_COOLDOWN))) {
            return false;
        }
        return increment(PREFIX + "sends:" + id, SEND_WINDOW) <= MAX_SENDS_PER_WINDOW;
    }

    /** Lưu OTP mới, thay OTP cũ và tính lại số lần nhập sai. */
    public void saveOtp(String email, String otpHash) {
        redis.delete(attemptsKey(email));
        redis.opsForValue().set(otpKey(email), otpHash, OTP_TTL);
    }

    /**
     * Lấy bản băm OTP cho một lần thử. Đếm trước khi so khớp để nhiều request song song
     * không vượt được giới hạn; quá giới hạn thì hủy OTP.
     */
    public Optional<String> startOtpAttempt(String email) {
        String otpHash = redis.opsForValue().get(otpKey(email));
        if (otpHash == null) {
            return Optional.empty();
        }
        if (increment(attemptsKey(email), OTP_TTL) > MAX_OTP_ATTEMPTS) {
            redis.delete(otpKey(email));
            return Optional.empty();
        }
        return Optional.of(otpHash);
    }

    /** Dùng OTP; chỉ một request nhận được true. */
    public boolean consumeOtp(String email) {
        boolean consumed = Boolean.TRUE.equals(redis.delete(otpKey(email)));
        redis.delete(attemptsKey(email));
        return consumed;
    }

    public void saveResetToken(String resetToken, Long userId) {
        redis.opsForValue().set(tokenKey(resetToken), userId.toString(), RESET_TOKEN_TTL);
    }

    /** Lấy và xóa resetToken trong một lệnh, nên token chỉ dùng được một lần. */
    public Optional<Long> consumeResetToken(String resetToken) {
        return Optional.ofNullable(redis.opsForValue().getAndDelete(tokenKey(resetToken))).map(Long::valueOf);
    }

    private long increment(String key, Duration ttl) {
        // Tạo khóa kèm thời hạn trước, để bộ đếm không bao giờ tồn tại mãi
        redis.opsForValue().setIfAbsent(key, "0", ttl);
        Long count = redis.opsForValue().increment(key);
        return count == null ? Long.MAX_VALUE : count;
    }

    private static String otpKey(String email) {
        return PREFIX + "otp:" + sha256(email);
    }

    private static String attemptsKey(String email) {
        return PREFIX + "attempts:" + sha256(email);
    }

    private static String tokenKey(String resetToken) {
        return PREFIX + "token:" + sha256(resetToken);
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
