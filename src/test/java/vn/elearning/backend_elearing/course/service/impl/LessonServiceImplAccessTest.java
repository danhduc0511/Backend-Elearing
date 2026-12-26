package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.course.dto.response.LessonDetailResponse;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.enums.LessonType;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LessonServiceImplAccessTest {
    private static final long TEACHER_ID = 5L;
    private static final long STUDENT_ID = 21L;
    private static final long ADMIN_ID = 1L;
    private static final long COURSE_ID = 13L;
    private static final String VIDEO = "https://res.cloudinary.com/demo/video/upload/v1/elearing/videos/a.mp4";

    private static final String CONTENT = "# Nội dung";

    @Mock private LessonRepository lessonRepository;
    @Mock private ChapterRepository chapterRepository;
    @Mock private FileService fileService;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private NotificationPublisher publisher;
    @Mock private UserRepository userRepository;
    @InjectMocks private LessonServiceImpl service;

    private Lesson paid;
    private Lesson free;

    @BeforeEach
    void setUp() {
        Course course = Course.builder().id(COURSE_ID).teacher(User.builder().id(TEACHER_ID).build()).build();
        Chapter chapter = Chapter.builder().id(11L).course(course).build();
        paid = lesson(77L, chapter, false);
        free = lesson(78L, chapter, true);
        when(lessonRepository.findWithCourseById(77L)).thenReturn(Optional.of(paid));
        when(lessonRepository.findWithCourseById(78L)).thenReturn(Optional.of(free));
        when(lessonRepository.findByChapterId(11L)).thenReturn(List.of(paid, free));
        when(userRepository.findById(STUDENT_ID))
                .thenReturn(Optional.of(User.builder().id(STUDENT_ID).role(UserRole.STUDENT).build()));
        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(User.builder().id(ADMIN_ID).role(UserRole.ADMIN).build()));
    }

    @Test
    void hidesPaidVideoFromUserWithoutEnrollment() {
        assertHidden(service.getLessonById(77L, STUDENT_ID));
    }

    @Test
    void hidesPaidVideoWhenEnrollmentIsCancelled() {
        enroll(EnrollmentStatus.CANCELLED);
        assertHidden(service.getLessonById(77L, STUDENT_ID));
    }

    @ParameterizedTest
    @EnumSource(value = EnrollmentStatus.class, names = {"ACTIVE", "COMPLETED"})
    void showsPaidVideoToEnrolledStudent(EnrollmentStatus status) {
        enroll(status);
        assertVisible(service.getLessonById(77L, STUDENT_ID));
    }

    @Test
    void showsPaidVideoToOwnerAndAdmin() {
        assertVisible(service.getLessonById(77L, TEACHER_ID));
        assertVisible(service.getLessonById(77L, ADMIN_ID));
    }

    @Test
    void showsFreePreviewToEveryone() {
        assertVisible(service.getLessonById(78L, STUDENT_ID));
    }

    @Test
    void chapterListHidesOnlyPaidVideos() {
        List<LessonDetailResponse> lessons = service.getAllLessonByChapterId(11L, STUDENT_ID);

        assertHidden(lessons.get(0));
        assertVisible(lessons.get(1));
    }

    @Test
    void rejectsDeleteByUserWhoDoesNotManageCourse() {
        enroll(EnrollmentStatus.ACTIVE);

        assertThatThrownBy(() -> service.deleteLesson(77L, STUDENT_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FORBIDDEN);
        verify(lessonRepository, never()).delete(any(Lesson.class));
    }

    @Test
    void ownerAndAdminCanDelete() {
        service.deleteLesson(77L, TEACHER_ID);
        service.deleteLesson(78L, ADMIN_ID);

        verify(lessonRepository).delete(paid);
        verify(lessonRepository).delete(free);
    }

    @Test
    void getViewableLesson_followsContentAccess() {
        assertThat(service.getViewableLesson(78L, STUDENT_ID)).isSameAs(free);
        assertThat(service.getViewableLesson(77L, TEACHER_ID)).isSameAs(paid);
        assertThatThrownBy(() -> service.getViewableLesson(77L, STUDENT_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> service.getViewableLesson(999L, STUDENT_ID))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.LESSON_NOT_FOUND);

        enroll(EnrollmentStatus.ACTIVE);
        assertThat(service.getViewableLesson(77L, STUDENT_ID)).isSameAs(paid);
    }

    private void enroll(EnrollmentStatus status) {
        when(enrollmentRepository.findByUserIdAndCourseId(STUDENT_ID, COURSE_ID))
                .thenReturn(Optional.of(Enrollment.builder().status(status).build()));
    }

    private static Lesson lesson(Long id, Chapter chapter, boolean isFree) {
        return Lesson.builder().id(id).lessonName("Bài " + id).lessonType(LessonType.VIDEO)
                .videoKey(VIDEO).markdownContent(CONTENT).isFree(isFree).chapter(chapter).build();
    }

    private static void assertHidden(LessonDetailResponse response) {
        assertThat(response.videoKey()).isNull();
        assertThat(response.markdownContent()).isNull();
        assertThat(response.canAccess()).isFalse();
    }

    private static void assertVisible(LessonDetailResponse response) {
        assertThat(response.videoKey()).isEqualTo(VIDEO);
        assertThat(response.markdownContent()).isEqualTo(CONTENT);
        assertThat(response.canAccess()).isTrue();
    }
}
