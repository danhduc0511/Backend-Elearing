package vn.elearning.backend_elearing.exercises.dto.response;

import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;

import java.util.List;
import java.util.Map;

// Phần code của câu CODE cho giảng viên: có lời giải mẫu, SQL setup, mọi test
public record CodeQuestionDetail(
        List<CodeLanguage> languages,
        Map<CodeLanguage, String> starterCode,
        CodeLanguage solutionLanguage,
        String solutionCode,
        String sqlSetup,
        int timeLimitMs,
        List<TestCaseDetail> testCases
) {
}
