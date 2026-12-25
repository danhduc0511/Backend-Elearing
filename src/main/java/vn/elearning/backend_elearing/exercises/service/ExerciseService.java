package vn.elearning.backend_elearing.exercises.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.request.AddExerciseQuestionsRequest;
import vn.elearning.backend_elearing.exercises.dto.request.CreateExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseStatusRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSummaryResponse;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

public interface ExerciseService {

    ExerciseDetailResponse createExercise(CreateExerciseRequest request, Long userId);

    PageResponse<ExerciseSummaryResponse> getExercises(
            Long userId, Long courseId, Long lessonId,
            ExerciseStatus status, ExerciseType exerciseType, Difficulty difficulty,
            int page, int size, String sortBy, String direction);

    ExerciseDetailResponse getExerciseDetail(Long exerciseId, Long userId);

    ExerciseDetailResponse updateExercise(Long exerciseId, UpdateExerciseRequest request, Long userId);

    ExerciseDetailResponse addQuestions(Long exerciseId, AddExerciseQuestionsRequest request, Long userId);

    ExerciseDetailResponse updateExerciseStatus(Long exerciseId, UpdateExerciseStatusRequest request, Long userId);
}
