package vn.elearning.backend_elearing.ai.tool;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantAnswer;
import vn.elearning.backend_elearing.ai.service.CourseHybridSearch;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.spec.CourseSearchSpecs;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

// Các hàm AI được gọi để tra cứu khóa học thật trong DB; userId truyền qua ToolContext
// Không @Transactional: tránh proxy làm mất @Tool, các truy vấn đã nạp sẵn quan hệ cần dùng
@Component
@RequiredArgsConstructor
public class CourseAssistantTools {

    public static final String USER_ID = "userId";
    public static final String ANSWER_TOOL = "answer";
    // Khóa ToolContext: Collection<CourseHit> có thể ghi, nhận mọi kết quả searchCourses trong lượt
    public static final String FOUND_COURSES = "foundCourses";
    static final int MAX_RESULTS = 10;
    static final int MAX_ALREADY_ENROLLED = 5;
    static final int MAX_DESCRIPTION = 200;
    static final int MAX_LIST_ITEMS = 5;
    static final int MAX_LIST_ITEM_LENGTH = 100;

    private final CourseHybridSearch courseHybridSearch;
    private final CourseRepository courseRepository;
    private final CategoryRepository categoryRepository;
    private final EnrollmentRepository enrollmentRepository;

    public record CourseHit(Long id, String title, String description, CourseLevel level, BigDecimal price,
                            String categoryName, String teacherName, int durationHours,
                            List<String> whatYouWillLearn, List<String> prerequisites) {
    }

    // courses: khóa chưa đăng ký để đề xuất; alreadyEnrolled: tên khóa khớp bộ lọc mà học viên đã đăng ký
    public record SearchResult(List<CourseHit> courses, List<String> alreadyEnrolled) {
    }

    public record CategoryHit(Long id, String title) {
    }

    public record EnrolledCourse(Long id, String title, CourseLevel level, String categoryName,
                                 EnrollmentStatus status) {
    }

    @Tool(description = "Tìm khóa học đã xuất bản. courses: khóa học viên chưa đăng ký, tối đa 10, gồm khóa trùng từ khóa và khóa gần nghĩa, phù hợp hơn đứng trước. "
            + "whatYouWillLearn: học xong làm được gì; prerequisites: cần biết gì trước; rỗng là giảng viên chưa khai. "
            + "alreadyEnrolled: tên khóa khớp cùng điều kiện mà học viên đã đăng ký. "
            + "Mọi tham số đều không bắt buộc; bỏ trống để không lọc theo tham số đó.")
    public SearchResult searchCourses(
            @ToolParam(required = false, description = "Tên công nghệ (vd: python, sql, spring) hoặc cụm ngắn nêu điều học viên muốn làm (vd: web bán hàng); tìm theo cả từ trùng lẫn ý nghĩa") String keyword,
            @ToolParam(required = false, description = "Id danh mục lấy từ listCategories") Long categoryId,
            @ToolParam(required = false, description = "Cấp độ: BEGINNER, INTERMEDIATE hoặc ADVANCED") CourseLevel level,
            @ToolParam(required = false, description = "Giá tối đa (VND)") BigDecimal maxPrice,
            @ToolParam(required = false, description = "true để chỉ lấy khóa miễn phí") Boolean freeOnly,
            ToolContext toolContext) {
        BigDecimal priceCap = Boolean.TRUE.equals(freeOnly) ? BigDecimal.ZERO : maxPrice;
        Long userId = userId(toolContext);
        List<CourseHit> hits = courseHybridSearch
                .search(keyword, categoryId, level, priceCap, userId, MAX_RESULTS)
                .stream().map(CourseAssistantTools::toHit).toList();
        // Chỉ theo từ khóa: khớp gần nghĩa dễ làm trợ lý nói nhầm học viên đã đăng ký đúng khóa đang hỏi
        var enrolledSpec = CourseSearchSpecs.publishedMatchingEnrolledBy(keyword, categoryId, level, priceCap, userId);
        List<String> alreadyEnrolled = courseRepository
                .findAll(enrolledSpec, PageRequest.of(0, MAX_ALREADY_ENROLLED))
                .stream().map(Course::getTitle).toList();
        // Ghi lại khóa đã tìm được trong lượt này để service dùng khi phải chuyển câu trả lời chữ thường sang JSON
        if (toolContext.getContext().get(FOUND_COURSES) instanceof Collection<?> found) {
            @SuppressWarnings("unchecked")
            Collection<CourseHit> sink = (Collection<CourseHit>) found;
            sink.addAll(hits);
        }
        return new SearchResult(hits, alreadyEnrolled);
    }

