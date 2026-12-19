package vn.elearning.backend_elearing.exercises.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseSubmissionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.PreviewExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionStatisticsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.SubmissionCourseResponse;
import vn.elearning.backend_elearing.exercises.dto.response.TeacherSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;

import java.util.List;

public interface ExerciseSubmissionService {

    StartExerciseSubmissionResponse startExercise(Long exerciseId, Long userId);

    ExerciseSubmissionResponse submitExercise(ExerciseSubmissionRequest request, Long userId);

    ExerciseSubmissionResponse previewExercise(Long exerciseId, PreviewExerciseRequest request, Long userId);

    ExerciseSubmissionResponse getSubmission(Long submissionId, Long userId);

    PageResponse<ExerciseSubmissionSummaryResponse> getMySubmissions(
            Long userId, Long exerciseId, Long courseId, int page, int size);

    List<SubmissionCourseResponse> getMySubmissionCourses(Long userId);

    ExerciseSubmissionStatisticsResponse getMyStatistics(Long userId);

    // Giảng viên xem lượt của học viên trong các khóa của mình
    PageResponse<TeacherSubmissionSummaryResponse> getTeacherSubmissions(
            Long userId, Long courseId, Long exerciseId, SubmissionStatus status, String keyword, int page, int size);

    ExerciseSubmissionResponse getTeacherSubmission(Long submissionId, Long userId);
}
