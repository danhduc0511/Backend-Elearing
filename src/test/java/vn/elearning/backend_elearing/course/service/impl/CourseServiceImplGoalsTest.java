package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.course.dto.request.CreateCourseRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.CourseDetailResponse;
import vn.elearning.backend_elearing.course.dto.response.CreateCourseResponse;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.course.service.CourseRatingService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Yêu cầu đầu vào, kết quả đạt được và API đọc khóa của chính giảng viên
@ExtendWith(MockitoExtension.class)
class CourseServiceImplGoalsTest {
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

    private Course course;

    @BeforeEach
    void setUp() {
        course = Course.builder()
                .id(3L)
                .title("Spring")
                .courseStaus(CourseStaus.DRAFT)
                .teacher(User.builder().id(1L).build())
                .category(Category.builder().id(2L).title("BACKEND").build())
                .prerequisites(List.of("Biết Java"))
                .whatYouWillLearn(List.of("Viết REST API"))
                .build();
    }

    private void stubSave() {
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void create_trimsAndDropsBlankItems() {
        stubSave();
        when(userRepository.findById(1L)).thenReturn(Optional.of(
                User.builder().id(1L).role(UserRole.TEACHER).status(UserStatus.ACTIVE).build()));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(course.getCategory()));

        CreateCourseResponse response = service.createCourse(CreateCourseRequest.builder()
                .title("Spring").categoryId(2L)
                .prerequisites(Arrays.asList("  Biết   Java ", " ", null))
                .build(), 1L);

        assertEquals(List.of("Biết Java"), response.prerequisites());
        assertEquals(List.of(), response.whatYouWillLearn());
    }

    @Test
    void update_nullKeepsAndEmptyClears() {
        stubSave();
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));

        CourseDetailResponse response = service.updateCourse(3L,
                UpdateCourseRequest.builder().prerequisites(List.of()).build(), 1L);

        assertEquals(List.of(), response.prerequisites());
        assertEquals(List.of("Viết REST API"), response.whatYouWillLearn());
    }

    @Test
    void getMyCourse_returnsDraftToOwner() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));

        CourseDetailResponse response = service.getMyCourse(3L, 1L);

        assertEquals(CourseStaus.DRAFT, response.courseStaus());
        assertEquals(List.of("Biết Java"), response.prerequisites());
    }

    @Test
    void getMyCourse_rejectsOtherTeacher() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));

        AppException exception = assertThrows(AppException.class, () -> service.getMyCourse(3L, 9L));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
    }
}
