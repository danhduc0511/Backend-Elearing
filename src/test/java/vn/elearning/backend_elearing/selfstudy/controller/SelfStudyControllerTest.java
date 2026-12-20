package vn.elearning.backend_elearing.selfstudy.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.selfstudy.dto.response.ActivityResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.IdTitle;
import vn.elearning.backend_elearing.selfstudy.dto.response.ReviewItemResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.TodayResponse;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;
import vn.elearning.backend_elearing.selfstudy.service.SelfStudyService;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SelfStudyControllerTest {

    private static final String BASE = "/api/v1/self-study";

    private SelfStudyService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(SelfStudyService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new SelfStudyController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject("42")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void today() throws Exception {
        ReviewItemResponse item = ReviewItemResponse.builder().id(12L).reason(ReviewReason.FORGETTING)
                .status(ReviewStatus.PENDING).stage(0).origin(new ReviewItemResponse.Origin(LocalDate.of(2026, 12, 19), 48))
                .dueDate(LocalDate.of(2026, 12, 20)).course(new IdTitle(1L, "Java OOP"))
                .lesson(new IdTitle(5L, "Đa hình")).build();
        when(service.getToday(42L)).thenReturn(TodayResponse.builder().date(LocalDate.of(2026, 12, 20))
                .dailyLimit(5).items(List.of(item)).upcomingCount(3).handledCount(1)
                .lessonPlan(new TodayResponse.LessonPlan(2, 1, List.of())).build());

        mockMvc.perform(get(BASE + "/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].reason").value("FORGETTING"))
                .andExpect(jsonPath("$.data.items[0].origin.percent").value(48))
                .andExpect(jsonPath("$.data.handledCount").value(1))
                .andExpect(jsonPath("$.data.lessonPlan.target").value(2));
    }

    @Test
    void doneAndSkipErrors() throws Exception {
        when(service.markDone(42L, 9L)).thenThrow(new AppException(ErrorCode.REVIEW_NOT_FOUND));
        when(service.skip(42L, 5L)).thenThrow(new AppException(ErrorCode.REVIEW_NOT_PENDING));

        mockMvc.perform(post(BASE + "/reviews/9/done"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(8400));
        mockMvc.perform(post(BASE + "/reviews/5/skip"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(8401));
    }

    @Test
    void insightsForCourseNotEnrolled() throws Exception {
        when(service.getInsights(42L, 99L)).thenThrow(new AppException(ErrorCode.SELF_STUDY_NOT_ENROLLED));
        mockMvc.perform(get(BASE + "/insights").param("courseId", "99"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(8001));
    }

    @Test
    void roadmapOrNoContent() throws Exception {
        when(service.getRoadmap(42L, null)).thenReturn(Optional.empty());
        when(service.getRoadmap(42L, 1L)).thenReturn(Optional.of(
                new RoadmapResponse(new IdTitle(1L, "Java OOP"), 1, 2, new IdTitle(2L, "Bài 2"), List.of())));

        mockMvc.perform(get(BASE + "/roadmap")).andExpect(status().isNoContent());
        mockMvc.perform(get(BASE + "/roadmap").param("courseId", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.currentLesson.id").value(2));
    }

    @Test
    void activity() throws Exception {
        when(service.getActivity(42L)).thenReturn(new ActivityResponse(3, 7,
                new ActivityResponse.TodayActivity(1, 0), "2026-12", List.of(LocalDate.of(2026, 12, 20))));
        mockMvc.perform(get(BASE + "/activity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(3))
                .andExpect(jsonPath("$.data.activeDays[0]").value("2026-12-20"));
    }
}
