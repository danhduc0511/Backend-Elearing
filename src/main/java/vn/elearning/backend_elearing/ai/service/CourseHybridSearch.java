package vn.elearning.backend_elearing.ai.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.ai.config.CourseEmbeddingProperties;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.spec.CourseSearchSpecs;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tìm khóa chưa đăng ký theo cả từ khóa lẫn ý nghĩa, cùng một bộ lọc SQL.
 * Phần vector lỗi hoặc không có kết quả thì trả đúng kết quả tìm theo từ khóa.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CourseHybridSearch {

    // Số khóa lấy từ mỗi cách tìm trước khi gộp
    static final int CANDIDATES = 20;
    // Hằng số thường dùng của RRF: càng lớn thì chênh lệch giữa các thứ hạng đầu càng nhỏ
    static final int RRF_K = 60;

    private final CourseRepository courseRepository;
    private final CourseEmbeddingClient embeddingClient;
    private final CourseEmbeddingProperties properties;

    public List<Course> search(String keyword, Long categoryId, CourseLevel level, BigDecimal maxPrice, Long userId,
                               int limit) {
        List<Course> byMeaning = searchByMeaning(keyword, categoryId, level, maxPrice, userId);
        var keywordSpec = CourseSearchSpecs.publishedMatching(keyword, categoryId, level, maxPrice, userId);
        List<Course> byKeyword = courseRepository
                .findAll(keywordSpec, PageRequest.of(0, byMeaning.isEmpty() ? limit : CANDIDATES)).getContent();
        return byMeaning.isEmpty() ? byKeyword : fuse(byKeyword, byMeaning, limit);
    }

    private List<Course> searchByMeaning(String keyword, Long categoryId, CourseLevel level, BigDecimal maxPrice,
                                         Long userId) {
        if (keyword == null || keyword.isBlank() || !embeddingClient.isEnabled()) {
            return List.of();
        }
        try {
            float[] vector = embeddingClient.embedQuery(keyword.strip());
            var spec = CourseSearchSpecs.publishedSimilarTo(vector, properties.minSimilarity(), categoryId, level,
                    maxPrice, userId);
            return courseRepository.findAll(spec, PageRequest.of(0, CANDIDATES)).getContent();
        } catch (RuntimeException e) {
            log.warn("Không tìm được khóa học theo vector, chỉ dùng từ khóa: {}", e.getMessage());
            return List.of();
        }
    }

    // Reciprocal Rank Fusion: cộng 1/(k + thứ hạng) ở từng danh sách; bằng điểm thì khóa khớp từ khóa đứng trước
    private static List<Course> fuse(List<Course> byKeyword, List<Course> byMeaning, int limit) {
        Map<Long, Course> courses = new LinkedHashMap<>();
        Map<Long, Double> scores = new LinkedHashMap<>();
        for (List<Course> ranked : List.of(byKeyword, byMeaning)) {
            for (int i = 0; i < ranked.size(); i++) {
                Course course = ranked.get(i);
                courses.putIfAbsent(course.getId(), course);
                scores.merge(course.getId(), 1.0 / (RRF_K + i + 1), Double::sum);
            }
        }
        return scores.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                .limit(limit)
                .map(entry -> courses.get(entry.getKey()))
                .toList();
    }
}
