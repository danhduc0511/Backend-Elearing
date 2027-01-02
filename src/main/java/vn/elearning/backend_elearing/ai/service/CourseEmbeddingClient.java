package vn.elearning.backend_elearing.ai.service;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import vn.elearning.backend_elearing.ai.config.CourseEmbeddingProperties;
import vn.elearning.backend_elearing.course.entity.CourseEmbedding;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Đổi chữ thành vector qua endpoint /embeddings kiểu OpenAI.
 * Gọi HTTP trực tiếp vì Gemini không trả trường usage mà OpenAiEmbeddingModel của Spring AI bắt buộc phải có.
 * Lỗi mạng, hết giờ hay sai key đều ném RuntimeException, nơi gọi tự quyết định cách dự phòng; không tự thử lại.
 */
@Component
public class CourseEmbeddingClient {

    private final CourseEmbeddingProperties properties;
    // Học viên đang chờ nên chờ ngắn; job đồng bộ chờ lâu hơn
    private final RestClient queryClient;
    private final RestClient syncClient;

    record EmbeddingResponse(List<Item> data) {
        record Item(float[] embedding) {
        }
    }

    public CourseEmbeddingClient(CourseEmbeddingProperties properties) {
        this.properties = properties;
        this.queryClient = restClient(properties, properties.queryTimeout());
        this.syncClient = restClient(properties, properties.syncTimeout());
    }

    public boolean isEnabled() {
        return properties.enabled();
    }

    public String modelName() {
        return properties.model();
    }

    public float[] embedQuery(String text) {
        return embed(queryClient, List.of("task: search result | query: " + text)).getFirst();
    }

    // Kết quả cùng thứ tự với documents
    public List<float[]> embedDocuments(List<String> documents) {
        return embed(syncClient, documents);
    }

    private List<float[]> embed(RestClient client, List<String> texts) {
        if (!isEnabled()) {
            throw new IllegalStateException("Chưa khai báo key embedding");
        }
        EmbeddingResponse response = client.post()
                .uri("/embeddings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("model", properties.model(), "input", texts,
                        "dimensions", CourseEmbedding.DIMENSIONS, "encoding_format", "float"))
                .retrieve()
                .body(EmbeddingResponse.class);
        int received = response == null || response.data() == null ? 0 : response.data().size();
        if (received != texts.size()) {
            throw new IllegalStateException("Gửi " + texts.size() + " đoạn nhưng nhận " + received + " vector");
        }
        List<float[]> vectors = response.data().stream().map(EmbeddingResponse.Item::embedding).toList();
        for (float[] vector : vectors) {
            if (vector.length != CourseEmbedding.DIMENSIONS) {
                throw new IllegalStateException("Vector có " + vector.length + " chiều, cần " + CourseEmbedding.DIMENSIONS);
            }
        }
        return vectors;
    }

    private static RestClient restClient(CourseEmbeddingProperties properties, Duration timeout) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(timeout).build());
        factory.setReadTimeout(timeout);
        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey())
                .requestFactory(factory)
                .build();
    }
}
