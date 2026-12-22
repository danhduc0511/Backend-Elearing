package vn.elearning.backend_elearing.course.service.impl;

import static org.mockito.ArgumentMatchers.eq;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.EnrollCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.EnrollmentResponse;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EnrollServiceImplTest {
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CourseRepository courseRepository;
    @Mock
    private NotificationPublisher notificationPublisher;
    @InjectMocks
    private EnrollServiceImpl service;

    private final User user = User.builder().id(7L).email("student@example.com").build();
    private final Course course = Course.builder().id(3L).title("Java")
            .slug("java-basic").thumbnailUrl("https://cdn.example.com/java.png")
            .courseStaus(CourseStaus.PUBLISHED).price(new BigDecimal("199000.00")).build();
    private final EnrollCourseRequest request = new EnrollCourseRequest(3L);

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "0"})
    void createsActiveEnrollmentForFreeCourse(String price) {
        course.setPrice(new BigDecimal(price));
        givenUserAndCourse();
        Instant enrolledAt = Instant.parse("2026-11-13T08:00:00Z");
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> {
            Enrollment enrollment = invocation.getArgument(0);
            assertSame(user, enrollment.getUserId());
            assertSame(course, enrollment.getCourseId());
            assertEquals(new BigDecimal(price), enrollment.getPricePaid());
            assertEquals(EnrollmentStatus.ACTIVE, enrollment.getStatus());
            enrollment.setId(11L);
            enrollment.setCreatedAt(enrolledAt);
            return enrollment;
        });

        EnrollmentResponse response = service.enrollCourse(7L, request);

        assertEquals(11L, response.id());
        assertEquals(new BigDecimal(price), response.pricePaid());
        assertEquals(enrolledAt, response.enrolledAt());
        assertEquals("java-basic", response.courseSlug());
        assertEquals("https://cdn.example.com/java.png", response.thumbnailUrl());
        verify(enrollmentRepository).existsByUserIdAndCourseId(7L, 3L);
        verify(enrollmentRepository).save(any(Enrollment.class));
    }

    @Test
    void rejectsMissingUserBeforeAccessingCourse() {
        when(userRepository.findById(7L)).thenReturn(Optional.empty());

        assertError(ErrorCode.USER_NOT_FOUND);

        verifyNoInteractions(courseRepository, enrollmentRepository);
    }

    @Test
    void rejectsMissingCourseWithoutCreatingEnrollment() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(courseRepository.findById(3L)).thenReturn(Optional.empty());

        assertError(ErrorCode.COURSE_NOT_FOUND);

        verifyNoInteractions(enrollmentRepository);
    }

    @ParameterizedTest
    @EnumSource(value = CourseStaus.class, names = {"DRAFT", "PENDING", "UNPUBLISHED"})
    void rejectsCoursesThatAreNotPublished(CourseStaus status) {
        course.setCourseStaus(status);
        givenUserAndCourse();

        assertError(ErrorCode.COURSE_NOT_PUBLISHED);

        verifyNoInteractions(enrollmentRepository);
    }

    @Test
    void rejectsDuplicateEnrollmentWithoutSaving() {
        givenUserAndCourse();
        when(enrollmentRepository.existsByUserIdAndCourseId(7L, 3L)).thenReturn(true);

        assertError(ErrorCode.ALREADY_ENROLLED);

        verify(enrollmentRepository, never()).save(any(Enrollment.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"199000.00", "0.01"})
    void rejectsPaidCourseWithoutPayment(String price) {
        course.setPrice(new BigDecimal(price));
        givenUserAndCourse();

        assertError(ErrorCode.PAYMENT_REQUIRED);

        verify(enrollmentRepository, never()).save(any(Enrollment.class));
        verifyNoInteractions(notificationPublisher);
    }

    @Test
    void enrollPaidCreatesActiveEnrollmentWithAmountPaid() {
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Enrollment enrollment = service.enrollPaid(user, course, new BigDecimal("199000"));

        assertSame(user, enrollment.getUserId());
        assertSame(course, enrollment.getCourseId());
        assertEquals(0, new BigDecimal("199000.00").compareTo(enrollment.getPricePaid()));
        assertEquals(EnrollmentStatus.ACTIVE, enrollment.getStatus());
        verify(notificationPublisher).publish(eq(vn.elearning.backend_elearing.notification.enums.NotificationType.COURSE_ENROLLED), eq(7L), any());
    }

    private void givenUserAndCourse() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
    }

    private void assertError(ErrorCode expected) {
        AppException exception = assertThrows(AppException.class, () -> service.enrollCourse(7L, request));
        assertEquals(expected, exception.getErrorCode());
    }

    // ---------- thông báo ----------

    @Test
    void notifiesStudentAndTeacherAfterEnroll() {
        User teacher = User.builder().id(20L).fullName("Giang Vien").build();
        course.setTeacher(teacher);
        user.setFullName("Hoc Vien");
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.enrollPaid(user, course, new BigDecimal("199000"));

        java.util.Map<String, String> params = java.util.Map.of(
                "courseId", "3", "courseSlug", "java-basic", "courseTitle", "Java",
                "instructorName", "Giang Vien", "price", "199000.00", "studentName", "Hoc Vien");
        verify(notificationPublisher).publish(vn.elearning.backend_elearing.notification.enums.NotificationType.COURSE_ENROLLED, 7L, params);
        verify(notificationPublisher).publish(vn.elearning.backend_elearing.notification.enums.NotificationType.NEW_STUDENT, 20L, params);
    }

    @Test
    void teacherEnrollingOwnCourseGetsNoNewStudentNotice() {
        course.setTeacher(user);
        course.setPrice(BigDecimal.ZERO);
        givenUserAndCourse();
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.enrollCourse(7L, request);

        verify(notificationPublisher).publish(eq(vn.elearning.backend_elearing.notification.enums.NotificationType.COURSE_ENROLLED), eq(7L), any());
        verify(notificationPublisher, never()).publish(eq(vn.elearning.backend_elearing.notification.enums.NotificationType.NEW_STUDENT), any(), any());
    }

    @Test
    void failedEnrollDoesNotNotify() {
        course.setCourseStaus(CourseStaus.DRAFT);
        givenUserAndCourse();

        assertThrows(AppException.class, () -> service.enrollCourse(7L, request));

        verifyNoInteractions(notificationPublisher);
    }
}
