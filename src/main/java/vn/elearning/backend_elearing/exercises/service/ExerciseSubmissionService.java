package vn.elearning.backend_elearing.exercises.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseSubmissionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.PreviewExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionStatisticsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseSubmissionResponse;

public interface ExerciseSubmissionService {

    StartExerciseSubmissionResponse startExercise(Long exerciseId, Long userId);

    ExerciseSubmissionResponse submitExercise(ExerciseSubmissionRequest request, Long userId);

    ExerciseSubmissionResponse previewExercise(Long exerciseId, PreviewExerciseRequest request, Long userId);

    ExerciseSubmissionResponse getSubmission(Long submissionId, Long userId);

    PageResponse<ExerciseSubmissionSummaryResponse> getMySubmissions(Long userId, Long exerciseId, int page, int size);

    ExerciseSubmissionStatisticsResponse getMyStatistics(Long userId);
}
