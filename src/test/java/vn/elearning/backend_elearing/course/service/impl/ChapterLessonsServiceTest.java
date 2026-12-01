package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.response.ChapterLessonsResponse;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChapterLessonsServiceTest {
    @Mock
    private ChapterRepository chapterRepository;
    @Mock
    private CourseRepository courseRepository;
    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private ChapterServiceImpl service;

    private Course course;

    @BeforeEach
    void setUp() {
        course = Course.builder().id(3L).teacher(User.builder().id(5L).build()).build();
    }

    @Test
    void returnsChaptersWithLessonsGroupedInOrder() {
        Chapter first = Chapter.builder().id(10L).chapterName("Chương 1").orderIndex(1).course(course).build();
        Chapter second = Chapter.builder().id(11L).chapterName("Chương 2").orderIndex(2).course(course).build();
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        when(chapterRepository.findByCourse_IdOrderByOrderIndexAsc(3L)).thenReturn(List.of(first, second));
        when(lessonRepository.findByChapter_IdInOrderByOrderIndexAsc(List.of(10L, 11L))).thenReturn(List.of(
                Lesson.builder().id(20L).lessonName("Bài 1.1").orderIndex(1).chapter(first).build(),
                Lesson.builder().id(21L).lessonName("Bài 1.2").orderIndex(2).chapter(first).build()));

        List<ChapterLessonsResponse> result = service.getChaptersWithLessons(3L, 5L);

        assertEquals(2, result.size());
        assertEquals("10", result.get(0).id());
        assertEquals("Chương 1", result.get(0).title());
        assertEquals(List.of("20", "21"), result.get(0).lessons().stream().map(l -> l.id()).toList());
        assertEquals("Bài 1.1", result.get(0).lessons().get(0).name());
        assertTrue(result.get(1).lessons().isEmpty());
    }

    @Test
    void returnsEmptyListWithoutQueryingLessonsWhenCourseHasNoChapter() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        when(chapterRepository.findByCourse_IdOrderByOrderIndexAsc(3L)).thenReturn(List.of());

        assertTrue(service.getChaptersWithLessons(3L, 5L).isEmpty());
        verifyNoInteractions(lessonRepository);
    }

    @Test
    void rejectsTeacherWhoDoesNotOwnCourse() {
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));

        AppException exception = assertThrows(AppException.class, () -> service.getChaptersWithLessons(3L, 6L));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
        verify(chapterRepository, never()).findByCourse_IdOrderByOrderIndexAsc(any());
    }

    @Test
    void returnsNotFoundWhenCourseDoesNotExist() {
        when(courseRepository.findById(3L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.getChaptersWithLessons(3L, 5L));

        assertEquals(ErrorCode.COURSE_NOT_FOUND, exception.getErrorCode());
    }
}
