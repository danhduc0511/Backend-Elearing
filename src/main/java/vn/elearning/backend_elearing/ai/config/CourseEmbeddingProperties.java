package vn.elearning.backend_elearing.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

// Dịch vụ embedding cho trợ lý AI tìm khóa; apiKey trống thì tắt, trợ lý chỉ tìm theo từ khóa
@ConfigurationProperties(prefix = "course-embedding")
public record CourseEmbeddingProperties(
        String apiKey,
        String baseUrl,
        String model,
        Duration queryTimeout,
        Duration syncTimeout,
        Double minSimilarity
) {

    public CourseEmbeddingProperties {
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai";
        if (model == null || model.isBlank()) model = "gemini-embedding-2";
        if (queryTimeout == null) queryTimeout = Duration.ofSeconds(2);
        if (syncTimeout == null) syncTimeout = Duration.ofSeconds(30);
        if (minSimilarity == null) minSimilarity = 0.67;
    }

    public boolean enabled() {
        return apiKey != null && !apiKey.isBlank();
    }
}