    @Tool(description = "Danh sách danh mục khóa học (id, tên)")
    public List<CategoryHit> listCategories() {
        return categoryRepository.findByCategoryTypeOrderByTitleAsc(CategoryType.COURSE).stream()
                .map(c -> new CategoryHit(c.getId(), c.getTitle()))
                .toList();
    }

    @Tool(description = "Khóa học mà học viên đang học hoặc đã hoàn thành")
    public List<EnrolledCourse> myEnrolledCourses(ToolContext toolContext) {
        Long userId = userId(toolContext);
        return Stream.of(EnrollmentStatus.ACTIVE, EnrollmentStatus.COMPLETED)
                .flatMap(s -> enrollmentRepository.findWithCourseByUser(userId, s).stream())
                .map(CourseAssistantTools::toEnrolled)
                .toList();
    }

    // Lượt trả lời cuối: kết quả trả thẳng về service (returnDirect), không gửi lại cho model
    // Dùng thay JSON mode vì Groq không cho JSON mode cùng tool, còn gpt-oss tự bịa tool "json" khi bị dặn trả JSON
    @Tool(name = ANSWER_TOOL, returnDirect = true,
            description = "Gửi câu trả lời cuối cùng cho học viên. Gọi đúng một lần ở cuối mỗi lượt, sau khi đã tra cứu xong.")
    public CourseAssistantAnswer answer(
            @ToolParam(description = "Lời đáp 1-3 câu, tiếng Việt") String reply,
            @ToolParam(required = false, description = "2-4 câu trả lời gợi ý tiếp theo, viết như lời học viên nói, mỗi câu tối đa 40 ký tự") List<String> quickReplies,
            @ToolParam(required = false, description = "0-3 khóa đề xuất, phù hợp nhất đứng đầu; courseId lấy đúng id từ searchCourses") List<CourseAssistantAnswer.Pick> picks) {
        return new CourseAssistantAnswer(reply, quickReplies, picks);
    }

    private static Long userId(ToolContext toolContext) {
        Object id = toolContext == null ? null : toolContext.getContext().get(USER_ID);
        if (!(id instanceof Long userId)) {
            throw new IllegalStateException("Thiếu userId trong ToolContext");
        }
        return userId;
    }

    private static CourseHit toHit(Course c) {
        return new CourseHit(c.getId(), c.getTitle(), shorten(c.getDescription(), MAX_DESCRIPTION), c.getCourseLevel(), c.getPrice(),
                c.getCategory().getTitle(), c.getTeacher().getFullName(), c.getDurationHours(),
                shortenItems(c.getWhatYouWillLearn()), shortenItems(c.getPrerequisites()));
    }

    private static EnrolledCourse toEnrolled(Enrollment e) {
        Course c = e.getCourseId();
        return new EnrolledCourse(c.getId(), c.getTitle(), c.getCourseLevel(), c.getCategory().getTitle(),
                e.getStatus());
    }

    // Giới hạn số ý và độ dài mỗi ý để không tốn token
    private static List<String> shortenItems(List<String> items) {
        return items.stream()
                .limit(MAX_LIST_ITEMS)
                .map(item -> shorten(item, MAX_LIST_ITEM_LENGTH))
                .toList();
    }

    private static String shorten(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "…";
    }
}
