package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.course.dto.request.CreateLessonRequest;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.enums.LessonType;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.user.entity.User;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LessonServiceImplCreateNotifyTest {
    private static final long TEACHER_ID = 5L;
    private static final long COURSE_ID = 13L;

    @Mock private LessonRepository lessonRepository;
    @Mock private ChapterRepository chapterRepository;
    @Mock private FileService fileService;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private NotificationPublisher publisher;
    @InjectMocks private LessonServiceImpl service;

    private Course course;
    private final CreateLessonRequest request = new CreateLessonRequest(
            "Chỉ mục & tối ưu", null, null, LessonType.DOCUMENT, null, false, "# Index", 11L);

    @BeforeEach
    void setUp() {
        User teacher = new User();
        teacher.setId(TEACHER_ID);
        course = Course.builder().id(COURSE_ID).title("SQL").teacher(teacher)
                .courseStaus(CourseStaus.PUBLISHED).build();
        Chapter chapter = Chapter.builder().id(11L).course(course).build();
        when(chapterRepository.findById(11L)).thenReturn(Optional.of(chapter));
        when(lessonRepository.save(any(Lesson.class))).thenAnswer(inv -> {
            Lesson l = inv.getArgument(0);
            l.setId(77L);
            return l;
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void publishedCourse_notifiesEachActiveStudent() {
        when(enrollmentRepository.findUserIdsByCourseAndStatus(COURSE_ID, EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(21L, 22L));

        service.createLesson(request, TEACHER_ID);

        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.forClass(Map.class);
        verify(publisher, times(2)).publish(eq(NotificationType.LESSON_ADDED), anyLong(), params.capture());
        verify(publisher).publish(eq(NotificationType.LESSON_ADDED), eq(21L), any());
        verify(publisher).publish(eq(NotificationType.LESSON_ADDED), eq(22L), any());
        assertThat(params.getValue()).containsEntry("courseId", "13").containsEntry("courseTitle", "SQL")
                .containsEntry("lessonId", "77").containsEntry("lessonName", "Chỉ mục & tối ưu");
    }

    @Test
    void draftCourse_savesWithoutNotifying() {
        course.setCourseStaus(CourseStaus.DRAFT);

        service.createLesson(request, TEACHER_ID);

        verify(lessonRepository).save(any(Lesson.class));
        verifyNoInteractions(enrollmentRepository, publisher);
    }

    @Test
    void noActiveStudents_savesWithoutNotifying() {
        when(enrollmentRepository.findUserIdsByCourseAndStatus(COURSE_ID, EnrollmentStatus.ACTIVE)).thenReturn(List.of());

        service.createLesson(request, TEACHER_ID);

        verify(lessonRepository).save(any(Lesson.class));
        verifyNoInteractions(publisher);
    }

    @Test
    void notOwner_forbiddenAndNothingSaved() {
        assertThatThrownBy(() -> service.createLesson(request, 99L))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FORBIDDEN);
        verify(lessonRepository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void missingChapter_notFound() {
        when(chapterRepository.findById(11L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createLesson(request, TEACHER_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.CHAPTER_NOT_FOUND);
        verifyNoInteractions(publisher);
    }
}
