package vn.elearning.backend_elearing.mistakes.controller;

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
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeExplanationResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeSummaryResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.PracticeResponse;
import vn.elearning.backend_elearing.mistakes.enums.MistakeStatus;
import vn.elearning.backend_elearing.mistakes.enums.PracticeStatus;
import vn.elearning.backend_elearing.mistakes.service.MistakeExplanationService;
import vn.elearning.backend_elearing.mistakes.service.MistakeService;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MistakeControllerTest {

    private static final String BASE = "/api/v1/mistakes";

    private MistakeService mistakeService;
    private MistakeExplanationService explanationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mistakeService = mock(MistakeService.class);
        explanationService = mock(MistakeExplanationService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new MistakeController(mistakeService, explanationService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject("42").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listPassesFiltersForJwtSubject() throws Exception {
        when(mistakeService.getMistakes(42L, 1L, "JOIN", MistakeStatus.OPEN, 2, 5))
                .thenReturn(new PageResponse<>(List.of(), 2, 5, 0, 0));

        mockMvc.perform(get(BASE).param("courseId", "1").param("tag", "JOIN").param("status", "OPEN")
                        .param("page", "2").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2));
        verify(mistakeService).getMistakes(42L, 1L, "JOIN", MistakeStatus.OPEN, 2, 5);
    }

    @Test
    void listRejectsBadStatusAndCourseId() throws Exception {
        mockMvc.perform(get(BASE).param("status", "DONE")).andExpect(status().isBadRequest());
        mockMvc.perform(get(BASE).param("courseId", "0")).andExpect(status().isBadRequest());
        verifyNoInteractions(mistakeService);
    }

    @Test
    void summaryNotEnrolledIsForbidden() throws Exception {
        when(mistakeService.getSummary(42L, 9L))
                .thenThrow(new AppException(ErrorCode.PERSONALIZATION_NOT_ENROLLED));

        mockMvc.perform(get(BASE + "/summary").param("courseId", "9"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(8001));
    }

    @Test
    void summaryReturnsCounts() throws Exception {
        when(mistakeService.getSummary(42L, null)).thenReturn(new MistakeSummaryResponse(3, 2, 1,
                List.of(new MistakeSummaryResponse.TopicItem(1L, "Khóa SQL", "JOIN", 3, 2, 1))));

        mockMvc.perform(get(BASE + "/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.openCount").value(2))
                .andExpect(jsonPath("$.data.topics[0].tag").value("JOIN"));
    }

    @Test
    void explainAiDownIs503() throws Exception {
        when(explanationService.explain(42L, 5L)).thenThrow(new AppException(ErrorCode.MISTAKE_AI_UNAVAILABLE));

        mockMvc.perform(post(BASE + "/5/explain"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value(8102));
    }

    @Test
    void explainReturnsContent() throws Exception {
        when(explanationService.explain(42L, 5L)).thenReturn(new MistakeExplanationResponse(
                "5", "vì sao sai", "cách đúng", "ghi nhớ", Instant.parse("2026-12-10T03:00:00Z"), true));

        mockMvc.perform(post(BASE + "/5/explain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.whyWrong").value("vì sao sai"))
                .andExpect(jsonPath("$.data.cached").value(true));
    }

    @Test
    void createPracticeNeedsCourseId() throws Exception {
        mockMvc.perform(post(BASE + "/practice")).andExpect(status().isBadRequest());
        verifyNoInteractions(mistakeService);
    }

    @Test
    void createPracticeHidesResultsWhileInProgress() throws Exception {
        when(mistakeService.createPractice(42L, 1L, null)).thenReturn(new PracticeResponse("7", 1L, "Khóa SQL",
                PracticeStatus.IN_PROGRESS, 2, null, null, Instant.parse("2026-12-10T03:00:00Z"), null,
                List.of(), null));

        mockMvc.perform(post(BASE + "/practice").param("courseId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sessionId").value("7"))
                .andExpect(jsonPath("$.data.results").doesNotExist())
                .andExpect(jsonPath("$.data.correctCount").doesNotExist());
    }

    @Test
    void submitPracticeValidatesBody() throws Exception {
        mockMvc.perform(post(BASE + "/practice/7/submit").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(BASE + "/practice/7/submit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":\"abc\"}]}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(mistakeService);
    }

    @Test
    void submitPracticePassesAnswers() throws Exception {
        when(mistakeService.submitPractice(anyLong(), anyLong(), any())).thenReturn(new PracticeResponse("7", 1L,
                "Khóa SQL", PracticeStatus.COMPLETED, 1, 1, 1, null, null, null, List.of()));

        mockMvc.perform(post(BASE + "/practice/7/submit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":\"1\",\"selectedOptionIds\":[\"11\"]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fixedCount").value(1));
        verify(mistakeService).submitPractice(42L, 7L, List.of(new UserAnswer("1", List.of("11"), null)));
    }

    @Test
    void practiceOfOtherUserIsNotFound() throws Exception {
        when(mistakeService.getPractice(42L, 7L)).thenThrow(new AppException(ErrorCode.PRACTICE_NOT_FOUND));

        mockMvc.perform(get(BASE + "/practice/7"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(8104));
    }
}
