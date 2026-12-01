package vn.elearning.backend_elearing.course.controller;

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
import vn.elearning.backend_elearing.course.dto.response.ChapterLessonsResponse;
import vn.elearning.backend_elearing.course.dto.response.LessonResponse;
import vn.elearning.backend_elearing.course.service.ChapterService;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChapterLessonsControllerTest {
    private ChapterService chapterService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        chapterService = mock(ChapterService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ChapterController(chapterService))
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
    void returnsChaptersWithLessonsForJwtSubject() throws Exception {
        when(chapterService.getChaptersWithLessons(3L, 5L)).thenReturn(List.of(
                ChapterLessonsResponse.builder().id("10").title("Chương 1").orderIndex(1)
                        .lessons(List.of(LessonResponse.builder().id("20").name("Bài 1.1").orderIndex(1).build()))
                        .build()));

        mockMvc.perform(get("/api/v1/chapters").param("courseId", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("10"))
                .andExpect(jsonPath("$.data[0].title").value("Chương 1"))
                .andExpect(jsonPath("$.data[0].lessons[0].id").value("20"))
                .andExpect(jsonPath("$.data[0].lessons[0].name").value("Bài 1.1"))
                .andExpect(jsonPath("$.data[0].lessons[0].description").doesNotExist());
    }

    @Test
    void mapsForbiddenFromService() throws Exception {
        when(chapterService.getChaptersWithLessons(3L, 5L)).thenThrow(new AppException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/chapters").param("courseId", "3"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004));
    }
}
