package vn.elearning.backend_elearing.selfstudy.dto.response;

import java.time.LocalDate;
import java.util.List;

public record ActivityResponse(
        int currentStreak,
        int longestStreak,
        TodayActivity today,
        // Tháng hiện tại dạng yyyy-MM
        String month,
        // Ngày có học trong tháng hiện tại, tăng dần
        List<LocalDate> activeDays
) {
    public record TodayActivity(int completedLessons, int submissions) {
    }
}
