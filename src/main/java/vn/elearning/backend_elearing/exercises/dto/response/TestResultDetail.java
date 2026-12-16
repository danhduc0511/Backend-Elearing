package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;

// Kết quả một test khi xem bài; test ẩn chỉ có orderIndex, sample, status
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TestResultDetail(
        int orderIndex,
        boolean sample,
        RunStatus status,
        String input,
        String expectedOutput,
        String stdout,
        String stderr
) {
}
