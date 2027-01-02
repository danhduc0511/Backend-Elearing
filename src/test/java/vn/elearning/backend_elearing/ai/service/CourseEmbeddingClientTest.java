package vn.elearning.backend_elearing.ai.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.ai.config.CourseEmbeddingProperties;
import vn.elearning.backend_elearing.course.entity.CourseEmbedding;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

// Gọi máy chủ HTTP giả để kiểm tra đúng request gửi đi và các kiểu lỗi thật của thư viện
class CourseEmbeddingClientTest {

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();
    private volatile String requestBody;
    private volatile String authorization;
    private volatile int status = 200;
    private volatile int dimensions = CourseEmbedding.DIMENSIONS;
    private volatile int vectors = 1;
    private volatile long delayMillis;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/embeddings", exchange -> {
            calls.incrementAndGet();
            authorization = exchange.getRequestHeaders().getFirst("Authorization");
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] body = (status == 200 ? responseBody() : "{\"error\":{\"message\":\"lỗi\"}}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void embedQuery_sendsModelKeyAndQueryFormat() {
        float[] vector = client("key-rieng").embedQuery("web bán hàng");

        assertEquals(CourseEmbedding.DIMENSIONS, vector.length);
        assertEquals("Bearer key-rieng", authorization);
        assertTrue(requestBody.contains("task: search result | query: web bán hàng"), requestBody);
        assertTrue(requestBody.contains("\"dimensions\":768"), requestBody);
        assertTrue(requestBody.contains("\"model\":\"gemini-embedding-2\""), requestBody);
    }

    @Test
    void embedQuery_onRateLimit_failsWithoutRetry() {
        status = 429;

        assertThrows(RuntimeException.class, () -> client("key").embedQuery("java"));
        assertEquals(1, calls.get());
    }

    @Test
    void embedQuery_onSlowService_failsAtTimeout() {
        delayMillis = 3000;

        long start = System.nanoTime();
        assertThrows(RuntimeException.class, () -> client("key").embedQuery("java"));
        assertTrue(Duration.ofNanos(System.nanoTime() - start).toMillis() < 2500);
        assertEquals(1, calls.get());
    }

    @Test
    void embedQuery_onWrongDimensions_fails() {
        dimensions = 3072;

        assertThrows(IllegalStateException.class, () -> client("key").embedQuery("java"));
    }

    @Test
    void embedDocuments_onMissingVector_fails() {
        // Nhận thiếu vector mà vẫn lưu thì vector sẽ gắn nhầm khóa
        assertThrows(IllegalStateException.class, () -> client("key").embedDocuments(List.of("a", "b")));

        vectors = 2;
        assertEquals(2, client("key").embedDocuments(List.of("a", "b")).size());
    }

    @Test
    void withoutApiKey_isDisabled() {
        CourseEmbeddingClient client = client(" ");

        assertFalse(client.isEnabled());
        assertThrows(IllegalStateException.class, () -> client.embedQuery("java"));
        assertEquals(0, calls.get());
    }

    private CourseEmbeddingClient client(String apiKey) {
        return new CourseEmbeddingClient(new CourseEmbeddingProperties(apiKey,
                "http://127.0.0.1:" + server.getAddress().getPort(), null, Duration.ofMillis(500), null, null));
    }

    // Giống Gemini thật: không có usage, phần tử đầu không có index
    private String responseBody() {
        String vector = String.join(",", Collections.nCopies(dimensions, "0.1"));
        StringBuilder data = new StringBuilder();
        for (int i = 0; i < vectors; i++) {
            data.append(i == 0 ? "" : ",")
                    .append("{\"object\":\"embedding\"").append(i == 0 ? "" : ",\"index\":" + i)
                    .append(",\"embedding\":[").append(vector).append("]}");
        }
        return "{\"object\":\"list\",\"model\":\"m\",\"data\":[" + data + "]}";
    }
}
