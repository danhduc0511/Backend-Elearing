package vn.elearning.backend_elearing.coderunner.service;

import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;

// Một bài nộp cần chạy: code, ngôn ngữ, SQL setup (chỉ SQL), giới hạn mỗi lần chạy
public record CodeRunInput(CodeLanguage language, String sourceCode, String sqlSetup, int timeLimitMs) {
}
