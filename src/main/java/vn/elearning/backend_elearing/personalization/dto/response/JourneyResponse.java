package vn.elearning.backend_elearing.personalization.dto.response;

import vn.elearning.backend_elearing.personalization.enums.JourneyEventType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// Hành trình học tập trong một khóa: tổng kết + các mốc, mới nhất trước
public record JourneyResponse(Summary summary, List<Event> events) {

    public record Summary(int lessonsCompleted, int exercisesPassed, int chaptersCompleted, int lessonsProven) {
    }

    // title: tên khóa / chương / bài / bài tập tùy loại mốc; score, maxScore chỉ có ở mốc bài tập và kiểm tra vượt
    public record Event(JourneyEventType type, Instant at, Long chapterId, Long lessonId, Long exerciseId,
                        String title, BigDecimal score, BigDecimal maxScore) {
    }
}
