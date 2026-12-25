package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.CreateAnnouncementRequest;
import vn.elearning.backend_elearing.course.dto.response.AnnouncementResponse;
import vn.elearning.backend_elearing.course.dto.response.StudyReminderResponse;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseAnnouncement;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CourseAnnouncementRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.service.CourseAnnouncementService;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CourseAnnouncementServiceImpl implements CourseAnnouncementService {

    static final int MAX_PAGE_SIZE = 50;
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CourseAnnouncementRepository announcementRepository;
    private final NotificationPublisher notificationPublisher;
    private final Clock clock;

    @Override
    @Transactional
    public AnnouncementResponse send(Long courseId, Long teacherId, CreateAnnouncementRequest request) {
        Course course = findOwnedCourse(courseId, teacherId);
        List<Long> studentIds = enrollmentRepository.findUserIdsByCourseAndStatus(courseId, EnrollmentStatus.ACTIVE);
        if (studentIds.isEmpty()) {
            throw new AppException(ErrorCode.ANNOUNCEMENT_NO_RECIPIENTS);
        }

        CourseAnnouncement announcement = announcementRepository.save(CourseAnnouncement.builder()
                .course(course)
                .teacherId(teacherId)
                .title(request.title().strip())
                .content(request.content().strip())
                .recipientCount(studentIds.size())
                .build());

        // Mỗi học viên một sự kiện; chỉ đẩy lên RabbitMQ sau khi transaction commit
        Map<String, String> params = new HashMap<>();
        params.put(NotificationParams.COURSE_ID, String.valueOf(course.getId()));
        params.put(NotificationParams.COURSE_SLUG, course.getSlug());
        params.put(NotificationParams.COURSE_TITLE, course.getTitle());
        params.put(NotificationParams.INSTRUCTOR_NAME, course.getTeacher().getFullName());
        params.put(NotificationParams.TITLE, announcement.getTitle());
        params.put(NotificationParams.CONTENT, announcement.getContent());
        studentIds.forEach(studentId ->
                notificationPublisher.publish(NotificationType.COURSE_ANNOUNCEMENT, studentId, params));

        return AnnouncementResponse.from(announcement);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AnnouncementResponse> getSent(Long teacherId, Long courseId, int page, int size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        PageRequest pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.from(announcementRepository.findSent(teacherId, courseId, pageable)
                .map(AnnouncementResponse::from));
    }

    @Override
    @Transactional
    public StudyReminderResponse remind(Long courseId, Long teacherId, Long studentId) {
        // 1. Khóa của mình, học viên đang học
        Course course = findOwnedCourse(courseId, teacherId);
        Enrollment enrollment = enrollmentRepository.findByUserIdAndCourseId(studentId, courseId)
                .filter(e -> e.getStatus() == EnrollmentStatus.ACTIVE)
                .orElseThrow(() -> new AppException(ErrorCode.REMINDER_NOT_LEARNING));

        // 2. Mỗi ngày (giờ Việt Nam) chỉ nhắc một lần
        Instant now = clock.instant();
        Instant startOfDay = LocalDate.ofInstant(now, ZONE).atStartOfDay(ZONE).toInstant();
        if (enrollmentRepository.markReminded(enrollment.getId(), now, startOfDay) == 0) {
            throw new AppException(ErrorCode.REMINDER_ALREADY_SENT);
        }

        // 3. Báo chuông sau khi commit
        Map<String, String> params = new HashMap<>();
        params.put(NotificationParams.COURSE_ID, String.valueOf(course.getId()));
        params.put(NotificationParams.COURSE_TITLE, course.getTitle());
        params.put(NotificationParams.INSTRUCTOR_NAME, course.getTeacher().getFullName());
        notificationPublisher.publish(NotificationType.STUDY_REMINDER, studentId, params);
        return new StudyReminderResponse(studentId, now);
    }

    // Khóa phải tồn tại và thuộc giảng viên đang đăng nhập
    private Course findOwnedCourse(Long courseId, Long teacherId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        if (course.getTeacher() == null || !course.getTeacher().getId().equals(teacherId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        return course;
    }
}
