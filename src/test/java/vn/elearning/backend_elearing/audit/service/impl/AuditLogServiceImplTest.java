package vn.elearning.backend_elearing.audit.service.impl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vn.elearning.backend_elearing.audit.dto.AuditLogQuery;
import vn.elearning.backend_elearing.audit.dto.AuditLogResponse;
import vn.elearning.backend_elearing.audit.entity.AuditLog;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.repository.AuditLogRepository;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.ratelimit.RateLimitProperties;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuditLogServiceImplTest {

    private AuditLogRepository auditLogRepository;
    private UserRepository userRepository;
    private AuditLogServiceImpl service;
    private MockHttpServletRequest request;

    private static final User ADMIN = User.builder().id(1L).email("admin@x.vn").role(UserRole.ADMIN).build();

    @BeforeEach
    void setUp() {
        auditLogRepository = mock(AuditLogRepository.class);
        userRepository = mock(UserRepository.class);
        service = serviceTrusting(false);
        request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("User-Agent", "JUnit");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void record_takesActorFromAccessTokenAndRequestInfo() {
        loginAs(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(ADMIN));

        service.record(AuditAction.USER_LOCKED, AuditTargetType.USER, 10L, "a@x.vn");

        AuditLog log = savedLog();
        assertEquals(1L, log.getActorId());
        assertEquals("admin@x.vn", log.getActorEmail());
        assertEquals("ADMIN", log.getActorRole());
        assertEquals(AuditAction.USER_LOCKED, log.getAction());
        assertEquals(AuditTargetType.USER, log.getTargetType());
        assertEquals(10L, log.getTargetId());
        assertEquals("a@x.vn", log.getDetail());
        assertEquals("10.0.0.5", log.getIpAddress());
        assertEquals("JUnit", log.getUserAgent());
    }

    @Test
    void record_ignoresForwardedForByDefault() {
        // Client tự đặt được header này nên không được tin khi không có proxy
        request.addHeader("X-Forwarded-For", "203.0.113.7");

        service.record(ADMIN, AuditAction.LOGIN_SUCCESS, AuditTargetType.USER, 1L, null);

        assertEquals("10.0.0.5", savedLog().getIpAddress());
    }

    @Test
    void record_behindTrustedProxy_prefersFirstAddressOfForwardedFor() {
        service = serviceTrusting(true);
        request.addHeader("X-Forwarded-For", " 203.0.113.7 , 10.0.0.1");

        service.record(ADMIN, AuditAction.LOGIN_SUCCESS, AuditTargetType.USER, 1L, null);

        assertEquals("203.0.113.7", savedLog().getIpAddress());
    }

    @Test
    void record_withoutTokenOrRequest_leavesThoseFieldsEmpty() {
        RequestContextHolder.resetRequestAttributes();

        service.record(AuditAction.CATEGORY_CREATED, AuditTargetType.CATEGORY, 3L, "Java");

        AuditLog log = savedLog();
        assertNull(log.getActorId());
        assertNull(log.getActorEmail());
        assertNull(log.getIpAddress());
        assertNull(log.getUserAgent());
        verifyNoInteractions(userRepository);
    }

    @Test
    void record_cutsLongDetail() {
        service.record(ADMIN, AuditAction.COURSE_REJECTED, AuditTargetType.COURSE, 5L, "x".repeat(600));

        assertEquals(500, savedLog().getDetail().length());
    }

    @Test
    void loginFailed_unknownEmail_keepsTypedEmail() {
        when(userRepository.findUserByEmail("ghost@x.vn")).thenReturn(Optional.empty());

        service.recordLoginFailed("ghost@x.vn", "Sai email hoặc mật khẩu");

        AuditLog log = savedLog();
        assertNull(log.getActorId());
        assertEquals("ghost@x.vn", log.getActorEmail());
        assertEquals(AuditAction.LOGIN_FAILED, log.getAction());
        assertEquals("Sai email hoặc mật khẩu", log.getDetail());
    }

    @Test
    void loginFailed_knownEmail_linksToAccount() {
        User student = User.builder().id(7L).email("s@x.vn").role(UserRole.STUDENT).build();
        when(userRepository.findUserByEmail("s@x.vn")).thenReturn(Optional.of(student));

        service.recordLoginFailed("s@x.vn", "Sai email hoặc mật khẩu");

        AuditLog log = savedLog();
        assertEquals(7L, log.getActorId());
        assertEquals(7L, log.getTargetId());
        assertEquals("STUDENT", log.getActorRole());
    }

    @Test
    void getLogs_rejectsBadPagingAndDateRange() {
        AuditLogQuery empty = query(null, null);
        assertInvalid(() -> service.getLogs(empty, 0, 20));
        assertInvalid(() -> service.getLogs(empty, 1, 101));
        assertInvalid(() -> service.getLogs(query(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 9)), 1, 20));
        verifyNoInteractions(auditLogRepository);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getLogs_newestFirstAndOneBasedPage() {
        AuditLog log = AuditLog.builder().id(9L).actorId(1L).action(AuditAction.LOGIN_SUCCESS).build();
        Page<AuditLog> page = new PageImpl<>(List.of(log), PageRequest.of(1, 20), 21);
        when(auditLogRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        PageResponse<AuditLogResponse> result = service.getLogs(
                query(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 16)), 2, 20);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(auditLogRepository).findAll(any(Specification.class), pageable.capture());
        assertEquals(1, pageable.getValue().getPageNumber());
        assertEquals(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")), pageable.getValue().getSort());
        assertEquals(2, result.page());
        assertEquals(9L, result.content().get(0).id());
        assertEquals(AuditAction.LOGIN_SUCCESS, result.content().get(0).action());
    }

    private AuditLogServiceImpl serviceTrusting(boolean trustForwardedFor) {
        return new AuditLogServiceImpl(auditLogRepository, userRepository,
                new RateLimitProperties(true, trustForwardedFor, null));
    }

    private static AuditLogQuery query(LocalDate from, LocalDate to) {
        return new AuditLogQuery(null, null, null, null, null, from, to);
    }

    private static void assertInvalid(org.junit.jupiter.api.function.Executable call) {
        AppException ex = assertThrows(AppException.class, call);
        assertEquals(ErrorCode.INVALID_REQUEST, ex.getErrorCode());
    }

    private static void loginAs(long userId) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject(String.valueOf(userId)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    private AuditLog savedLog() {
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        return captor.getValue();
    }
}
