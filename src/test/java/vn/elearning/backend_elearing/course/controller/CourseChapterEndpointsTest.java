package vn.elearning.backend_elearing.course.controller;

import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import vn.elearning.backend_elearing.auth.service.impl.JwtServiceImpl;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.dto.request.CreateChapterRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.ChapterResponse;
import vn.elearning.backend_elearing.course.dto.response.CourseDetailResponse;
import vn.elearning.backend_elearing.course.service.ChapterService;
import vn.elearning.backend_elearing.course.service.CourseReviewService;
import vn.elearning.backend_elearing.course.service.CourseService;
import vn.elearning.backend_elearing.security.CustomAccessDeniedHandler;
import vn.elearning.backend_elearing.security.AllowAllUserAccessChecker;
import vn.elearning.backend_elearing.security.CustomAuthenticationEntryPoint;
import vn.elearning.backend_elearing.security.SecurityConfig;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CourseChapterEndpointsTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mockMvc;
    private CourseService courseService;
    private ChapterService chapterService;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("testJwt", Map.of(
                "jwt.secret", "test-only-secret-".repeat(4),
                "jwt.access-token-expiration", "3600", "jwt.refresh-token-expiration", "14")));
        context.register(SecurityConfig.class, CustomAccessDeniedHandler.class,
                CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class, JwtServiceImpl.class, CourseController.class,
                ChapterController.class, GlobalExceptionHandler.class, TestConfiguration.class);
        context.refresh();
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
        courseService = context.getBean(CourseService.class);
        chapterService = context.getBean(ChapterService.class);
    }

    @AfterEach
    void tearDown() {
        if (context != null) context.close();
    }

    @Test
    void listsPublishedCoursesWithDefaultPagination() throws Exception {
        when(courseService.getAllCourse(1, 10, "createdAt", "desc"))
                .thenReturn(new PageResponse<>(List.of(), 1, 10, 0, 0));

        mockMvc.perform(get("/api/v1/courses").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(10));
        verify(courseService).getAllCourse(1, 10, "createdAt", "desc");
    }

    @Test
    void passesExplicitPaginationAndSortToService() throws Exception {
        mockMvc.perform(get("/api/v1/courses").header("Authorization", bearer("STUDENT"))
                        .param("page", "2").param("size", "5")
                        .param("sortBy", "price").param("direction", "asc"))
                .andExpect(status().isOk());
        verify(courseService).getAllCourse(2, 5, "price", "asc");
    }

    @Test
    void readsPublishedCourseBySlug() throws Exception {
        when(courseService.getCourseBySlug("java-basic"))
                .thenReturn(CourseDetailResponse.builder().id(7L).slug("java-basic").build());

        mockMvc.perform(get("/api/v1/courses/slug/java-basic").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(7));
        verify(courseService).getCourseBySlug("java-basic");
    }

    @Test
    void updatesUsingPathIdAndAuthenticatedUserWithoutRequiringBodyId() throws Exception {
        UpdateCourseRequest request = UpdateCourseRequest.builder().title("Java updated").build();
        when(courseService.updateCourse(7L, request, 42L))
                .thenReturn(CourseDetailResponse.builder().id(7L).title("Java updated").build());

        mockMvc.perform(put("/api/v1/courses/7").header("Authorization", bearer("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Java updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Java updated"));
        verify(courseService).updateCourse(7L, request, 42L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"title\":\" \"}", "{\"price\":-1}"})
    void rejectsInvalidFields(String body) throws Exception {
        mockMvc.perform(put("/api/v1/courses/7").header("Authorization", bearer("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(courseService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "invalid"})
    void rejectsInvalidCourseIdInPath(String courseId) throws Exception {
        mockMvc.perform(put("/api/v1/courses/{id}", courseId)
                        .header("Authorization", bearer("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Java updated\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(courseService);
    }

    @Test
    void unpublishesCourseUsingJwtIdentity() throws Exception {
        when(courseService.softDeleteCourse(7L, 42L)).thenReturn("Ẩn khóa học thành công");

        mockMvc.perform(delete("/api/v1/courses/7").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Ẩn khóa học thành công"))
                .andExpect(jsonPath("$.data").doesNotExist());
        verify(courseService).softDeleteCourse(7L, 42L);
    }

    @Test
    void rejectsUnauthenticatedCourseWrites() throws Exception {
        mockMvc.perform(put("/api/v1/courses/7").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/courses/7"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(courseService);
    }

    @Test
    void createsChapterWithMatchingHttpAndBodyStatus() throws Exception {
        CreateChapterRequest request = new CreateChapterRequest("Introduction", null, 7L);
        when(chapterService.createChapter(request))
                .thenReturn(new ChapterResponse(11L, "Introduction", null, 1, null));

        mockMvc.perform(post("/api/v1/chapters").header("Authorization", bearer("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Introduction\",\"courseId\":7}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.id").value(11));
        verify(chapterService).createChapter(request);
    }

    @Test
    void deletesChapter() throws Exception {
        mockMvc.perform(delete("/api/v1/chapters/11").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist());
        verify(chapterService).deleteChapter(11L);
    }

    @Test
    void rejectsInvalidChapterAndPathId() throws Exception {
        mockMvc.perform(post("/api/v1/chapters").header("Authorization", bearer("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\",\"courseId\":7}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/v1/chapters/0").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/v1/courses/0").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(courseService, chapterService);
    }

    @Test
    void propagatesServiceNotFoundAndOwnershipErrors() throws Exception {
        when(courseService.getCourseBySlug("missing")).thenThrow(new AppException(ErrorCode.COURSE_NOT_FOUND));
        when(courseService.softDeleteCourse(7L, 42L)).thenThrow(new AppException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/courses/slug/missing").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/courses/7").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isForbidden());
    }

    private String bearer(String role) {
        return "Bearer " + context.getBean(JwtServiceImpl.class).generateAccessToken(42L, role);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class TestConfiguration {
        @Bean
        CourseService courseService() {
            return mock(CourseService.class);
        }

        @Bean
        CourseReviewService courseReviewService() {
            return mock(CourseReviewService.class);
        }

        @Bean
        ChapterService chapterService() {
            return mock(ChapterService.class);
        }

        @Bean
        UserDetailsService userDetailsService() {
            return mock(UserDetailsService.class);
        }
    }
}
