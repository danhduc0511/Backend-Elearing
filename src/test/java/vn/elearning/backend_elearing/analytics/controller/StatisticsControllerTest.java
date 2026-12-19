package vn.elearning.backend_elearing.analytics.controller;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.elearning.backend_elearing.analytics.dto.response.AdminStatsOverviewResponse;
import vn.elearning.backend_elearing.analytics.dto.response.CourseLessonStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.CourseStudentStatsResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PeriodMetric;
import vn.elearning.backend_elearing.analytics.dto.response.TeachingTrendResponse;
import vn.elearning.backend_elearing.analytics.enums.ProgressStatus;
import vn.elearning.backend_elearing.analytics.service.AdminStatisticsService;
import vn.elearning.backend_elearing.analytics.service.TeachingStatisticsService;
import vn.elearning.backend_elearing.auth.enums.TokenType;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.security.AllowAllUserAccessChecker;
import vn.elearning.backend_elearing.security.CustomAccessDeniedHandler;
import vn.elearning.backend_elearing.security.CustomAuthenticationEntryPoint;
import vn.elearning.backend_elearing.security.SecurityConfig;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * API thống kê của admin và giảng viên qua bộ lọc bảo mật thật.
 */
@WebMvcTest(controllers = {AdminStatisticsController.class, TeachingStatisticsController.class})
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class})
@TestPropertySource(properties = "jwt.secret=" + StatisticsControllerTest.SECRET)
class StatisticsControllerTest {

    static final String SECRET =
            "test-secret-key-for-statistics-controller-test-at-least-64-bytes-0123456789-abcdef";
    private static final long USER_ID = 42L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminStatisticsService adminService;
    @MockitoBean
    private TeachingStatisticsService teachingService;
    @MockitoBean
    private UserDetailsService userDetailsService;
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/admin/statistics/overview",
            "/api/v1/admin/statistics/teachers",
            "/api/v1/teaching-statistics/overview",
            "/api/v1/teaching-statistics/courses/183/students"
    })
    void anonymousIsUnauthorized(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
        verifyNoInteractions(adminService, teachingService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"TEACHER", "STUDENT"})
    void onlyAdminReadsSystemStatistics(String role) throws Exception {
        mockMvc.perform(get("/api/v1/admin/statistics/courses").header("Authorization", bearer(role)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004));
        verifyNoInteractions(adminService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "STUDENT"})
    void onlyTeacherReadsTeachingStatistics(String role) throws Exception {
        mockMvc.perform(get("/api/v1/teaching-statistics/courses").header("Authorization", bearer(role)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004));
        verifyNoInteractions(teachingService);
    }

    @Test
    void adminGetsOverviewWithDefaultDays() throws Exception {
        when(adminService.getOverview(30)).thenReturn(AdminStatsOverviewResponse.builder()
                .days(30).from(LocalDate.of(2026, 11, 20)).to(LocalDate.of(2026, 12, 19))
                .activeUsers(new PeriodMetric(120, 98)).newUsers(new PeriodMetric(35, 41))
                .newEnrollments(new PeriodMetric(210, 180)).completedLessons(new PeriodMetric(1340, 1105))
                .build());

        mockMvc.perform(get("/api/v1/admin/statistics/overview").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.from").value("2026-11-20"))
                .andExpect(jsonPath("$.data.activeUsers.current").value(120))
                .andExpect(jsonPath("$.data.activeUsers.previous").value(98));
    }

    @Test
    void invalidDaysFromServiceIsBadRequest() throws Exception {
        when(adminService.getTrend(14)).thenThrow(new AppException(ErrorCode.INVALID_REQUEST));

        mockMvc.perform(get("/api/v1/admin/statistics/trend").param("days", "14")
                        .header("Authorization", bearer("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    void adminCoursesPassFiltersAndRejectBadStatus() throws Exception {
        when(adminService.getCourses(3L, CourseStaus.PUBLISHED, "java", "completionRate", 2, 5))
                .thenReturn(new PageResponse<>(List.of(), 2, 5, 0, 0));

        mockMvc.perform(get("/api/v1/admin/statistics/courses").param("categoryId", "3").param("status", "PUBLISHED")
                        .param("keyword", "java").param("sort", "completionRate").param("page", "2").param("size", "5")
                        .header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2));

        mockMvc.perform(get("/api/v1/admin/statistics/courses").param("status", "OPEN")
                        .header("Authorization", bearer("ADMIN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void teacherTrendUsesUserFromToken() throws Exception {
        when(teachingService.getTrend(USER_ID, 7, 183L)).thenReturn(new TeachingTrendResponse(7, "183",
                List.of(new TeachingTrendResponse.Point(LocalDate.of(2026, 12, 19), 1, 12))));

        mockMvc.perform(get("/api/v1/teaching-statistics/trend").param("days", "7").param("courseId", "183")
                        .header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.courseId").value("183"))
                .andExpect(jsonPath("$.data.points[0].date").value("2026-12-19"))
                .andExpect(jsonPath("$.data.points[0].completedLessons").value(12));
    }

    @Test
    void teacherStudentsPassFiltersAndForeignCourseIsNotFound() throws Exception {
        when(teachingService.getStudents(USER_ID, 183L, "an", ProgressStatus.NOT_STARTED, "progress", "asc", 1, 10))
                .thenReturn(new PageResponse<>(List.of(CourseStudentStatsResponse.builder()
                        .studentId("77").fullName("Trần An").enrolledAt(Instant.parse("2026-12-02T08:15:00Z"))
                        .progress(new BigDecimal("0.00")).progressStatus(ProgressStatus.NOT_STARTED).build()),
                        1, 10, 1, 1));

        mockMvc.perform(get("/api/v1/teaching-statistics/courses/183/students").param("keyword", "an")
                        .param("progress", "NOT_STARTED").param("sort", "progress").param("direction", "asc")
                        .header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].studentId").value("77"))
                .andExpect(jsonPath("$.data.content[0].progressStatus").value("NOT_STARTED"))
                .andExpect(jsonPath("$.data.content[0].lastActivityAt").doesNotExist());

        when(teachingService.getLessons(USER_ID, 500L)).thenThrow(new AppException(ErrorCode.COURSE_NOT_FOUND));
        mockMvc.perform(get("/api/v1/teaching-statistics/courses/500/lessons").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(2002));
    }

    @Test
    void badProgressOrCourseIdIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/teaching-statistics/courses/183/students").param("progress", "HALF")
                        .header("Authorization", bearer("TEACHER")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/teaching-statistics/courses/0/lessons").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(teachingService);
    }

    @Test
    void teacherLessonsReturnRates() throws Exception {
        when(teachingService.getLessons(USER_ID, 183L)).thenReturn(new CourseLessonStatsResponse("183", 0,
                List.of(CourseLessonStatsResponse.LessonRow.builder().lessonId("901").completedStudents(0).build())));

        mockMvc.perform(get("/api/v1/teaching-statistics/courses/183/lessons").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.students").value(0))
                .andExpect(jsonPath("$.data.lessons[0].completionRate").doesNotExist());
    }

    private static String bearer(String role) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(String.valueOf(USER_ID))
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .jwtID(UUID.randomUUID().toString())
                .claim("tokenType", TokenType.ACCESS_TOKEN.name())
                .claim("authorities", role)
                .build();
        JWSObject jws = new JWSObject(new JWSHeader(JWSAlgorithm.HS512), new Payload(claims.toJSONObject()));
        jws.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return "Bearer " + jws.serialize();
    }
}
