package vn.elearning.backend_elearing.skiptests.controller;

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
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import java.time.Instant;
import java.util.List;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.http.MediaType;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestResponse;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;
import vn.elearning.backend_elearing.skiptests.service.SkipTestService;

import static org.mockito.ArgumentMatchers.anyList;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class SkipTestControllerTest {

    private static final String BASE = "/api/v1/skip-tests";

    private SkipTestService skipTestService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        skipTestService = mock(SkipTestService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new SkipTestController(skipTestService))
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
    void startUsesJwtSubject() throws Exception {
        when(skipTestService.start(42L, 11L)).thenReturn(response(SkipTestStatus.IN_PROGRESS));

        mockMvc.perform(post(BASE + "/lessons/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.testId").value("5"))
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));
        verify(skipTestService).start(42L, 11L);
    }

    @Test
    void startCooldownIsConflict() throws Exception {
        when(skipTestService.start(42L, 11L)).thenThrow(new AppException(ErrorCode.SKIP_TEST_COOLDOWN));

        mockMvc.perform(post(BASE + "/lessons/11"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(8202));
    }

    @Test
    void submitRequiresAnswers() throws Exception {
        mockMvc.perform(post(BASE + "/5/submit").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(skipTestService);
    }

    @Test
    void submitPassesAnswers() throws Exception {
        when(skipTestService.submit(org.mockito.ArgumentMatchers.eq(42L), org.mockito.ArgumentMatchers.eq(5L),
                anyList())).thenReturn(response(SkipTestStatus.PASSED));

        mockMvc.perform(post(BASE + "/5/submit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":\"1\",\"selectedOptionIds\":[\"11\"]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PASSED"));
    }

    @Test
    void getOthersTestIsNotFound() throws Exception {
        when(skipTestService.get(42L, 6L)).thenThrow(new AppException(ErrorCode.SKIP_TEST_NOT_FOUND));

        mockMvc.perform(get(BASE + "/6")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(8203));
        mockMvc.perform(get(BASE + "/0")).andExpect(status().isBadRequest());
    }

    private static SkipTestResponse response(SkipTestStatus status) {
        return new SkipTestResponse("5", 1L, 11L, "Truy vấn", status, 10, null, 80, null, null, null,
                null, null);
    }
}
