package vn.elearning.backend_elearing.ai.tool;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class CourseAssistantToolsTest {

    private static final Long USER_ID = 7L;
    private static final ToolContext CONTEXT = new ToolContext(Map.of(CourseAssistantTools.USER_ID, USER_ID));

    private CourseRepository courseRepository;
    private CategoryRepository categoryRepository;
    private EnrollmentRepository enrollmentRepository;
    private CourseAssistantTools tools;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        tools = new CourseAssistantTools(courseRepository, categoryRepository, enrollmentRepository);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchCourses_mapsHitsAndLimitsToTenNewestFirst() {
        Course course = course(1L, "Java cơ bản", "x".repeat(300));
        when(courseRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(course)));

        List<CourseAssistantTools.CourseHit> hits =
                tools.searchCourses("java", null, CourseLevel.BEGINNER, null, true, CONTEXT);

        assertEquals(1, hits.size());
        CourseAssistantTools.CourseHit hit = hits.getFirst();
        assertEquals(1L, hit.id());
        assertEquals("Lập trình", hit.categoryName());
        assertEquals("Thầy A", hit.teacherName());
        // Mô tả cắt còn 200 ký tự + dấu "…"
        assertEquals(CourseAssistantTools.MAX_DESCRIPTION + 1, hit.description().length());

        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(courseRepository).findAll(any(Specification.class), page.capture());
        assertEquals(CourseAssistantTools.MAX_RESULTS, page.getValue().getPageSize());
        assertEquals(Sort.Direction.DESC, page.getValue().getSort().getOrderFor("createdAt").getDirection());
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchCourses_recordsHitsIntoFoundCoursesOfContext() {
        when(courseRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(course(1L, "Java cơ bản", null))));
        List<CourseAssistantTools.CourseHit> found = new java.util.ArrayList<>();
        ToolContext context = new ToolContext(Map.of(
                CourseAssistantTools.USER_ID, USER_ID, CourseAssistantTools.FOUND_COURSES, found));

        tools.searchCourses("java", null, null, null, null, context);

        assertEquals(List.of(1L), found.stream().map(CourseAssistantTools.CourseHit::id).toList());
    }

    @Test
    void searchCourses_withoutUserIdInContext_fails() {
        assertThrows(IllegalStateException.class,
                () -> tools.searchCourses(null, null, null, null, null, new ToolContext(Map.of())));
        verifyNoInteractions(courseRepository);
    }

    @Test
    void listCategories_returnsCourseCategoriesOnly() {
        Category category = Category.builder().id(3L).title("Lập trình").build();
        when(categoryRepository.findByCategoryTypeOrderByTitleAsc(CategoryType.COURSE)).thenReturn(List.of(category));

        List<CourseAssistantTools.CategoryHit> result = tools.listCategories();

        assertEquals(List.of(new CourseAssistantTools.CategoryHit(3L, "Lập trình")), result);
    }

    @Test
    void myEnrolledCourses_combinesActiveAndCompletedOfCurrentUser() {
        Enrollment active = enrollment(course(1L, "Java cơ bản", null), EnrollmentStatus.ACTIVE);
        Enrollment done = enrollment(course(2L, "Git nhập môn", null), EnrollmentStatus.COMPLETED);
        when(enrollmentRepository.findWithCourseByUser(USER_ID, EnrollmentStatus.ACTIVE)).thenReturn(List.of(active));
        when(enrollmentRepository.findWithCourseByUser(USER_ID, EnrollmentStatus.COMPLETED)).thenReturn(List.of(done));

        List<CourseAssistantTools.EnrolledCourse> result = tools.myEnrolledCourses(CONTEXT);

        assertEquals(List.of(1L, 2L), result.stream().map(CourseAssistantTools.EnrolledCourse::id).toList());
        assertEquals(EnrollmentStatus.COMPLETED, result.get(1).status());
        verify(enrollmentRepository, never()).findWithCourseByUser(anyLong(), eq(EnrollmentStatus.CANCELLED));
    }

    @Test
    void answer_wrapsArgumentsIntoAnswer() {
        var picks = List.of(new vn.elearning.backend_elearing.ai.dto.response.CourseAssistantAnswer.Pick(5L, "Hợp"));

        var answer = tools.answer("Chào", List.of("Rẻ hơn"), picks);

        assertEquals("Chào", answer.reply());
        assertEquals(List.of("Rẻ hơn"), answer.quickReplies());
        assertEquals(picks, answer.picks());
    }

    private static Course course(Long id, String title, String description) {
        return Course.builder()
                .id(id)
                .title(title)
                .description(description)
                .price(BigDecimal.ZERO)
                .durationHours(10)
                .courseLevel(CourseLevel.BEGINNER)
                .category(Category.builder().id(3L).title("Lập trình").build())
                .teacher(User.builder().fullName("Thầy A").build())
                .build();
    }

    private static Enrollment enrollment(Course course, EnrollmentStatus status) {
        return Enrollment.builder().courseId(course).status(status).build();
    }
}
