package vn.elearning.backend_elearing.selfstudy.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import vn.elearning.backend_elearing.selfstudy.dto.request.UpdateGoalRequest;
import vn.elearning.backend_elearing.selfstudy.dto.response.GoalResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.GoalResponse.CourseProgress;
import vn.elearning.backend_elearing.selfstudy.service.StudyGoalService;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudyGoalControllerTest {

    private static final String URL = "/api/v1/self-study/goal";

    private StudyGoalService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(StudyGoalService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new StudyGoalController(service))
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
    void getsGoalOfJwtSubject() throws Exception {
        when(service.getGoal(42L)).thenReturn(GoalResponse.builder()
                .skillName("Backend Java").targetDate(LocalDate.of(2027, 3, 1)).dailyLimit(5)
                .courses(List.of(new CourseProgress(183L, "Java OOP", 8, 20)))
                .progressPercent(40).completedLessons(8).totalLessons(20).expectedLessons(10).build());

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy mục tiêu học tập thành công"))
                .andExpect(jsonPath("$.data.skillName").value("Backend Java"))
                .andExpect(jsonPath("$.data.targetDate").value("2027-03-01"))
                .andExpect(jsonPath("$.data.courses[0].completedLessons").value(8))
                .andExpect(jsonPath("$.data.expectedLessons").value(10));
    }

    @Test
    void savesGoalOfJwtSubject() throws Exception {
        UpdateGoalRequest request = new UpdateGoalRequest("Backend Java", null, List.of(183L, 190L), 5);
        when(service.updateGoal(42L, request)).thenReturn(GoalResponse.builder()
                .skillName("Backend Java").dailyLimit(5).courses(List.of()).build());

        mockMvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"skillName":"Backend Java","courseIds":[183,190],"dailyLimit":5}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skillName").value("Backend Java"));
        verify(service).updateGoal(42L, request);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"skillName\":\" \",\"courseIds\":[],\"dailyLimit\":5}",
            "{\"skillName\":\"Java\",\"courseIds\":[1,2,3,4,5,6],\"dailyLimit\":5}",
            "{\"skillName\":\"Java\",\"courseIds\":[],\"dailyLimit\":0}",
            "{\"skillName\":\"Java\",\"courseIds\":[],\"dailyLimit\":21}",
            "{\"skillName\":\"Java\",\"dailyLimit\":5}",
            "{\"skillName\":\"Java\",\"targetDate\":\"2000-01-01\",\"courseIds\":[],\"dailyLimit\":5}"
    })
    void rejectsInvalidBody(String body) throws Exception {
        mockMvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verify(service, never()).updateGoal(anyLong(), any());
    }

    @Test
    void returnsGoalCourseInvalid() throws Exception {
        when(service.updateGoal(anyLong(), any())).thenThrow(new AppException(ErrorCode.GOAL_COURSE_INVALID));

        mockMvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"skillName":"Java","courseIds":[999],"dailyLimit":5}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(8404));
    }
}
