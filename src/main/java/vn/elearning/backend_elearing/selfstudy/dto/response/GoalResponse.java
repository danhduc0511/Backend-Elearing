package vn.elearning.backend_elearing.selfstudy.dto.response;

import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

// Mục tiêu và tiến độ; chưa đặt mục tiêu thì skillName, targetDate null và các số đếm là 0
@Builder
public record GoalResponse(
        String skillName,
        LocalDate targetDate,
        int dailyLimit,
        List<CourseProgress> courses,
        int progressPercent,
        int completedLessons,
        int totalLessons,
        // Số bài lẽ ra xong tới hôm nay theo kế hoạch đều; null khi không có ngày đích
        Integer expectedLessons
) {
    public record CourseProgress(Long id, String title, int completedLessons, int totalLessons) {
    }
}
