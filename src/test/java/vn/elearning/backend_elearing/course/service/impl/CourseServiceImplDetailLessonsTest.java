package vn.elearning.backend_elearing.course.service.impl;

import vn.elearning.backend_elearing.course.service.CourseRatingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.course.dto.response.ChapterResponse;
import vn.elearning.backend_elearing.course.dto.response.CourseDetailResponse;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.LessonType;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** Chi tiết khóa theo slug trả kèm bài học của từng chương, xếp theo thứ tự. */
@ExtendWith(MockitoExtension.class)
class CourseServiceImplDetailLessonsTest {
    @Mock
    private CourseRepository courseRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ChapterRepository chapterRepository;
    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private FileService fileService;
    @Mock
    private CourseRatingService courseRatingService;
    @InjectMocks
    private CourseServiceImpl service;

    @Test
    void courseDetailIncludesOrderedLessonsPerChapter() {
        Chapter second = Chapter.builder().id(20L).chapterName("Nâng cao").orderIndex(2).build();
        Chapter first = Chapter.builder().id(10L).chapterName("Cơ bản").orderIndex(1).build();
        Chapter empty = Chapter.builder().id(30L).chapterName("Trống").orderIndex(3).build();
        Course course = Course.builder()
                .id(5L)
                .slug("sql")
                .teacher(User.builder().id(1L).build())
                .category(Category.builder().id(2L).title("Cơ sở dữ liệu").build())
                .chapters(new ArrayList<>(List.of(second, first, empty)))
                .build();
        when(courseRepository.findBySlugAndCourseStaus("sql", CourseStaus.PUBLISHED))
                .thenReturn(Optional.of(course));
        when(lessonRepository.findOrderedByCourseIds(List.of(5L))).thenReturn(List.of(
                lesson(101L, "SELECT", 1, first),
                lesson(102L, "WHERE", 2, first),
                lesson(201L, "JOIN", 1, second)));

        CourseDetailResponse detail = service.getCourseBySlug("sql");

        List<ChapterResponse> chapters = detail.chapters();
        assertEquals(List.of(10L, 20L, 30L), chapters.stream().map(ChapterResponse::id).toList());
        assertEquals(List.of("101", "102"),
                chapters.get(0).lessons().stream().map(l -> l.id()).toList());
        assertEquals("JOIN", chapters.get(1).lessons().get(0).name());
        assertEquals(LessonType.DOCUMENT, chapters.get(1).lessons().get(0).lessonType());
        assertTrue(chapters.get(2).lessons().isEmpty());
        assertEquals("Cơ sở dữ liệu", detail.categoryName());
    }

    @Test
    void publishedCourseListIncludesCategoryName() {
        Course course = Course.builder()
                .id(7L)
                .slug("docker")
                .teacher(User.builder().id(1L).build())
                .category(Category.builder().id(3L).title("DevOps & Cloud").build())
                .build();
        when(courseRepository.findByCourseStaus(eq(CourseStaus.PUBLISHED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(course)));

        CourseDetailResponse item = service.getAllCourse(1, 50, "createdAt", "desc").content().getFirst();

        assertEquals(3L, item.categoryId());
        assertEquals("DevOps & Cloud", item.categoryName());
    }

    private Lesson lesson(Long id, String name, int order, Chapter chapter) {
        return Lesson.builder()
                .id(id)
                .lessonName(name)
                .orderIndex(order)
                .lessonType(LessonType.DOCUMENT)
                .chapter(chapter)
                .build();
    }
}
