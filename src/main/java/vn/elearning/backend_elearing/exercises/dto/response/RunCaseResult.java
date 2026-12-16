package vn.elearning.backend_elearing.exercises.dto.response;

import vn.elearning.backend_elearing.exercises.enums.RunStatus;

public record RunCaseResult(
        Integer orderIndex,        // null khi chạy input tự nhập
        RunStatus status,          // null khi input tự nhập chạy xong không lỗi (không có đáp án để so)
        String input,
        String expectedOutput,
        String stdout,
        String stderr,
        Long timeMs
) {
}
