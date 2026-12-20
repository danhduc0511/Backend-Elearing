package vn.elearning.backend_elearing.selfstudy.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// Kế hoạch đều: từ mốc đặt kế hoạch tới ngày đích, mỗi ngày xong một phần bằng nhau số bài còn lại
public final class GoalPlan {

    private GoalPlan() {
    }

    // Số bài lẽ ra xong tới hôm nay, làm tròn xuống, trong khoảng [0, total]; không có ngày đích thì null
    public static Integer expectedLessons(LocalDate startDate, int startCompleted, LocalDate targetDate,
                                          int total, LocalDate today) {
        if (targetDate == null) {
            return null;
        }
        long span = ChronoUnit.DAYS.between(startDate, targetDate);
        long elapsed = ChronoUnit.DAYS.between(startDate, today);
        int start = Math.min(Math.max(startCompleted, 0), total);
        if (span <= 0 || elapsed >= span) {
            return total;
        }
        if (elapsed <= 0) {
            return start;
        }
        return (int) (start + (long) (total - start) * elapsed / span);
    }

    // Phần trăm làm tròn xuống; tổng 0 thì 0
    public static int percent(int completed, int total) {
        return total <= 0 ? 0 : (int) ((long) completed * 100 / total);
    }
}
