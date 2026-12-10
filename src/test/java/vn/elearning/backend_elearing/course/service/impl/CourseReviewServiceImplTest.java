package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.response.CourseReviewResponse;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseReview;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.ReviewAction;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.CourseReviewRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.entity.User;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CourseReviewServiceImplTest {

    private static final long TEACHER_ID = 5L;
    private static final long COURSE_ID = 10L;

    private CourseRepository courseRepository;
    private CourseReviewRepository reviewRepository;
    private LessonRepository lessonRepository;
    private CourseReviewServiceImpl service;
    private User teacher;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        reviewRepository = mock(CourseReviewRepository.class);
        lessonRepository = mock(LessonRepository.class);
        service = new CourseReviewServiceImpl(courseRepository, reviewRepository, lessonRepository);
        teacher = new User();
        teacher.setId(TEACHER_ID);
        teacher.setFullName("Giang Vien A");
        when(reviewRepository.save(any(CourseReview.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Course course(CourseStaus status) {
        Course course = Course.builder().id(COURSE_ID).title("Java").courseStaus(status).teacher(teacher).build();
        when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
        return course;
    }

    @ParameterizedTest
    @EnumSource(value = CourseStaus.class, names = {"DRAFT", "UNPUBLISHED"})
    void submit_movesToPendingAndRecordsSubmit(CourseStaus from) {
        Course course = course(from);
        when(lessonRepository.countByChapter_Course_Id(COURSE_ID)).thenReturn(3L);

        CourseReviewResponse response = service.submitForReview(COURSE_ID, TEACHER_ID);

        assertThat(course.getCourseStaus()).isEqualTo(CourseStaus.PENDING);
        verify(courseRepository).save(course);
        ArgumentCaptor<CourseReview> saved = ArgumentCaptor.forClass(CourseReview.class);
        verify(reviewRepository).save(saved.capture());
        assertThat(saved.getValue().getAction()).isEqualTo(ReviewAction.SUBMIT);
        assertThat(saved.getValue().getActor()).isSameAs(teacher);
        assertThat(saved.getValue().getReason()).isNull();
        assertThat(response.courseId()).isEqualTo(COURSE_ID);
        assertThat(response.courseStatus()).isEqualTo(CourseStaus.PENDING);
        assertThat(response.action()).isEqualTo(ReviewAction.SUBMIT);
        assertThat(response.actorId()).isEqualTo(TEACHER_ID);
        assertThat(response.actorName()).isEqualTo("Giang Vien A");
    }

    @ParameterizedTest
    @EnumSource(value = CourseStaus.class, names = {"PENDING", "PUBLISHED"})
    void submit_rejectsWrongStatus(CourseStaus from) {
        Course course = course(from);

        assertThatThrownBy(() -> service.submitForReview(COURSE_ID, TEACHER_ID))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COURSE_REVIEW_INVALID_STATUS);
        assertThat(course.getCourseStaus()).isEqualTo(from);
        verifyNoWrites();
    }

    @Test
    void submit_rejectsCourseWithoutLessons() {
        Course course = course(CourseStaus.DRAFT);
        when(lessonRepository.countByChapter_Course_Id(COURSE_ID)).thenReturn(0L);

        assertThatThrownBy(() -> service.submitForReview(COURSE_ID, TEACHER_ID))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COURSE_REVIEW_NO_LESSON);
        assertThat(course.getCourseStaus()).isEqualTo(CourseStaus.DRAFT);
        verifyNoWrites();
    }

    @Test
    void submit_forbidsOtherTeacher() {
        course(CourseStaus.DRAFT);

        assertThatThrownBy(() -> service.submitForReview(COURSE_ID, 777L))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
        verifyNoWrites();
    }

    @Test
    void submit_courseNotFound() {
        when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submitForReview(COURSE_ID, TEACHER_ID))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COURSE_NOT_FOUND);
        verifyNoWrites();
    }

    @Test
    void latest_returnsMostRecentStep() {
        Course course = course(CourseStaus.DRAFT);
        User admin = new User();
        admin.setId(1L);
        admin.setFullName("Quan Tri");
        CourseReview reject = CourseReview.builder().id(3L).course(course).actor(admin)
                .action(ReviewAction.REJECT).reason("Thiếu mô tả").createdAt(Instant.parse("2026-12-09T03:00:00Z")).build();
        when(reviewRepository.findFirstByCourse_IdOrderByCreatedAtDescIdDesc(COURSE_ID)).thenReturn(Optional.of(reject));

        CourseReviewResponse response = service.getLatestReview(COURSE_ID, TEACHER_ID);

        assertThat(response.id()).isEqualTo(3L);
        assertThat(response.action()).isEqualTo(ReviewAction.REJECT);
        assertThat(response.reason()).isEqualTo("Thiếu mô tả");
        assertThat(response.courseStatus()).isEqualTo(CourseStaus.DRAFT);
        assertThat(response.actorName()).isEqualTo("Quan Tri");
        assertThat(response.createdAt()).isEqualTo(Instant.parse("2026-12-09T03:00:00Z"));
    }

    @Test
    void latest_returnsNullWhenNeverSubmitted() {
        course(CourseStaus.DRAFT);
        when(reviewRepository.findFirstByCourse_IdOrderByCreatedAtDescIdDesc(COURSE_ID)).thenReturn(Optional.empty());

        assertThat(service.getLatestReview(COURSE_ID, TEACHER_ID)).isNull();
    }

    @Test
    void latest_forbidsOtherTeacher() {
        course(CourseStaus.PENDING);

        assertThatThrownBy(() -> service.getLatestReview(COURSE_ID, 777L))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(reviewRepository, never()).findFirstByCourse_IdOrderByCreatedAtDescIdDesc(any());
    }

    private void verifyNoWrites() {
        verify(courseRepository, never()).save(any());
        verify(reviewRepository, never()).save(any());
    }
}
