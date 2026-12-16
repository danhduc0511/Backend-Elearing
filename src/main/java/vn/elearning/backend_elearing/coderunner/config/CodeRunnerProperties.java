package vn.elearning.backend_elearing.coderunner.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

// Cấu hình máy chạy code (Piston); languages giữ thứ tự khai báo để trả ra API 119
@ConfigurationProperties(prefix = "code-runner")
public record CodeRunnerProperties(
        String baseUrl,
        Duration requestTimeout,
        int maxParallel,
        int runRateLimit,
        Map<CodeLanguage, LanguageConfig> languages
) {

    public CodeRunnerProperties {
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "http://localhost:2000";
        if (requestTimeout == null) requestTimeout = Duration.ofSeconds(30);
        if (maxParallel <= 0) maxParallel = 4;
        if (runRateLimit <= 0) runRateLimit = 10;
        languages = languages == null ? Map.of() : new LinkedHashMap<>(languages);
    }

    // piston: tên gói ở Piston; file: tên tệp nguồn gửi lên; name: tên hiển thị
    public record LanguageConfig(String piston, String version, String file, String name) {
    }

    public boolean isEnabled(CodeLanguage language) {
        return languages.containsKey(language);
    }

    public LanguageConfig language(CodeLanguage language) {
        return languages.get(language);
    }
}
