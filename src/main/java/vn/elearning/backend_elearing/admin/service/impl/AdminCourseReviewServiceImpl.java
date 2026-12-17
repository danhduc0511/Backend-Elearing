package vn.elearning.backend_elearing.admin.service.impl;

import vn.elearning.backend_elearing.config.CacheNames;
import org.springframework.cache.annotation.CacheEvict;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.admin.dto.response.AdminCourseApprovalResponse;
import vn.elearning.backend_elearing.admin.service.AdminCourseReviewService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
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
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminCourseReviewServiceImpl implements AdminCourseReviewService {

    private static final int MAX_PAGE_SIZE = 100;

    private final CourseRepository courseRepository;
    private final CourseReviewRepository courseReviewRepository;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final NotificationPublisher notificationPublisher;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminCourseApprovalResponse> getApprovals(CourseStaus status, int page, int size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        CourseStaus filter = status != null ? status : CourseStaus.PENDING;

        // 1. Khóa theo trạng thái, nạp sẵn giảng viên + danh mục; id làm khóa phụ cho thứ tự ổn định
        PageRequest pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")));
        Page<Course> courses = courseRepository.findWithTeacherByCourseStaus(filter, pageable);
        List<Long> ids = courses.getContent().stream().map(Course::getId).toList();

        // 2. Số bài học + lần gửi duyệt gần nhất cho cả trang (mỗi loại 1 query)
        Map<Long, Long> lessonCounts = ids.isEmpty() ? Map.of()
                : toMap(lessonRepository.countGroupByCourseIds(ids));
        Map<Long, Instant> submittedAts = ids.isEmpty() ? Map.of()
                : toMap(courseReviewRepository.findLatestAtGroupByCourseIds(ids, ReviewAction.SUBMIT));

        List<AdminCourseApprovalResponse> content = courses.getContent().stream()
                .map(course -> new AdminCourseApprovalResponse(
                        course.getId(),
                        course.getTitle(),
                        course.getSlug(),
                        course.getThumbnailUrl(),
                        course.getPrice(),
                        course.getCourseLevel(),
                        course.getCourseStaus(),
                        course.getCategory().getTitle(),
                        course.getTeacher().getId(),
                        course.getTeacher().getFullName(),
                        course.getTeacher().getEmail(),
                        lessonCounts.getOrDefault(course.getId(), 0L),
                        submittedAts.get(course.getId()),
                        course.getUpdatedAt()))
                .toList();
        return PageResponse.from(courses, content);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL}, allEntries = true)
    public CourseReviewResponse approve(Long adminId, Long courseId) {
        return decide(adminId, courseId, CourseStaus.PUBLISHED, ReviewAction.APPROVE, null);
    }

    @Override
    @Transactional
    public CourseReviewResponse reject(Long adminId, Long courseId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        return decide(adminId, courseId, CourseStaus.DRAFT, ReviewAction.REJECT, reason.strip());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CourseReviewResponse> getReviews(Long courseId) {
        if (!courseRepository.existsById(courseId)) {
            throw new AppException(ErrorCode.COURSE_NOT_FOUND);
        }
        return courseReviewRepository.findByCourse_IdOrderByCreatedAtDescIdDesc(courseId).stream()
                .map(CourseReviewResponse::from)
                .toList();
    }

    // Chỉ xử lý khóa đang PENDING; khóa dòng để hai admin không duyệt/từ chối trùng
    private CourseReviewResponse decide(Long adminId, Long courseId, CourseStaus target,
                                        ReviewAction action, String reason) {
        Course course = courseRepository.findForUpdateById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        if (course.getCourseStaus() != CourseStaus.PENDING) {
            throw new AppException(ErrorCode.ADMIN_COURSE_NOT_PENDING);
        }
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        course.setCourseStaus(target);
        courseRepository.save(course);

        CourseReview review = courseReviewRepository.save(CourseReview.builder()
                .course(course)
                .actor(admin)
                .action(action)
                .reason(reason)
                .build());
        auditLogService.record(admin,
                action == ReviewAction.APPROVE ? AuditAction.COURSE_APPROVED : AuditAction.COURSE_REJECTED,
                AuditTargetType.COURSE, courseId,
                reason == null ? course.getTitle() : course.getTitle() + " | Lý do: " + reason);

        // Báo giảng viên (gửi sau khi commit)
        Map<String, String> params = new HashMap<>();
        params.put(NotificationParams.COURSE_ID, String.valueOf(course.getId()));
        params.put(NotificationParams.COURSE_SLUG, course.getSlug());
        params.put(NotificationParams.COURSE_TITLE, course.getTitle());
        if (reason != null) {
            params.put(NotificationParams.REASON, reason);
        }
        notificationPublisher.publish(
                action == ReviewAction.APPROVE ? NotificationType.COURSE_APPROVED : NotificationType.COURSE_REJECTED,
                course.getTeacher().getId(), params);
        return CourseReviewResponse.from(review);
    }

    @SuppressWarnings("unchecked")
    private static <V> Map<Long, V> toMap(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(row -> (Long) row[0], row -> (V) row[1]));
    }
}
