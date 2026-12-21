package vn.elearning.backend_elearing.course.service.impl;

import vn.elearning.backend_elearing.course.service.CourseRatingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.course.dto.request.UpdateCourseRequest;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseServiceImplUpdateThumbnailTest {
    private static final String OLD_URL =
            "https://res.cloudinary.com/demo/image/upload/v1700000000/elearing/images/old.jpg";
    private static final String NEW_URL =
            "https://res.cloudinary.com/demo/image/upload/v1700000001/elearing/images/new.jpg";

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
                .teacher(User.builder().id(1L).build())
                .category(Category.builder().id(2L).title("BACKEND").build())
                .build();
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private UpdateCourseRequest request(String thumbnailUrl) {
        return UpdateCourseRequest.builder().thumbnailUrl(thumbnailUrl).build();
    }

    @Test
    void deletesOldThumbnailWhenChanged() {
        course.setThumbnailUrl(OLD_URL);

        service.updateCourse(3L, request(" " + NEW_URL + " "), 1L);

        assertEquals(NEW_URL, course.getThumbnailUrl());
        verify(fileService).deleteByUrl(OLD_URL);
    }

    @Test
    void keepsThumbnailWhenSameUrlIsSent() {
        course.setThumbnailUrl(OLD_URL);

        service.updateCourse(3L, request(OLD_URL), 1L);

        verifyNoInteractions(fileService);
    }

    @Test
    void doesNotDeleteWhenCourseHadNoThumbnail() {
        service.updateCourse(3L, request(NEW_URL), 1L);

        assertEquals(NEW_URL, course.getThumbnailUrl());
        verifyNoInteractions(fileService);
    }
}
