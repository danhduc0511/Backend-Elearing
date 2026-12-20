package vn.elearning.backend_elearing.selfstudy.service.model;

import java.time.Instant;

// Tiến độ một bài học; updatedAt là lần mở / xem gần nhất
public record ProgressInfo(Long lessonId, boolean completed, Instant completedAt, Instant updatedAt) {
}
