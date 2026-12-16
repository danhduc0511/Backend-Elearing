package vn.elearning.backend_elearing.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Gọi Redis giả lập: đọc kết quả script, Redis lỗi thì cho qua và tạm bỏ qua Redis. */
class TokenBucketRateLimiterTest {

    private static final RateLimitProperties.Policy AUTH = new RateLimitProperties.Policy(
            "auth", List.of("POST /api/v1/auth/login"), RateLimitProperties.KeyBy.IP, 5, 1, Duration.ofSeconds(12));

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);

    @Test
    @SuppressWarnings("unchecked")
    void readsScriptReply_andPassesKeyAndArguments() {
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
                .thenReturn(List.of(0L, 0L, 11_500L));
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(redis, Clock.systemUTC());

        RateLimitResult result = limiter.tryConsume(AUTH, "ip:10.0.0.5");

        assertThat(result).isEqualTo(new RateLimitResult(false, 0, 11_500));
        assertThat(result.retryAfterSeconds()).isEqualTo(12);
        verify(redis).execute(any(RedisScript.class), eq(List.of("elearning:rl:auth:ip:10.0.0.5")),
                eq("5"), eq("0.083333"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void redisDown_allowsRequest_andPausesRedisCalls() {
        when(redis.execute(any(RedisScript.class), anyList(), any(Object[].class)))
                .thenThrow(new RedisConnectionFailureException("down"));
        MutableClock clock = new MutableClock();
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(redis, clock);

        assertThat(limiter.tryConsume(AUTH, "ip:1.2.3.4")).isEqualTo(RateLimitResult.SKIPPED);
        // Trong 5 giây sau lỗi không gọi Redis nữa
        clock.advance(Duration.ofSeconds(4));
        assertThat(limiter.tryConsume(AUTH, "ip:1.2.3.4").allowed()).isTrue();
        verify(redis, times(1)).execute(any(RedisScript.class), anyList(), any(Object[].class));

        clock.advance(Duration.ofSeconds(2));
        limiter.tryConsume(AUTH, "ip:1.2.3.4");
        verify(redis, times(2)).execute(any(RedisScript.class), anyList(), any(Object[].class));
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-17T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
