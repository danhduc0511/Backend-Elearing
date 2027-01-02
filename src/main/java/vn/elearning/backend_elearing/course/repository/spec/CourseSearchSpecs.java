package vn.elearning.backend_elearing.course.repository.spec;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseEmbedding;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

// Điều kiện tìm khóa học đã xuất bản cho trợ lý AI; tham số null thì bỏ qua
public final class CourseSearchSpecs {

    private CourseSearchSpecs() {
    }

    public static Specification<Course> publishedMatching(String keyword, Long categoryId, CourseLevel level,
                                                          BigDecimal maxPrice, Long excludeEnrolledOf) {
        return matching(keyword, categoryId, level, maxPrice, notEnrolledBy(excludeEnrolledOf));
    }

    // Cùng bộ lọc nhưng so theo ý nghĩa thay cho từ khóa; khóa giống nhất đứng trước, chưa có vector thì không ra
    public static Specification<Course> publishedSimilarTo(float[] vector, double minSimilarity, Long categoryId,
                                                           CourseLevel level, BigDecimal maxPrice,
                                                           Long excludeEnrolledOf) {
        return allOf(published(), categoryEquals(categoryId), levelEquals(level), priceAtMost(maxPrice),
                notEnrolledBy(excludeEnrolledOf), similarTo(vector, minSimilarity));
    }

    // Cùng bộ lọc nhưng chỉ lấy khóa học viên đã đăng ký: để trợ lý nói "bạn đã đăng ký" thay vì "không có"
    public static Specification<Course> publishedMatchingEnrolledBy(String keyword, Long categoryId, CourseLevel level,
                                                                    BigDecimal maxPrice, Long userId) {
        Objects.requireNonNull(userId, "userId");
        return matching(keyword, categoryId, level, maxPrice, enrolledBy(userId));
    }

    private static Specification<Course> matching(String keyword, Long categoryId, CourseLevel level,
                                                  BigDecimal maxPrice, Specification<Course> enrollment) {
        return allOf(published(), keywordLike(keyword), categoryEquals(categoryId),
                levelEquals(level), priceAtMost(maxPrice), enrollment, titleMatchesFirst(keyword));
    }

    @SafeVarargs
    private static Specification<Course> allOf(Specification<Course>... specs) {
        return Specification.allOf(Stream.of(specs).filter(Objects::nonNull).toList());
    }

    // Khoảng cách cosine = 1 - độ giống nhau. Cũng đặt thứ tự nên Pageable phải không có sort
    private static Specification<Course> similarTo(float[] vector, double minSimilarity) {
        return (root, query, cb) -> {
            Root<CourseEmbedding> e = query.from(CourseEmbedding.class);
            // Gửi vector dạng chữ "[0.1, 0.2]" rồi ép kiểu: Criteria không nhận float[] làm tham số của cosine_distance
            Expression<Double> distance = cb.function("sql", Double.class,
                    cb.literal("(? <=> cast(? as vector))"), e.get("embedding"), cb.literal(Arrays.toString(vector)));
            query.orderBy(cb.asc(distance), cb.desc(root.get("id")));
            return cb.and(cb.equal(e.get("courseId"), root.get("id")),
                    cb.lessThanOrEqualTo(distance, 1 - minSimilarity));
        };
    }

    private static Specification<Course> published() {
        return (root, query, cb) -> cb.equal(root.get("courseStaus"), CourseStaus.PUBLISHED);
    }

    // Khớp khi có ít nhất một từ (từ 2 ký tự) nằm trong tên, mô tả, kết quả đạt được hoặc tên danh mục, không phân biệt
    // hoa thường. Không tìm trong yêu cầu đầu vào: "java" sẽ ra cả khóa đòi hỏi biết Java chứ không dạy Java.
    // Nới thay vì bắt đủ mọi từ: model hay gửi từ khóa chung ("lập trình") chỉ có ở tên danh mục
    static Specification<Course> keywordLike(String keyword) {
        List<String> patterns = likePatterns(keyword);
        if (patterns.isEmpty()) {
            return null;
        }
        return (root, query, cb) -> {
            // lower() của PostgreSQL không nhận jsonb nên phải đổi sang chuỗi trước
            Expression<String> outcomes = cb.function("jsonb_pretty", String.class, root.get("whatYouWillLearn"));
            return cb.or(patterns.stream()
                    .map(p -> cb.or(
                            cb.like(cb.lower(root.get("title")), p, '\\'),
                            cb.like(cb.lower(root.get("description")), p, '\\'),
                            cb.like(cb.lower(outcomes), p, '\\'),
                            cb.like(cb.lower(root.get("category").get("title")), p, '\\')))
                    .toArray(Predicate[]::new));
        };
    }

    // Chỉ sắp xếp, không lọc: khóa có nhiều từ khóa trong tên hơn đứng trước, sau đó đến khóa mới nhất.
    // Pageable phải không có sort, nếu không Spring Data ghi đè thứ tự này
    private static Specification<Course> titleMatchesFirst(String keyword) {
        List<String> patterns = likePatterns(keyword);
        return (root, query, cb) -> {
            List<Order> orders = new ArrayList<>();
            patterns.stream()
                    .<Expression<Integer>>map(p -> cb.<Integer>selectCase()
                            .when(cb.like(cb.lower(root.get("title")), p, '\\'), 1)
                            .otherwise(0))
                    .reduce(cb::sum)
                    .ifPresent(matches -> orders.add(cb.desc(matches)));
            orders.add(cb.desc(root.get("createdAt")));
            orders.add(cb.desc(root.get("id")));
            query.orderBy(orders);
            return cb.conjunction();
        };
    }

    private static List<String> likePatterns(String keyword) {
        if (keyword == null) {
            return List.of();
        }
        return Arrays.stream(keyword.trim().toLowerCase(Locale.ROOT).split("\\s+"))
                .filter(w -> w.length() >= 2)
                .distinct()
                .limit(5)
                .map(w -> "%" + escapeLike(w) + "%")
                .toList();
    }

    private static Specification<Course> categoryEquals(Long categoryId) {
        return categoryId == null ? null : (root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId);
    }

    private static Specification<Course> levelEquals(CourseLevel level) {
        return level == null ? null : (root, query, cb) -> cb.equal(root.get("courseLevel"), level);
    }

    private static Specification<Course> priceAtMost(BigDecimal maxPrice) {
        return maxPrice == null ? null : (root, query, cb) -> cb.lessThanOrEqualTo(root.get("price"), maxPrice);
    }

    // Bỏ khóa học viên đã đăng ký (trừ lượt đã hủy)
    private static Specification<Course> notEnrolledBy(Long userId) {
        if (userId == null) {
            return null;
        }
        return Specification.not(enrolledBy(userId));
    }

    // Khóa học viên đã đăng ký (trừ lượt đã hủy)
    private static Specification<Course> enrolledBy(Long userId) {
        return (root, query, cb) -> {
            Subquery<Long> enrolled = query.subquery(Long.class);
            var e = enrolled.from(Enrollment.class);
            enrolled.select(e.get("courseId").get("id"))
                    .where(cb.equal(e.get("userId").get("id"), userId),
                            cb.notEqual(e.get("status"), EnrollmentStatus.CANCELLED));
            return root.get("id").in(enrolled);
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
