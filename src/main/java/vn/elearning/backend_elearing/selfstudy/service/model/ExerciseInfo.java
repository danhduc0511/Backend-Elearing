package vn.elearning.backend_elearing.selfstudy.service.model;

import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

// Bài tập đang mở của một bài học
public record ExerciseInfo(Long id, Long lessonId, ExerciseType type) {
}
