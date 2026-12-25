package vn.elearning.backend_elearing.course.dto.response;

import java.time.Instant;

/** Kết quả nhắc riêng một học viên. */
public record StudyReminderResponse(Long studentId, Instant remindedAt) {
}
