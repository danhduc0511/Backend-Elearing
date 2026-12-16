package vn.elearning.backend_elearing.ratelimit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * Lấy 1 token từ bucket trên Redis bằng Lua script (scripts/token_bucket.lua).
 * Redis lỗi thì cho request qua (fail-open), ghi WARN và bỏ qua Redis trong một lúc
 * để mỗi request không phải chờ hết thời gian timeout.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "rate-limit", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TokenBucketRateLimiter {

    static final String KEY_PREFIX = "elearning:rl:";
    static final Duration PAUSE_AFTER_FAILURE = Duration.ofSeconds(5);

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> SCRIPT = loadScript();

    private final StringRedisTemplate redis;
    private final Clock clock;
    private volatile long pausedUntilMs;

    @Autowired
    public TokenBucketRateLimiter(StringRedisTemplate redis) {
        this(redis, Clock.systemUTC());
    }

    TokenBucketRateLimiter(StringRedisTemplate redis, Clock clock) {
        this.redis = redis;
        this.clock = clock;
    }

    /** subject: "u:<userId>" hoặc "ip:<ip>". */
    public RateLimitResult tryConsume(RateLimitProperties.Policy policy, String subject) {
        if (clock.millis() < pausedUntilMs) {
            return RateLimitResult.SKIPPED;
        }
        String key = KEY_PREFIX + policy.name() + ":" + subject;
        try {
            List<?> reply = redis.execute(SCRIPT, List.of(key),
                    Integer.toString(policy.capacity()),
                    String.format(Locale.ROOT, "%.6f", policy.refillPerSecond()));
            if (reply == null || reply.size() < 3) {
                log.warn("Rate limit: Redis trả kết quả không hợp lệ cho {}, cho request qua", key);
                return RateLimitResult.SKIPPED;
            }
            return new RateLimitResult(toLong(reply.get(0)) == 1, toLong(reply.get(1)), toLong(reply.get(2)));
        } catch (RuntimeException e) {
            pausedUntilMs = clock.millis() + PAUSE_AFTER_FAILURE.toMillis();
            log.warn("Rate limit: không gọi được Redis ({}), tạm cho mọi request qua trong {} giây",
                    e.getMessage(), PAUSE_AFTER_FAILURE.toSeconds());
            return RateLimitResult.SKIPPED;
        }
    }

    private static long toLong(Object value) {
        return value instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(value));
    }

    @SuppressWarnings("rawtypes")
    private static RedisScript<List> loadScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("scripts/token_bucket.lua"));
        script.setResultType(List.class);
        return script;
    }
}
