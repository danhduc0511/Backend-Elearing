package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.constraints.NotNull;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;

public record UpdateExerciseStatusRequest(
        @NotNull(message = "Trạng thái không được để trống")
        ExerciseStatus status
) {
}
