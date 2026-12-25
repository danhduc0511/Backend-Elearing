package vn.elearning.backend_elearing.exercises.controller;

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
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseStatusRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseDetailResponse;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.service.ExerciseService;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExerciseControllerTest {
    private ExerciseService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(ExerciseService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ExerciseController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject("5").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updatesStatusUsingJwtSubject() throws Exception {
        UpdateExerciseStatusRequest request = new UpdateExerciseStatusRequest(ExerciseStatus.PUBLISHED);
        when(service.updateExerciseStatus(10L, request, 5L)).thenReturn(ExerciseDetailResponse.builder()
                .id("10").status(ExerciseStatus.PUBLISHED).questions(List.of()).build());

        mockMvc.perform(patch("/api/v1/exercises/10/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PUBLISHED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value("10"))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        verify(service).updateExerciseStatus(10L, request, 5L);
    }

    @Test
    void rejectsMissingStatus() throws Exception {
        mockMvc.perform(patch("/api/v1/exercises/10/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void mapsInvalidTransitionToConflict() throws Exception {
        when(service.updateExerciseStatus(eq(10L), any(), eq(5L)))
                .thenThrow(new AppException(ErrorCode.EXERCISE_INVALID_STATUS_TRANSITION));

        mockMvc.perform(patch("/api/v1/exercises/10/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DRAFT\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(5011));
    }

    @Test
    void updatesExerciseUsingJwtSubject() throws Exception {
        when(service.updateExercise(eq(10L), any(), eq(5L))).thenReturn(ExerciseDetailResponse.builder()
                .id("10").title("Tên mới").status(ExerciseStatus.DRAFT).questions(List.of()).build());

        mockMvc.perform(put("/api/v1/exercises/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Tên mới", "Câu 1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Tên mới"));
    }

    @Test
    void rejectsUpdateWithInvalidFields() throws Exception {
        for (String body : List.of(updateBody(" ", "Câu 1"), updateBody("Tên mới", " "))) {
            mockMvc.perform(put("/api/v1/exercises/10").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void mapsUpdateOfPublishedExerciseToConflict() throws Exception {
        when(service.updateExercise(eq(10L), any(), eq(5L))).thenThrow(new AppException(ErrorCode.EXERCISE_NOT_EDITABLE));

        mockMvc.perform(put("/api/v1/exercises/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Tên mới", "Câu 1")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(5014));
    }

    private String updateBody(String title, String content) {
        return """
                {"lessonId":1,"title":"%s","exerciseType":"MULTIPLE_CHOICE","difficulty":"EASY","timeLimit":30,
                 "questions":[{"id":10,"question":{"content":"%s","questionType":"SINGLE_CHOICE","score":2,
                 "options":[{"content":"A","isCorrect":true},{"content":"B","isCorrect":false}]}}]}
                """.formatted(title, content);
    }
}
