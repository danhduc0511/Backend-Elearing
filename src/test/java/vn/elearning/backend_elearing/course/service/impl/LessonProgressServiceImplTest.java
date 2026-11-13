package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.UpdateProgressRequest;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class LessonProgressServiceImplTest {
    private LessonProgressRepository progressRepository;
    private LessonRepository lessonRepository;
    private UserRepository userRepository;
    private EnrollmentRepository enrollmentRepository;
    private CourseRepository courseRepository;
    private LessonProgressServiceImpl service;

    @BeforeEach
    void setUp() {
        progressRepository = mock(LessonProgressRepository.class);
        lessonRepository = mock(LessonRepository.class);
        userRepository = mock(UserRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        courseRepository = mock(CourseRepository.class);
        service = new LessonProgressServiceImpl(progressRepository, lessonRepository,
                userRepository, enrollmentRepository, courseRepository);
    }

    @Test
    void missingLessonReturnsLessonNotFoundBeforeLookingUpUserOrWritingProgress() {
        when(lessonRepository.findById(21L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class,
                () -> service.upsertProgress(42L, 21L, new UpdateProgressRequest(0, false)));

        assertEquals(ErrorCode.LESSON_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(userRepository, progressRepository, enrollmentRepository, courseRepository);
    }

    @Test
    void missingUserReturnsUserNotFoundWithoutWritingProgress() {
        when(lessonRepository.findById(21L)).thenReturn(Optional.of(Lesson.builder().id(21L).build()));
        when(userRepository.findById(42L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class,
                () -> service.upsertProgress(42L, 21L, new UpdateProgressRequest(0, false)));

        assertEquals(ErrorCode.USER_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(progressRepository, enrollmentRepository, courseRepository);
    }

    @Test
    void missingCourseReturnsCourseNotFoundBeforeCountingProgress() {
        when(courseRepository.findById(7L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.getCourseProgress(42L, 7L));

        assertEquals(ErrorCode.COURSE_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(lessonRepository, userRepository, progressRepository, enrollmentRepository);
    }
}
