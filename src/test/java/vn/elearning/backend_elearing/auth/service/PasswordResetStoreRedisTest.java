package vn.elearning.backend_elearing.auth.service;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Chạy trên Redis thật (container elearning-redis). Không kết nối được thì bỏ qua cả lớp test.
 * Mỗi test dùng email ngẫu nhiên; khóa tự hết hạn.
 */
class PasswordResetStoreRedisTest {

    private static LettuceConnectionFactory factory;
    private static StringRedisTemplate redis;

    private final String email = UUID.randomUUID() + "@example.com";
    private PasswordResetStore store;

    @BeforeAll
    static void connect() {
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration(
                env("REDIS_HOST", "localhost"), Integer.parseInt(env("REDIS_PORT", "6379")));
        config.setPassword(env("REDIS_PASSWORD", "redis2005"));
        factory = new LettuceConnectionFactory(config);
        factory.afterPropertiesSet();
        boolean up;
        try {
            factory.getConnection().ping();
            up = true;
        } catch (RuntimeException e) {
            up = false;
        }
        assumeTrue(up, "Redis không chạy, bỏ qua test");
        redis = new StringRedisTemplate(factory);
    }

    @AfterAll
    static void close() {
        if (factory != null) {
            factory.destroy();
        }
    }

    @BeforeEach
    void setUp() {
        store = new PasswordResetStore(redis);
    }

    @Test
    void secondSendWithinCooldownIsRejected() {
        assertThat(store.tryAcquireSend(email)).isTrue();
        assertThat(store.tryAcquireSend(email)).isFalse();
    }

    @Test
    void otpAllowsFiveAttemptsEvenInParallelAndNewOtpResetsThem() {
        store.saveOtp(email, "hash");

        long allowed = IntStream.range(0, 30).parallel()
                .filter(i -> store.startOtpAttempt(email).isPresent()).count();

        assertThat(allowed).isEqualTo(5);
        assertThat(store.startOtpAttempt(email)).isEmpty();
        store.saveOtp(email, "hash-2");
        assertThat(store.startOtpAttempt(email)).contains("hash-2");
    }

    @Test
    void otpAndResetTokenAreUsedOnce() {
        store.saveOtp(email, "hash");
        assertThat(store.consumeOtp(email)).isTrue();
        assertThat(store.consumeOtp(email)).isFalse();
        assertThat(store.startOtpAttempt(email)).isEmpty();

        String token = UUID.randomUUID().toString();
        store.saveResetToken(token, 42L);
        assertThat(store.consumeResetToken(token)).contains(42L);
        assertThat(store.consumeResetToken(token)).isEmpty();
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
