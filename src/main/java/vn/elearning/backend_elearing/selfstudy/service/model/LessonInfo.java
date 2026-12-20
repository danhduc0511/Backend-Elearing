package vn.elearning.backend_elearing.selfstudy.service.model;

// Một bài học trong khóa đã đăng ký, kèm chương
public record LessonInfo(Long id, String title, Long courseId, Long chapterId, String chapterTitle) {
}
