package vn.elearning.backend_elearing.coderunner.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.coderunner.config.CodeRunnerProperties;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Cửa sổ trượt 60 giây trong bộ nhớ theo userId, dùng chung cho API 120–122; nộp bài không tính
@Component
public class CodeRunRateLimiter {

    static final long WINDOW_MS = 60_000;

    private final int limit;
    private final Clock clock;
    private final Map<Long, Deque<Long>> runs = new ConcurrentHashMap<>();

    @Autowired
    public CodeRunRateLimiter(CodeRunnerProperties properties) {
        this(properties.runRateLimit(), Clock.systemUTC());
    }

    CodeRunRateLimiter(int limit, Clock clock) {
        this.limit = limit;
        this.clock = clock;
    }

    // Ghi một lần chạy; quá limit lần trong 60 giây thì ném CODE_RUN_RATE_LIMITED
    public void acquire(Long userId) {
        long now = clock.millis();
        Deque<Long> times = runs.computeIfAbsent(userId, id -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && now - times.peekFirst() >= WINDOW_MS) {
                times.pollFirst();
            }
            if (times.size() >= limit) {
                throw new AppException(ErrorCode.CODE_RUN_RATE_LIMITED);
            }
            times.addLast(now);
        }
    }
}
