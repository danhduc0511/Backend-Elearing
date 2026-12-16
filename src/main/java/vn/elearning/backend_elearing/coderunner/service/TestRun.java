package vn.elearning.backend_elearing.coderunner.service;

import vn.elearning.backend_elearing.exercises.enums.RunStatus;

// Kết quả một lần chạy; status null khi chạy input tự nhập xong mà không lỗi. stdout/stderr đã cắt 8 KB
public record TestRun(Integer orderIndex, RunStatus status, String stdout, String stderr, Long timeMs) {
}
