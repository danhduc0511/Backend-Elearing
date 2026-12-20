package vn.elearning.backend_elearing.selfstudy.dto.response;

import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

@Builder
public record TodayResponse(
        LocalDate date,
        int dailyLimit,
        List<ReviewItemResponse> items,
        // Item đang chờ hẹn các ngày sau
        long upcomingCount,
        // Item hạn tới hôm nay đã xong / bỏ qua trong hôm nay
        long handledCount,
        LessonPlan lessonPlan
) {
    public record LessonPlan(int target, int completedToday, List<PlannedLesson> lessons) {
    }

    public record PlannedLesson(IdTitle course, IdTitle lesson, String chapterTitle) {
    }
}
