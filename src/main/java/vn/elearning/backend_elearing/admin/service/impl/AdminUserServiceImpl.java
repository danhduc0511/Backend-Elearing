package vn.elearning.backend_elearing.admin.service.impl;

import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.admin.dto.response.AdminUserResponse;
import vn.elearning.backend_elearing.admin.service.AdminUserService;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.security.UserAccessChecker;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;
    private final TokenRepository tokenRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CourseRepository courseRepository;
    private final UserAccessChecker userAccessChecker;
    private final AuditLogService auditLogService;
    private final NotificationPublisher notificationPublisher;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> getUsers(String keyword, UserRole role, UserStatus status,
                                                    int page, int size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        // 1. Lọc theo từ khóa / vai trò / trạng thái; mới tạo trước, id làm khóa phụ cho thứ tự ổn định
        Specification<User> spec = Specification.allOf(Stream.of(
                        keywordLike(keyword), roleEquals(role), statusEquals(status))
                .filter(Objects::nonNull)
                .toList());
        PageRequest pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<User> users = userRepository.findAll(spec, pageable);

        // 2. Đếm số khóa cho cả trang bằng 2 truy vấn gộp (tránh N+1)
        Map<Long, Long> enrolledCounts = countBy(idsWithRole(users.getContent(), UserRole.STUDENT),
                enrollmentRepository::countActiveGroupByUserIds);
        Map<Long, Long> taughtCounts = countBy(idsWithRole(users.getContent(), UserRole.TEACHER),
                courseRepository::countGroupByTeacherIds);

        List<AdminUserResponse> content = users.getContent().stream()
                .map(user -> toResponse(user, switch (user.getRole()) {
                    case STUDENT -> enrolledCounts.getOrDefault(user.getId(), 0L);
                    case TEACHER -> taughtCounts.getOrDefault(user.getId(), 0L);
                    case ADMIN -> 0L;
                }))
                .toList();
        return PageResponse.from(users, content);
    }

    @Override
    @Transactional
    public AdminUserResponse updateStatus(Long adminId, Long userId, UserStatus status) {
        User user = findOtherUser(adminId, userId);

        if (user.getStatus() != status) {
            user.setStatus(status);
            userRepository.save(user);
            // Khóa tài khoản: xóa mọi refresh token để không cấp được access token mới
            if (status == UserStatus.INACTIVE) {
                tokenRepository.deleteByUser(user);
            }
            // Access token đang dùng hết hiệu lực ở request kế tiếp (sau khi commit)
            userAccessChecker.evict(userId);
            auditLogService.record(status == UserStatus.INACTIVE ? AuditAction.USER_LOCKED : AuditAction.USER_UNLOCKED,
                    AuditTargetType.USER, userId, user.getEmail());
            if (status == UserStatus.INACTIVE) {
                notificationPublisher.publish(NotificationType.ACCOUNT_LOCKED, userId, Map.of());
            }
        }
        return toResponse(user, countCourses(user));
    }

    @Override
    @Transactional
    public AdminUserResponse updateRole(Long adminId, Long userId, UserRole role) {
        User user = findOtherUser(adminId, userId);

        if (user.getRole() != role) {
            // Giảng viên còn khóa học thì không đổi vai trò, tránh khóa học không có giảng viên phụ trách
            if (user.getRole() == UserRole.TEACHER && countCourses(user) > 0) {
                throw new AppException(ErrorCode.ADMIN_TEACHER_HAS_COURSES);
            }
            UserRole oldRole = user.getRole();
            String change = oldRole + " -> " + role;
            user.setRole(role);
            userRepository.save(user);
            // Token mang vai trò cũ bị từ chối; FE tự refresh để nhận vai trò mới
            userAccessChecker.evict(userId);
            auditLogService.record(AuditAction.USER_ROLE_CHANGED, AuditTargetType.USER, userId,
                    user.getEmail() + ": " + change);
            notificationPublisher.publish(NotificationType.ROLE_CHANGED, userId, Map.of(
                    NotificationParams.OLD_ROLE, String.valueOf(oldRole),
                    NotificationParams.NEW_ROLE, role.name()));
        }
        return toResponse(user, countCourses(user));
    }

    // Tài khoản cần đổi, không được là chính admin đang thao tác
    private User findOtherUser(Long adminId, Long userId) {
        if (userId.equals(adminId)) {
            throw new AppException(ErrorCode.ADMIN_CANNOT_MODIFY_SELF);
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
    }

    private long countCourses(User user) {
        List<Long> ids = List.of(user.getId());
        return switch (user.getRole()) {
            case STUDENT -> countBy(ids, enrollmentRepository::countActiveGroupByUserIds)
                    .getOrDefault(user.getId(), 0L);
            case TEACHER -> countBy(ids, courseRepository::countGroupByTeacherIds)
                    .getOrDefault(user.getId(), 0L);
            case ADMIN -> 0L;
        };
    }

    // Không gọi DB khi không có id nào; kết quả [id, count] → map
    private static Map<Long, Long> countBy(List<Long> ids, Function<Collection<Long>, List<Object[]>> query) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return query.apply(ids).stream()
                .collect(Collectors.toMap(r -> (Long) r[0], r -> (Long) r[1]));
    }

    private static Specification<User> keywordLike(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String pattern = "%" + escapeLike(keyword.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("fullName")), pattern, '\\'),
                cb.like(cb.lower(root.get("email")), pattern, '\\'));
    }

    private static Specification<User> roleEquals(UserRole role) {
        return role == null ? null : (root, query, cb) -> cb.equal(root.get("role"), role);
    }

    private static Specification<User> statusEquals(UserStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    // Từ khóa có % hoặc _ được tìm đúng ký tự đó, không thành ký tự đại diện
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static List<Long> idsWithRole(Collection<User> users, UserRole role) {
        return users.stream().filter(u -> u.getRole() == role).map(User::getId).toList();
    }

    private static AdminUserResponse toResponse(User user, long coursesCount) {
        return AdminUserResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .avatarUrl(user.getAvatarUrl())
                .phoneNumber(user.getPhoneNumber())
                .role(user.getRole())
                .status(user.getStatus())
                .coursesCount(coursesCount)
                .createdAt(user.getCreatedAt())
                .build();
    }
}
