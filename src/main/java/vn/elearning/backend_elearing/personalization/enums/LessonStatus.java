package vn.elearning.backend_elearing.personalization.enums;

// Trạng thái một bài trong lộ trình khóa học
public enum LessonStatus {
    WEAK,
    DONE,
    PROVEN, // đã đạt kiểm tra vượt: lộ trình bỏ qua, không tính vào % hoàn thành khóa
    IN_PROGRESS,
    NEXT,
    TODO
}
