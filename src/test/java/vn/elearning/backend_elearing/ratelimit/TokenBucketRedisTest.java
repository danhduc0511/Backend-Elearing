package vn.elearning.backend_elearing.ratelimit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Chạy Lua script Token Bucket trên Redis thật (container elearning-redis của docker-compose).
 * Không kết nối được Redis thì bỏ qua cả lớp test.
 */
class TokenBucketRedisTest {

    private static LettuceConnectionFactory factory;
    private static StringRedisTemplate redis;

    private final String subject = "test:" + UUID.randomUUID();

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
        assumeTrue(up, "Redis không chạy, bỏ qua test Lua script");
        redis = new StringRedisTemplate(factory);
    }

    @AfterAll
    static void close() {
        if (factory != null) {
            factory.destroy();
        }
    }

    @AfterEach
    void cleanUp() {
        if (redis != null) {
            redis.delete(List.of(key("burst"), key("slow")));
        }
    }

    @Test
    void emptyBucket_rejectsThenRefills() throws InterruptedException {
        // 3 token, nạp 10 token/giây: hết token thì chờ khoảng 100 ms
        RateLimitProperties.Policy policy = policy("burst", 3, 10, Duration.ofSeconds(1));
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(redis);

        assertThat(limiter.tryConsume(policy, subject)).isEqualTo(new RateLimitResult(true, 2, 0));
        assertThat(limiter.tryConsume(policy, subject).remaining()).isEqualTo(1);
        assertThat(limiter.tryConsume(policy, subject).remaining()).isZero();

        RateLimitResult rejected = limiter.tryConsume(policy, subject);
        assertThat(rejected.allowed()).isFalse();
        assertThat(rejected.retryAfterMs()).isBetween(1L, 100L);

        Thread.sleep(rejected.retryAfterMs() + 50);
        assertThat(limiter.tryConsume(policy, subject).allowed()).isTrue();
    }

    @Test
    void slowRefill_givesRetryAfterInSecondsAndKeyExpires() {
        // Giống nhóm auth: 5 token, 1 token / 12 giây
        RateLimitProperties.Policy policy = policy("slow", 5, 1, Duration.ofSeconds(12));
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(redis);
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryConsume(policy, subject).allowed()).isTrue();
        }

        RateLimitResult rejected = limiter.tryConsume(policy, subject);
        assertThat(rejected.allowed()).isFalse();
        assertThat(rejected.retryAfterSeconds()).isBetween(11L, 12L);

        // TTL = thời gian nạp đầy (60 s) + 1 s
        Long ttl = redis.getExpire(key("slow"));
        assertThat(ttl).isBetween(55L, 61L);
    }

    private String key(String policy) {
        return TokenBucketRateLimiter.KEY_PREFIX + policy + ":" + subject;
    }

    private static RateLimitProperties.Policy policy(String name, int capacity, int refillTokens, Duration period) {
        return new RateLimitProperties.Policy(name, List.of("/**"), RateLimitProperties.KeyBy.IP,
                capacity, refillTokens, period);
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
