package vn.elearning.backend_elearing.course.repository.spec;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;

import java.math.BigDecimal;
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

    // Cùng bộ lọc nhưng chỉ lấy khóa học viên đã đăng ký: để trợ lý nói "bạn đã đăng ký" thay vì "không có"
    public static Specification<Course> publishedMatchingEnrolledBy(String keyword, Long categoryId, CourseLevel level,
                                                                    BigDecimal maxPrice, Long userId) {
        Objects.requireNonNull(userId, "userId");
        return matching(keyword, categoryId, level, maxPrice, enrolledBy(userId));
    }

    private static Specification<Course> matching(String keyword, Long categoryId, CourseLevel level,
                                                  BigDecimal maxPrice, Specification<Course> enrollment) {
        return Specification.allOf(Stream.of(
                        published(), keywordLike(keyword), categoryEquals(categoryId),
                        levelEquals(level), priceAtMost(maxPrice), enrollment)
                .filter(Objects::nonNull)
                .toList());
    }

    private static Specification<Course> published() {
        return (root, query, cb) -> cb.equal(root.get("courseStaus"), CourseStaus.PUBLISHED);
    }

    // Khớp khi có ít nhất một từ (từ 2 ký tự) nằm trong tên, mô tả hoặc tên danh mục, không phân biệt hoa thường.
    // Nới thay vì bắt đủ mọi từ: model hay gửi từ khóa chung ("lập trình") chỉ có ở tên danh mục
    static Specification<Course> keywordLike(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        List<String> words = Arrays.stream(keyword.trim().toLowerCase(Locale.ROOT).split("\\s+"))
                .filter(w -> w.length() >= 2)
                .distinct()
                .limit(5)
                .toList();
        if (words.isEmpty()) {
            return null;
        }
        return (root, query, cb) -> cb.or(words.stream()
                .map(w -> "%" + escapeLike(w) + "%")
                .map(p -> cb.or(
                        cb.like(cb.lower(root.get("title")), p, '\\'),
                        cb.like(cb.lower(root.get("description")), p, '\\'),
                        cb.like(cb.lower(root.get("category").get("title")), p, '\\')))
                .toArray(Predicate[]::new));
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
