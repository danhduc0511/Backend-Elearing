package vn.elearning.backend_elearing.exercises.entity;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;

import java.util.List;
import java.util.Map;

// Cột questions.code_config (JSONB) của câu CODE; solutionCode chỉ giảng viên thấy
@Builder(toBuilder = true)
public record CodeConfig(
        List<CodeLanguage> languages,
        Map<CodeLanguage, String> starterCode,
        CodeLanguage solutionLanguage,
        String solutionCode,
        String sqlSetup,
        Integer timeLimitMs
) {

    public static final int DEFAULT_TIME_LIMIT_MS = 2000;

    public int effectiveTimeLimitMs() {
        return timeLimitMs == null ? DEFAULT_TIME_LIMIT_MS : timeLimitMs;
    }
}
