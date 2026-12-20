package vn.elearning.backend_elearing.selfstudy.service.model;

import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;

import java.time.LocalDate;

// Item mới do luật sinh ra, chưa lưu
public record NewItem(Long lessonId, ReviewReason reason, int stage, LocalDate dueDate, Long sourceLessonId) {
}
