package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.EnrollCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.EnrollmentResponse;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.service.EnrollService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Service
@RequiredArgsConstructor
public class EnrollServiceImpl implements EnrollService {
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final NotificationPublisher notificationPublisher;

    @Override
    @Transactional
    public EnrollmentResponse enrollCourse(Long userId, EnrollCourseRequest request) {
        //1.Kiểm tra thông tin người dùng
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        //2.Kiểm tra thông tin khóa học
        Course course = courseRepository.findById(request.courseId())
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));

        //3.Khóa học phải ở trạng thái PUBLISH mới được đăng ký
        if (course.getCourseStaus() != CourseStaus.PUBLISHED) {
            throw new AppException(ErrorCode.COURSE_NOT_PUBLISHED);
        }

        //4.Kiểm tra đã mua khóa này chưa
        if (enrollmentRepository.existsByUserIdAndCourseId(userId, course.getId())) {
            throw new AppException(ErrorCode.ALREADY_ENROLLED);
        }

        //5.Khóa có phí phải đi qua đơn thanh toán (POST /payments/orders)
        if (course.getPrice() != null && course.getPrice().compareTo(BigDecimal.ZERO) > 0) {
            throw new AppException(ErrorCode.PAYMENT_REQUIRED);
        }

        //6.Tạo enrollment, báo học viên và giảng viên (gửi sau khi commit)
        Enrollment savedEnrollment = createEnrollment(user, course, course.getPrice());

        //7.Chuyển sang DTO
        return toEnrollmentResponse(savedEnrollment);
    }

    @Override
    @Transactional
    public Enrollment enrollPaid(User student, Course course, BigDecimal pricePaid) {
        return createEnrollment(student, course, pricePaid);
    }

    private Enrollment createEnrollment(User user, Course course, BigDecimal pricePaid) {
        Enrollment enrollment = Enrollment.builder()
                .userId(user)
                .courseId(course)
                .pricePaid(pricePaid)
                .status(EnrollmentStatus.ACTIVE)
                .build();
        Enrollment savedEnrollment = enrollmentRepository.save(enrollment);
        notifyEnrolled(user, course);
        return savedEnrollment;
    }

    private void notifyEnrolled(User student, Course course) {
        User teacher = course.getTeacher();
        Map<String, String> params = new HashMap<>();
        params.put(NotificationParams.COURSE_ID, String.valueOf(course.getId()));
        params.put(NotificationParams.COURSE_SLUG, course.getSlug());
        params.put(NotificationParams.COURSE_TITLE, course.getTitle());
        params.put(NotificationParams.INSTRUCTOR_NAME, teacher == null ? null : teacher.getFullName());
        params.put(NotificationParams.PRICE, course.getPrice() == null ? null : course.getPrice().toPlainString());
        params.put(NotificationParams.STUDENT_NAME, student.getFullName());
        notificationPublisher.publish(NotificationType.COURSE_ENROLLED, student.getId(), params);
        if (teacher != null && !teacher.getId().equals(student.getId())) {
            notificationPublisher.publish(NotificationType.NEW_STUDENT, teacher.getId(), params);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnrollmentResponse> getMyEnrollments(Long userId) {
        List<Enrollment> enrollments = enrollmentRepository.findAllByUserId_IdOrderByCreatedAtDesc(userId);
        return enrollments.stream()
                .map(this::toEnrollmentResponse)
                .toList();
    }

    private EnrollmentResponse toEnrollmentResponse(Enrollment enrollment) {
        return EnrollmentResponse.builder()
                .id(enrollment.getId())
                .userId(enrollment.getUserId().getId())
                .userEmail(enrollment.getUserId().getEmail())
                .courseId(enrollment.getCourseId().getId())
                .courseTitle(enrollment.getCourseId().getTitle())
                .courseSlug(enrollment.getCourseId().getSlug())
                .thumbnailUrl(enrollment.getCourseId().getThumbnailUrl())
                .pricePaid(enrollment.getPricePaid())
                .status(enrollment.getStatus())
                .enrolledAt(enrollment.getCreatedAt())
                .build();
    }
}
