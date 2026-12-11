package vn.elearning.backend_elearing.course.controller;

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
import vn.elearning.backend_elearing.course.dto.request.UpdateProgressRequest;
import vn.elearning.backend_elearing.course.dto.response.CourseProgressResponse;
import vn.elearning.backend_elearing.course.service.LessonProgressService;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LessonProgressControllerTest {
    private LessonProgressService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(LessonProgressService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new LessonProgressController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        authenticate("42");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updatesProgressForPathLessonAndJwtSubject() throws Exception {
        mockMvc.perform(put("/api/v1/lessons/11/progress")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"watchedSeconds":120,"isCompleted":false,"userId":99}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Cập nhật tiến độ bài học thành công"))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(service).upsertProgress(42L, 11L, new UpdateProgressRequest(120, false));
    }

    @Test
    void getsCourseProgressForJwtSubject() throws Exception {
        when(service.getCourseProgress(42L, 7L)).thenReturn(
                new CourseProgressResponse(7L, 4, 2, 50.0, false, List.of(3L, 5L)));

        mockMvc.perform(get("/api/v1/courses/7/progress"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy tiến độ khóa học thành công"))
                .andExpect(jsonPath("$.data.courseId").value(7))
                .andExpect(jsonPath("$.data.totalLessons").value(4))
                .andExpect(jsonPath("$.data.completedLessons").value(2))
                .andExpect(jsonPath("$.data.progress").value(50.0))
                .andExpect(jsonPath("$.data.isCompleted").value(false))
                .andExpect(jsonPath("$.data.completedLessonIds[1]").value(5));

        verify(service).getCourseProgress(42L, 7L);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"watchedSeconds\":-1,\"isCompleted\":false}",
            "{\"isCompleted\":false}",
            "{\"watchedSeconds\":0}"
    })
    void rejectsInvalidProgressBeforeCallingService(String body) throws Exception {
        mockMvc.perform(put("/api/v1/lessons/11/progress")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "invalid"})
    void rejectsInvalidLessonIdInPath(String lessonId) throws Exception {
        mockMvc.perform(put("/api/v1/lessons/{lessonId}/progress", lessonId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"watchedSeconds\":0,\"isCompleted\":false}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void rejectsBothEndpointsWithoutJwt() throws Exception {
        SecurityContextHolder.clearContext();
        assertUnauthorized();
    }

    @ParameterizedTest
    @ValueSource(strings = {"student@example.com", "9223372036854775808"})
    void rejectsNonNumericOrOverflowingJwtSubject(String subject) throws Exception {
        authenticate(subject);
        assertUnauthorized();
    }

    @Test
    void propagatesMissingCourseError() throws Exception {
        when(service.getCourseProgress(42L, 7L)).thenThrow(new AppException(ErrorCode.COURSE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/courses/7/progress"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.COURSE_NOT_FOUND.getCode()));
    }

    private void assertUnauthorized() throws Exception {
        mockMvc.perform(put("/api/v1/lessons/11/progress")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"watchedSeconds\":0,\"isCompleted\":false}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));
        mockMvc.perform(get("/api/v1/courses/7/progress"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    private void authenticate(String subject) {
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
