package vn.elearning.backend_elearing.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/**
 * Cấu hình giới hạn request (khối rate-limit trong application.yaml).
 * Request khớp nhóm đầu tiên theo thứ tự khai báo; mỗi request chỉ trừ token của một nhóm.
 */
@ConfigurationProperties(prefix = "rate-limit")
public record RateLimitProperties(
        Boolean enabled,
        // Chỉ bật khi BE chạy sau proxy tin cậy; không thì client tự đặt X-Forwarded-For để né giới hạn
        boolean trustForwardedFor,
        List<Policy> policies
) {

    public RateLimitProperties {
        if (enabled == null) enabled = true;
        policies = policies == null ? List.of() : List.copyOf(policies);
    }

    public enum KeyBy {
        // Theo IP người gọi
        IP,
        // Theo userId trong access token; chưa đăng nhập thì theo IP
        USER
    }

    /**
     * paths: "POST /api/v1/auth/login" (chỉ phương thức đó) hoặc "/api/v1/**" (mọi phương thức).
     * Bucket chứa tối đa capacity token, nạp refillTokens token mỗi refillPeriod.
     */
    public record Policy(String name, List<String> paths, KeyBy by,
                         int capacity, int refillTokens, Duration refillPeriod) {

        public Policy {
            paths = paths == null ? List.of() : List.copyOf(paths);
            if (by == null) by = KeyBy.USER;
            if (capacity <= 0) capacity = 60;
            if (refillTokens <= 0) refillTokens = 1;
            if (refillPeriod == null || refillPeriod.isZero() || refillPeriod.isNegative()) {
                refillPeriod = Duration.ofSeconds(1);
            }
        }

        // Số token nạp mỗi giây
        public double refillPerSecond() {
            return refillTokens * 1000.0 / refillPeriod.toMillis();
        }
    }
}
