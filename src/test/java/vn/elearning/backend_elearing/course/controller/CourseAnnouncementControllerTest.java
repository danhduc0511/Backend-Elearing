package vn.elearning.backend_elearing.course.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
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
import vn.elearning.backend_elearing.course.dto.request.CreateAnnouncementRequest;
import vn.elearning.backend_elearing.course.dto.response.AnnouncementResponse;
import vn.elearning.backend_elearing.course.dto.response.StudyReminderResponse;
import vn.elearning.backend_elearing.course.service.CourseAnnouncementService;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CourseAnnouncementControllerTest {

    private static final long TEACHER_ID = 5L;

    private CourseAnnouncementService service;
    private MockMvc mockMvc;

    private final AnnouncementResponse response = new AnnouncementResponse(
            1L, 10L, "Java", "Lịch thi", "Thi thứ Bảy.", 3, Instant.parse("2026-12-17T02:00:00Z"));

    @BeforeEach
    void setUp() {
        service = mock(CourseAnnouncementService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new CourseAnnouncementController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject(String.valueOf(TEACHER_ID)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void send_returnsRecipientCount() throws Exception {
        when(service.send(eq(10L), eq(TEACHER_ID), any(CreateAnnouncementRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/courses/10/announcements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Lịch thi\",\"content\":\"Thi thứ Bảy.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Đã gửi thông báo tới 3 học viên"))
                .andExpect(jsonPath("$.data.recipientCount").value(3))
                .andExpect(jsonPath("$.data.courseTitle").value("Java"));
    }

    @Test
    void send_blankTitle_returns400WithoutCallingService() throws Exception {
        mockMvc.perform(post("/api/v1/courses/10/announcements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  \",\"content\":\"x\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void send_noRecipients_returns409() throws Exception {
        when(service.send(eq(10L), eq(TEACHER_ID), any())).thenThrow(new AppException(ErrorCode.ANNOUNCEMENT_NO_RECIPIENTS));

        mockMvc.perform(post("/api/v1/courses/10/announcements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Lịch thi\",\"content\":\"x\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(2009));
    }

    @Test
    void remind_returnsTimeAndMaps409() throws Exception {
        when(service.remind(10L, TEACHER_ID, 21L))
                .thenReturn(new StudyReminderResponse(21L, Instant.parse("2026-12-25T02:00:00Z")))
                .thenThrow(new AppException(ErrorCode.REMINDER_ALREADY_SENT));

        mockMvc.perform(post("/api/v1/courses/10/students/21/reminders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studentId").value(21));
        mockMvc.perform(post("/api/v1/courses/10/students/21/reminders"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(2011));
    }

    @Test
    void getSent_passesFilterAndPaging() throws Exception {
        when(service.getSent(TEACHER_ID, 10L, 2, 5))
                .thenReturn(new PageResponse<>(List.of(response), 2, 5, 6, 2));

        mockMvc.perform(get("/api/v1/courses/me/announcements").param("courseId", "10").param("page", "2").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("Lịch thi"))
                .andExpect(jsonPath("$.data.page").value(2));
    }
}
