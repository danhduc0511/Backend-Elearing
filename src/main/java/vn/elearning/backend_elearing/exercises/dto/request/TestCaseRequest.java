package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TestCaseRequest(
        // null → ""
        @Size(max = 65536, message = "Input của test tối đa 65536 ký tự")
        String input,

        @NotNull(message = "Output mong đợi không được để trống")
        @Size(max = 65536, message = "Output mong đợi tối đa 65536 ký tự")
        String expectedOutput,

        // true: test mẫu học viên thấy; false: test ẩn
        boolean sample
) {
}
