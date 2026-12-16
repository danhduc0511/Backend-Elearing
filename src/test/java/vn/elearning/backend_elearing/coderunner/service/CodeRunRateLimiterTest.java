package vn.elearning.backend_elearing.coderunner.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CodeRunRateLimiterTest {

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final Clock clock = new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now.get()); }
    };

    @Test
    void blocksAfterLimitAndFreesAfterWindow() {
        CodeRunRateLimiter limiter = new CodeRunRateLimiter(2, clock);
        limiter.acquire(1L);
        limiter.acquire(1L);
        assertThatThrownBy(() -> limiter.acquire(1L))
                .isInstanceOfSatisfying(AppException.class,
                        e -> org.assertj.core.api.Assertions.assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CODE_RUN_RATE_LIMITED));

        // Người khác không bị ảnh hưởng
        assertThatCode(() -> limiter.acquire(2L)).doesNotThrowAnyException();

        now.addAndGet(CodeRunRateLimiter.WINDOW_MS);
        assertThatCode(() -> limiter.acquire(1L)).doesNotThrowAnyException();
    }
}
