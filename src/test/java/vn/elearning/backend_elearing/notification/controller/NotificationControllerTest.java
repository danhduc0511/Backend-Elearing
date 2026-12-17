package vn.elearning.backend_elearing.notification.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.notification.dto.response.NotificationResponse;
import vn.elearning.backend_elearing.notification.dto.response.ReadAllResponse;
import vn.elearning.backend_elearing.notification.dto.response.UnreadCountResponse;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.service.NotificationService;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationControllerTest {

    private static final String BASE = "/api/v1/notifications";
    private static final Long USER_ID = 7L;

    private NotificationService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(NotificationService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new NotificationController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject(String.valueOf(USER_ID)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static NotificationResponse response(boolean read) {
        return new NotificationResponse(3L, NotificationType.COURSE_APPROVED, "Khóa học đã được duyệt",
                "Khóa Java đã được duyệt", "/courses/java", read, Instant.parse("2026-12-17T07:00:00Z"),
                read ? Instant.parse("2026-12-17T08:00:00Z") : null);
    }

    @Test
    void list_usesDefaultsAndCurrentUser() throws Exception {
        when(service.getMyNotifications(USER_ID, 1, 10))
                .thenReturn(new PageResponse<>(List.of(response(false)), 1, 10, 1, 1));

        mockMvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(3))
                .andExpect(jsonPath("$.data.content[0].type").value("COURSE_APPROVED"))
                .andExpect(jsonPath("$.data.content[0].link").value("/courses/java"))
                .andExpect(jsonPath("$.data.content[0].read").value(false))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void list_passesPaging() throws Exception {
        when(service.getMyNotifications(USER_ID, 2, 20)).thenReturn(new PageResponse<>(List.of(), 2, 20, 0, 0));

        mockMvc.perform(get(BASE).param("page", "2").param("size", "20")).andExpect(status().isOk());

        verify(service).getMyNotifications(USER_ID, 2, 20);
    }

    @Test
    void unreadCount() throws Exception {
        when(service.countUnread(USER_ID)).thenReturn(new UnreadCountResponse(4));

        mockMvc.perform(get(BASE + "/unread-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(4));
    }

    @Test
    void markRead() throws Exception {
        when(service.markRead(USER_ID, 3L)).thenReturn(response(true));

        mockMvc.perform(patch(BASE + "/3/read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));
    }

    @Test
    void markRead_otherUsersNotificationReturns404() throws Exception {
        when(service.markRead(USER_ID, 9L)).thenThrow(new AppException(ErrorCode.NOTIFICATION_NOT_FOUND));

        mockMvc.perform(patch(BASE + "/9/read"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(9500));
    }

    @Test
    void markAllRead() throws Exception {
        when(service.markAllRead(USER_ID)).thenReturn(new ReadAllResponse(5));

        mockMvc.perform(patch(BASE + "/read-all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(5));
    }
}
