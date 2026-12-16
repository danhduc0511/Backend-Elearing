package vn.elearning.backend_elearing.ratelimit;

/**
 * Kết quả lấy token. remaining = -1 nghĩa là không kiểm tra được (Redis lỗi) và request được cho qua.
 */
public record RateLimitResult(boolean allowed, long remaining, long retryAfterMs) {

    static final RateLimitResult SKIPPED = new RateLimitResult(true, -1, 0);

    public boolean checked() {
        return remaining >= 0;
    }

    // Retry-After tính bằng giây, làm tròn lên, ít nhất 1
    public long retryAfterSeconds() {
        return Math.max(1, (retryAfterMs + 999) / 1000);
    }
}
