package vn.elearning.backend_elearing.ai.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseEmbedding;
import vn.elearning.backend_elearing.course.repository.CourseEmbeddingRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Định kỳ tính vector cho khóa đã xuất bản còn thiếu hoặc vừa đổi nội dung.
 * So nội dung thay vì nghe sự kiện sửa khóa: lo được cả dữ liệu seed, đổi tên danh mục và lần gọi trước bị lỗi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CourseEmbeddingSync {

    static final int BATCH_SIZE = 20;

    private final CourseEmbeddingClient client;
    private final CourseRepository courseRepository;
    private final CourseEmbeddingRepository embeddingRepository;

    private record Pending(Long courseId, String document, String hash) {
    }

    @Scheduled(initialDelayString = "${course-embedding.sync-initial-delay:10s}",
            fixedDelayString = "${course-embedding.sync-interval:5m}")
    public void sync() {
        if (!client.isEnabled()) {
            return;
        }
        List<Pending> pending = findPending();
        for (int from = 0; from < pending.size(); from += BATCH_SIZE) {
            List<Pending> batch = pending.subList(from, Math.min(from + BATCH_SIZE, pending.size()));
            try {
                save(batch);
            } catch (RuntimeException e) {
                // Dịch vụ đang lỗi thì các lô sau cũng lỗi: dừng, lượt sau làm tiếp phần còn thiếu
                log.warn("Chưa tính được vector cho {} khóa học, thử lại ở lượt sau: {}",
                        pending.size() - from, e.getMessage());
                return;
            }
        }
        if (!pending.isEmpty()) {
            log.info("Đã tính vector cho {} khóa học", pending.size());
        }
    }

    private List<Pending> findPending() {
        Map<Long, String> hashes = embeddingRepository.findHashes().stream()
                .collect(Collectors.toMap(CourseEmbeddingRepository.HashRow::getCourseId,
                        CourseEmbeddingRepository.HashRow::getContentHash));
        List<Pending> pending = new ArrayList<>();
        for (Course course : courseRepository.findPublishedWithCategory()) {
            String document = document(course);
            String hash = sha256(client.modelName() + "\n" + document);
            if (!hash.equals(hashes.get(course.getId()))) {
                pending.add(new Pending(course.getId(), document, hash));
            }
        }
        return pending;
    }

    private void save(List<Pending> batch) {
        List<float[]> vectors = client.embedDocuments(batch.stream().map(Pending::document).toList());
        List<CourseEmbedding> rows = new ArrayList<>();
        for (int i = 0; i < batch.size(); i++) {
            rows.add(new CourseEmbedding(batch.get(i).courseId(), vectors.get(i), batch.get(i).hash(), Instant.now()));
        }
        embeddingRepository.saveAll(rows);
    }

    // Không đưa yêu cầu đầu vào: "cần biết Java" không có nghĩa là khóa dạy Java
    static String document(Course course) {
        List<String> parts = new ArrayList<>();
        parts.add("Danh mục: " + course.getCategory().getTitle());
        if (course.getDescription() != null && !course.getDescription().isBlank()) {
            parts.add(course.getDescription().strip());
        }
        if (!course.getWhatYouWillLearn().isEmpty()) {
            parts.add("Học xong làm được: " + String.join("; ", course.getWhatYouWillLearn()));
        }
        return "title: " + course.getTitle() + " | text: " + String.join("\n", parts);
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
