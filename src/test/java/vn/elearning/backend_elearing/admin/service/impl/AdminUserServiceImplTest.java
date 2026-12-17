package vn.elearning.backend_elearing.admin.service.impl;

import java.util.Map;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.elearning.backend_elearing.admin.dto.response.AdminUserResponse;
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

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminUserServiceImplTest {

    private static final Long ADMIN_ID = 1L;

    private UserRepository userRepository;
    private TokenRepository tokenRepository;
    private EnrollmentRepository enrollmentRepository;
    private CourseRepository courseRepository;
    private UserAccessChecker userAccessChecker;
    private AuditLogService auditLogService;
    private NotificationPublisher notificationPublisher;
    private AdminUserServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        tokenRepository = mock(TokenRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        courseRepository = mock(CourseRepository.class);
        userAccessChecker = mock(UserAccessChecker.class);
        auditLogService = mock(AuditLogService.class);
        notificationPublisher = mock(NotificationPublisher.class);
        service = new AdminUserServiceImpl(userRepository, tokenRepository, enrollmentRepository, courseRepository,
                userAccessChecker, auditLogService, notificationPublisher);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static User user(Long id, UserRole role, UserStatus status) {
        return User.builder().id(id).email("u" + id + "@x.vn").fullName("User " + id)
                .role(role).status(status).build();
    }

    @SuppressWarnings("unchecked")
    private void returnPage(List<User> users, Pageable pageable) {
        Page<User> page = new PageImpl<>(users, pageable, users.size());
        when(userRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);
    }

    // ---------- getUsers ----------

    @ParameterizedTest
    @CsvSource({"0,10", "1,0", "1,101"})
    void getUsers_rejectsInvalidPaging(int page, int size) {
        AppException ex = assertThrows(AppException.class,
                () -> service.getUsers(null, null, null, page, size));
        assertEquals(ErrorCode.INVALID_REQUEST, ex.getErrorCode());
        verifyNoInteractions(userRepository);
    }

    @Test
    void getUsers_countsEnrolledForStudentsAndTaughtForTeachers() {
        User student = user(10L, UserRole.STUDENT, UserStatus.ACTIVE);
        User teacher = user(20L, UserRole.TEACHER, UserStatus.ACTIVE);
        User admin = user(30L, UserRole.ADMIN, UserStatus.ACTIVE);
        returnPage(List.of(student, teacher, admin), PageRequest.of(0, 10));
        when(enrollmentRepository.countActiveGroupByUserIds(List.of(10L)))
                .thenReturn(List.<Object[]>of(new Object[]{10L, 3L}));
        when(courseRepository.countGroupByTeacherIds(List.of(20L)))
                .thenReturn(List.<Object[]>of(new Object[]{20L, 5L}));

        PageResponse<AdminUserResponse> result = service.getUsers("  ", null, null, 1, 10);

        assertEquals(3, result.content().size());
        assertEquals(3L, result.content().get(0).coursesCount());
        assertEquals(5L, result.content().get(1).coursesCount());
        assertEquals(0L, result.content().get(2).coursesCount());
        assertEquals(1, result.page());
        assertEquals(3L, result.totalElements());
    }

    @Test
    void getUsers_studentWithoutEnrollmentHasZero() {
        returnPage(List.of(user(10L, UserRole.STUDENT, UserStatus.ACTIVE)), PageRequest.of(0, 10));
        when(enrollmentRepository.countActiveGroupByUserIds(anyCollection())).thenReturn(List.of());

        PageResponse<AdminUserResponse> result = service.getUsers("an", UserRole.STUDENT, UserStatus.ACTIVE, 1, 10);

        assertEquals(0L, result.content().get(0).coursesCount());
    }

    @Test
    void getUsers_skipsCountQueriesWhenNoStudentOrTeacherOnPage() {
        returnPage(List.of(user(30L, UserRole.ADMIN, UserStatus.ACTIVE)), PageRequest.of(0, 10));

        service.getUsers(null, null, null, 1, 10);

        verifyNoInteractions(enrollmentRepository, courseRepository);
    }

    // ---------- updateStatus ----------

    @Test
    void updateStatus_adminCannotChangeSelf() {
        AppException ex = assertThrows(AppException.class,
                () -> service.updateStatus(ADMIN_ID, ADMIN_ID, UserStatus.INACTIVE));
        assertEquals(ErrorCode.ADMIN_CANNOT_MODIFY_SELF, ex.getErrorCode());
        verifyNoInteractions(userRepository, tokenRepository);
    }

    @Test
    void updateStatus_userNotFound() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class,
                () -> service.updateStatus(ADMIN_ID, 9L, UserStatus.INACTIVE));
        assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void updateStatus_banRevokesRefreshTokens() {
        User student = user(10L, UserRole.STUDENT, UserStatus.ACTIVE);
        when(userRepository.findById(10L)).thenReturn(Optional.of(student));

        AdminUserResponse response = service.updateStatus(ADMIN_ID, 10L, UserStatus.INACTIVE);

        assertEquals(UserStatus.INACTIVE, response.status());
        verify(userRepository).save(student);
        verify(tokenRepository).deleteByUser(student);
        verify(userAccessChecker).evict(10L);
        verify(auditLogService).record(AuditAction.USER_LOCKED, AuditTargetType.USER, 10L, "u10@x.vn");
    }

    @Test
    void updateStatus_unbanKeepsTokens() {
        User student = user(10L, UserRole.STUDENT, UserStatus.INACTIVE);
        when(userRepository.findById(10L)).thenReturn(Optional.of(student));

        AdminUserResponse response = service.updateStatus(ADMIN_ID, 10L, UserStatus.ACTIVE);

        assertEquals(UserStatus.ACTIVE, response.status());
        verify(userRepository).save(student);
        verifyNoInteractions(tokenRepository);
    }

    @Test
    void updateStatus_sameStatusDoesNothing() {
        User teacher = user(20L, UserRole.TEACHER, UserStatus.INACTIVE);
        when(userRepository.findById(20L)).thenReturn(Optional.of(teacher));

        service.updateStatus(ADMIN_ID, 20L, UserStatus.INACTIVE);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(tokenRepository);
        verifyNoInteractions(userAccessChecker);
        verifyNoInteractions(auditLogService);
    }

    // ---------- updateRole ----------

    @Test
    void updateRole_adminCannotChangeSelf() {
        AppException ex = assertThrows(AppException.class,
                () -> service.updateRole(ADMIN_ID, ADMIN_ID, UserRole.STUDENT));
        assertEquals(ErrorCode.ADMIN_CANNOT_MODIFY_SELF, ex.getErrorCode());
        verifyNoInteractions(userRepository);
    }

    @Test
    void updateRole_changesRoleAndReturnsTaughtCount() {
        User user = user(10L, UserRole.STUDENT, UserStatus.ACTIVE);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(courseRepository.countGroupByTeacherIds(List.of(10L))).thenReturn(List.of());

        AdminUserResponse response = service.updateRole(ADMIN_ID, 10L, UserRole.TEACHER);

        assertEquals(UserRole.TEACHER, response.role());
        assertEquals(0L, response.coursesCount());
        verify(userRepository).save(user);
        verify(userAccessChecker).evict(10L);
        verify(auditLogService).record(AuditAction.USER_ROLE_CHANGED, AuditTargetType.USER, 10L,
                "u10@x.vn: STUDENT -> TEACHER");
    }

    @Test
    void updateRole_blocksTeacherWhoStillHasCourses() {
        User teacher = user(20L, UserRole.TEACHER, UserStatus.ACTIVE);
        when(userRepository.findById(20L)).thenReturn(Optional.of(teacher));
        when(courseRepository.countGroupByTeacherIds(List.of(20L)))
                .thenReturn(List.<Object[]>of(new Object[]{20L, 2L}));

        AppException ex = assertThrows(AppException.class,
                () -> service.updateRole(ADMIN_ID, 20L, UserRole.STUDENT));

        assertEquals(ErrorCode.ADMIN_TEACHER_HAS_COURSES, ex.getErrorCode());
        assertEquals(UserRole.TEACHER, teacher.getRole());
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateRole_allowsTeacherWithoutCourses() {
        User teacher = user(20L, UserRole.TEACHER, UserStatus.ACTIVE);
        when(userRepository.findById(20L)).thenReturn(Optional.of(teacher));
        when(courseRepository.countGroupByTeacherIds(List.of(20L))).thenReturn(List.of());
        when(enrollmentRepository.countActiveGroupByUserIds(List.of(20L))).thenReturn(List.of());

        AdminUserResponse response = service.updateRole(ADMIN_ID, 20L, UserRole.STUDENT);

        assertEquals(UserRole.STUDENT, response.role());
        verify(userRepository).save(teacher);
    }

    @Test
    void updateRole_sameRoleDoesNothing() {
        User user = user(30L, UserRole.ADMIN, UserStatus.ACTIVE);
        when(userRepository.findById(30L)).thenReturn(Optional.of(user));

        service.updateRole(ADMIN_ID, 30L, UserRole.ADMIN);

        verify(userRepository, never()).save(any());
    }

    // ---------- thông báo ----------

    @Test
    void updateStatus_lockNotifiesUser() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(user(10L, UserRole.STUDENT, UserStatus.ACTIVE)));

        service.updateStatus(ADMIN_ID, 10L, UserStatus.INACTIVE);

        verify(notificationPublisher).publish(NotificationType.ACCOUNT_LOCKED, 10L, Map.of());
    }

    @Test
    void updateStatus_unlockOrSameStatusDoesNotNotify() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(user(10L, UserRole.STUDENT, UserStatus.INACTIVE)));
        service.updateStatus(ADMIN_ID, 10L, UserStatus.ACTIVE);
        when(userRepository.findById(11L)).thenReturn(Optional.of(user(11L, UserRole.STUDENT, UserStatus.INACTIVE)));
        service.updateStatus(ADMIN_ID, 11L, UserStatus.INACTIVE);

        verifyNoInteractions(notificationPublisher);
    }

    @Test
    void updateRole_notifiesOldAndNewRole() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(user(10L, UserRole.STUDENT, UserStatus.ACTIVE)));

        service.updateRole(ADMIN_ID, 10L, UserRole.TEACHER);

        verify(notificationPublisher).publish(NotificationType.ROLE_CHANGED, 10L,
                Map.of("oldRole", "STUDENT", "newRole", "TEACHER"));
    }
}
