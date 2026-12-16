package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.UpdateProgressRequest;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.LessonProgress;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    // Bài thuộc khóa 7, học viên 42 đã ghi danh
    private void givenEnrolledLesson() {
        Course course = Course.builder().id(7L).build();
        Chapter chapter = Chapter.builder().id(3L).course(course).build();
        when(lessonRepository.findById(21L))
                .thenReturn(Optional.of(Lesson.builder().id(21L).chapter(chapter).build()));
        when(userRepository.findById(42L)).thenReturn(Optional.of(User.builder().id(42L).build()));
        when(enrollmentRepository.findByUserIdAndCourseId(42L, 7L)).thenReturn(Optional.of(
                Enrollment.builder().status(EnrollmentStatus.ACTIVE).build()));
        when(lessonRepository.countByChapter_Course_Id(7L)).thenReturn(5L);
    }

    private LessonProgress savedProgress() {
        ArgumentCaptor<LessonProgress> captor = ArgumentCaptor.forClass(LessonProgress.class);
        verify(progressRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void firstCompletionRecordsCompletedAt() {
        givenEnrolledLesson();
        when(progressRepository.findByUserIdAndLessonId(42L, 21L)).thenReturn(Optional.empty());

        Instant before = Instant.now();
        service.upsertProgress(42L, 21L, new UpdateProgressRequest(300, true));

        Instant completedAt = savedProgress().getCompletedAt();
        assertNotNull(completedAt);
        assertFalse(completedAt.isBefore(before));
    }

    @Test
    void laterSavesKeepTheFirstCompletedAt() {
        givenEnrolledLesson();
        Instant first = Instant.parse("2026-12-01T08:00:00Z");
        LessonProgress existing = LessonProgress.builder().id(1L).isCompleted(true).completedAt(first).build();
        when(progressRepository.findByUserIdAndLessonId(42L, 21L)).thenReturn(Optional.of(existing));

        service.upsertProgress(42L, 21L, new UpdateProgressRequest(10, false));

        LessonProgress saved = savedProgress();
        assertTrue(saved.getIsCompleted());
        assertEquals(first, saved.getCompletedAt());
    }

    @Test
    void unfinishedLessonHasNoCompletedAt() {
        givenEnrolledLesson();
        when(progressRepository.findByUserIdAndLessonId(42L, 21L)).thenReturn(Optional.empty());

        service.upsertProgress(42L, 21L, new UpdateProgressRequest(120, false));

        assertNull(savedProgress().getCompletedAt());
    }

    @Test
    void missingCourseReturnsCourseNotFoundBeforeCountingProgress() {
        when(courseRepository.findById(7L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.getCourseProgress(42L, 7L));

        assertEquals(ErrorCode.COURSE_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(lessonRepository, userRepository, progressRepository, enrollmentRepository);
    }
}
