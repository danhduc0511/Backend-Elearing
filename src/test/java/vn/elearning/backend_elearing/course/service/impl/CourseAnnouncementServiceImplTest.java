package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateAnnouncementRequest;
import vn.elearning.backend_elearing.course.dto.response.AnnouncementResponse;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseAnnouncement;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CourseAnnouncementRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.user.entity.User;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CourseAnnouncementServiceImplTest {

    private static final long TEACHER_ID = 5L;
    private static final long COURSE_ID = 10L;

    private CourseRepository courseRepository;
    private EnrollmentRepository enrollmentRepository;
    private CourseAnnouncementRepository announcementRepository;
    private NotificationPublisher publisher;
    private CourseAnnouncementServiceImpl service;
    private Course course;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        announcementRepository = mock(CourseAnnouncementRepository.class);
        publisher = mock(NotificationPublisher.class);
        service = new CourseAnnouncementServiceImpl(courseRepository, enrollmentRepository, announcementRepository, publisher);

        User teacher = new User();
        teacher.setId(TEACHER_ID);
        teacher.setFullName("Giang Vien A");
        course = Course.builder().id(COURSE_ID).title("Java").slug("java").teacher(teacher).build();
        when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
        when(announcementRepository.save(any(CourseAnnouncement.class))).thenAnswer(inv -> {
            CourseAnnouncement a = inv.getArgument(0);
            a.setId(99L);
            return a;
        });
    }

    private final CreateAnnouncementRequest request = new CreateAnnouncementRequest("  Lịch thi  ", " Thi thứ Bảy.\nMang laptop. ");

    @Test
    void send_savesAndPublishesOneEventPerActiveStudent() {
        when(enrollmentRepository.findUserIdsByCourseAndStatus(COURSE_ID, EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(21L, 22L, 23L));

        AnnouncementResponse res = service.send(COURSE_ID, TEACHER_ID, request);

        assertThat(res.id()).isEqualTo(99L);
        assertThat(res.recipientCount()).isEqualTo(3);
        assertThat(res.title()).isEqualTo("Lịch thi");
        assertThat(res.content()).isEqualTo("Thi thứ Bảy.\nMang laptop.");
        assertThat(res.courseTitle()).isEqualTo("Java");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<Long> recipients = ArgumentCaptor.forClass(Long.class);
        verify(publisher, times(3)).publish(eq(NotificationType.COURSE_ANNOUNCEMENT), recipients.capture(), params.capture());
        assertThat(recipients.getAllValues()).containsExactly(21L, 22L, 23L);
        assertThat(params.getValue())
                .containsEntry("courseId", "10")
                .containsEntry("courseTitle", "Java")
                .containsEntry("instructorName", "Giang Vien A")
                .containsEntry("title", "Lịch thi")
                .containsEntry("content", "Thi thứ Bảy.\nMang laptop.");
    }

    @Test
    void send_noActiveStudent_throws409AndSavesNothing() {
        when(enrollmentRepository.findUserIdsByCourseAndStatus(COURSE_ID, EnrollmentStatus.ACTIVE)).thenReturn(List.of());

        assertThatThrownBy(() -> service.send(COURSE_ID, TEACHER_ID, request))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.ANNOUNCEMENT_NO_RECIPIENTS);
        verify(announcementRepository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void send_notOwner_throwsForbidden() {
        assertThatThrownBy(() -> service.send(COURSE_ID, 77L, request))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
        verifyNoInteractions(enrollmentRepository, publisher);
    }

    @Test
    void send_courseMissing_throwsNotFound() {
        when(courseRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.send(404L, TEACHER_ID, request))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COURSE_NOT_FOUND);
    }

    @Test
    void getSent_mapsPageAndRejectsBadSize() {
        CourseAnnouncement a = CourseAnnouncement.builder().id(1L).course(course).teacherId(TEACHER_ID)
                .title("T").content("C").recipientCount(3).build();
        Page<CourseAnnouncement> page = new PageImpl<>(List.of(a), Pageable.ofSize(10), 1);
        when(announcementRepository.findSent(eq(TEACHER_ID), eq(COURSE_ID), any(Pageable.class))).thenReturn(page);

        PageResponse<AnnouncementResponse> res = service.getSent(TEACHER_ID, COURSE_ID, 1, 10);

        assertThat(res.content()).extracting(AnnouncementResponse::courseId).containsExactly(COURSE_ID);
        assertThat(res.totalElements()).isEqualTo(1);
        assertThatThrownBy(() -> service.getSent(TEACHER_ID, null, 1, 51))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }
}
