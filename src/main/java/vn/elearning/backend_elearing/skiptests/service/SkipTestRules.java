package vn.elearning.backend_elearing.skiptests.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Luật kiểm tra vượt (thuần Java): khi nào được làm, chọn đề, đạt hay không.
 */
public final class SkipTestRules {

    public static final int MAX_QUESTIONS = 10;
    public static final int MIN_QUESTIONS = 3;
    /** Ngưỡng đạt 80%, tính bằng số nguyên để tránh sai số */
    public static final int PASS_PERCENT = 80;
    public static final Duration RETRY_AFTER = Duration.ofHours(24);

    private SkipTestRules() {
    }

    public enum Reason {
        AVAILABLE,
        LESSON_DONE,      // đã học xong bài
        ALREADY_PROVEN,   // đã đạt kiểm tra vượt
        NOT_ENOUGH_QUESTIONS,
        COOLDOWN          // vừa trượt, chưa hết thời gian chờ
    }

    /**
     * @param retryAt thời điểm được làm lại; chỉ có khi COOLDOWN
     */
    public record Availability(Reason reason, Instant retryAt) {
        public boolean available() {
            return reason == Reason.AVAILABLE;
        }
    }

    /**
     * @param lastFailedAt lần trượt gần nhất, null nếu chưa từng trượt
     */
    public static Availability evaluate(boolean lessonDone, boolean proven, long questionCount,
                                        Instant lastFailedAt, Instant now) {
        if (lessonDone) {
            return new Availability(Reason.LESSON_DONE, null);
        }
        if (proven) {
            return new Availability(Reason.ALREADY_PROVEN, null);
        }
        if (questionCount < MIN_QUESTIONS) {
            return new Availability(Reason.NOT_ENOUGH_QUESTIONS, null);
        }
        if (lastFailedAt != null) {
            Instant retryAt = lastFailedAt.plus(RETRY_AFTER);
            if (now.isBefore(retryAt)) {
                return new Availability(Reason.COOLDOWN, retryAt);
            }
        }
        return new Availability(Reason.AVAILABLE, null);
    }

    /** Trộn ngẫu nhiên rồi lấy tối đa {@link #MAX_QUESTIONS} câu */
    public static <T> List<T> pick(List<T> candidates, Random random) {
        List<T> shuffled = new ArrayList<>(candidates);
        Collections.shuffle(shuffled, random);
        return List.copyOf(shuffled.subList(0, Math.min(MAX_QUESTIONS, shuffled.size())));
    }

    public static boolean passed(int correct, int total) {
        return total > 0 && correct * 100 >= total * PASS_PERCENT;
    }
}
