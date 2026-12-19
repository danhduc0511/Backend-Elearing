package vn.elearning.backend_elearing.exercises.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.response.CourseExerciseStatsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsRowResponse;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;

// Thống kê câu hỏi, đề và kết quả làm bài cho giảng viên chủ khóa
public interface ExerciseStatisticsService {

    CourseExerciseStatsResponse getCourseStats(Long courseId, Long userId);

    PageResponse<ExerciseStatsRowResponse> getExerciseRows(
            Long courseId, ExerciseStatus status, Long lessonId, int page, int size, Long userId);

    ExerciseStatsDetailResponse getExerciseDetail(Long exerciseId, Long userId);
}
