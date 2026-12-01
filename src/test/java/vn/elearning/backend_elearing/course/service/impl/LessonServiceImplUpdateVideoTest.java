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
import vn.elearning.backend_elearing.course.dto.request.UpdateLessonRequest;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.enums.LessonType;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.entity.User;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LessonServiceImplUpdateVideoTest {
    private static final String OLD_URL =
            "https://res.cloudinary.com/demo/video/upload/v1700000000/elearing/videos/old.mp4";
    private static final String NEW_URL =
            "https://res.cloudinary.com/demo/video/upload/v1700000001/elearing/videos/new.mp4";

    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private ChapterRepository chapterRepository;
    @Mock
    private FileService fileService;
    @InjectMocks
    private LessonServiceImpl service;

    private Lesson lesson;

    @BeforeEach
    void setUp() {
        lesson = Lesson.builder()
                .id(25L)
                .lessonName("Bài 1")
                .lessonType(LessonType.VIDEO)
                .isFree(false)
                .chapter(Chapter.builder().id(11L)
                        .course(Course.builder().id(3L).teacher(User.builder().id(1L).build()).build())
                        .build())
                .build();
        when(lessonRepository.findById(25L)).thenReturn(Optional.of(lesson));
    }

    private UpdateLessonRequest request(String videoKey) {
        return UpdateLessonRequest.builder().lessonId(25L).videoKey(videoKey).build();
    }

    @Test
    void deletesOldVideoWhenChanged() {
        lesson.setVideoKey(OLD_URL);
        stubSave();

        service.updateLesson(request(NEW_URL), 1L);

        assertEquals(NEW_URL, lesson.getVideoKey());
        verify(fileService).deleteByUrl(OLD_URL);
    }

    @Test
    void keepsVideoWhenSameUrlIsSent() {
        lesson.setVideoKey(OLD_URL);
        stubSave();

        service.updateLesson(request(OLD_URL), 1L);

        verifyNoInteractions(fileService);
    }

    @Test
    void rejectsUserWhoDoesNotOwnCourse() {
        lesson.setVideoKey(OLD_URL);

        AppException exception = assertThrows(AppException.class,
                () -> service.updateLesson(request(NEW_URL), 99L));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
        assertEquals(OLD_URL, lesson.getVideoKey());
        verify(lessonRepository, never()).save(any());
        verifyNoInteractions(fileService);
    }

    private void stubSave() {
        when(lessonRepository.save(any(Lesson.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }
}
