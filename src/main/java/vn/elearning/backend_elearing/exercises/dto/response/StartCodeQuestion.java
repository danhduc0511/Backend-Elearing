package vn.elearning.backend_elearing.exercises.dto.response;

import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;

import java.util.List;
import java.util.Map;

// Phần code khi làm bài: không có lời giải, SQL setup, test ẩn
public record StartCodeQuestion(
        List<CodeLanguage> languages,
        Map<CodeLanguage, String> starterCode,
        int timeLimitMs,
        List<SampleTestCase> sampleTests
) {
}
