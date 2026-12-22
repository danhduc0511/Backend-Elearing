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
import vn.elearning.backend_elearing.analytics.dto.response.CourseRevenueResponse;
import vn.elearning.backend_elearing.analytics.dto.response.MoneyMetric;
import vn.elearning.backend_elearing.analytics.dto.response.PaidOrderResponse;
import vn.elearning.backend_elearing.analytics.dto.response.PeriodMetric;
import vn.elearning.backend_elearing.analytics.dto.response.RevenueOverviewResponse;
import vn.elearning.backend_elearing.analytics.service.RevenueStatisticsService;
import vn.elearning.backend_elearing.auth.enums.TokenType;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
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
 * API doanh thu của admin và giảng viên qua bộ lọc bảo mật thật.
 */
@WebMvcTest(controllers = {AdminRevenueController.class, TeachingRevenueController.class})
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class})
@TestPropertySource(properties = "jwt.secret=" + RevenueControllerTest.SECRET)
class RevenueControllerTest {

    static final String SECRET =
            "test-secret-key-for-revenue-controller-test-at-least-64-bytes-0123456789-abcdefgh";
    private static final long USER_ID = 42L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RevenueStatisticsService service;
    @MockitoBean
    private UserDetailsService userDetailsService;
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/admin/statistics/revenue/overview", "/api/v1/teaching-statistics/revenue/orders"})
    void anonymousIsUnauthorized(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"overview", "trend", "courses", "teachers", "orders"})
    void onlyAdminReadsSystemRevenue(String path) throws Exception {
        for (String role : List.of("TEACHER", "STUDENT")) {
            mockMvc.perform(get("/api/v1/admin/statistics/revenue/" + path).header("Authorization", bearer(role)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"overview", "trend", "courses", "orders"})
    void onlyTeacherReadsTeachingRevenue(String path) throws Exception {
        for (String role : List.of("ADMIN", "STUDENT")) {
            mockMvc.perform(get("/api/v1/teaching-statistics/revenue/" + path).header("Authorization", bearer(role)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @Test
    void adminOverviewReturnsWholeVnd() throws Exception {
        when(service.getOverview(30)).thenReturn(new RevenueOverviewResponse(30, LocalDate.of(2026, 11, 23),
                LocalDate.of(2026, 12, 22), new MoneyMetric(new BigDecimal("6240000"), BigDecimal.ZERO),
                new PeriodMetric(16, 0), new BigDecimal("6240000"), 16));

        mockMvc.perform(get("/api/v1/admin/statistics/revenue/overview").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.from").value("2026-11-23"))
                .andExpect(jsonPath("$.data.revenue.current").value(6240000))
                .andExpect(jsonPath("$.data.orders.current").value(16))
                .andExpect(jsonPath("$.data.totalRevenue").value(6240000));
    }

    @Test
    void adminFiltersArePassedAndBadIdsRejected() throws Exception {
        when(service.getCourses(7, "java", 13L, 2, 5)).thenReturn(new PageResponse<>(List.of(
                new CourseRevenueResponse("85", "Java", "13", "Cô Lan", 2, new BigDecimal("998000"))), 2, 5, 6, 2));

        mockMvc.perform(get("/api/v1/admin/statistics/revenue/courses").param("days", "7").param("keyword", "java")
                        .param("teacherId", "13").param("page", "2").param("size", "5")
                        .header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].revenue").value(998000));
        mockMvc.perform(get("/api/v1/admin/statistics/revenue/orders").param("courseId", "0")
                        .header("Authorization", bearer("ADMIN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void teacherIsTakenFromTokenAndForeignCourseIsNotFound() throws Exception {
        when(service.teachingOrders(USER_ID, 30, 85L, 1, 10)).thenReturn(new PageResponse<>(List.of(
                new PaidOrderResponse("EDU7K2Q9XPA", "85", "Java", "Trần An", "an@example.com",
                        new BigDecimal("499000"), Instant.parse("2026-12-21T09:05:00Z"))), 1, 10, 1, 1));
        when(service.teachingTrend(USER_ID, 30, 500L)).thenThrow(new AppException(ErrorCode.COURSE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/teaching-statistics/revenue/orders").param("courseId", "85")
                        .header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].code").value("EDU7K2Q9XPA"));
        mockMvc.perform(get("/api/v1/teaching-statistics/revenue/trend").param("courseId", "500")
                        .header("Authorization", bearer("TEACHER")))
                .andExpect(status().isNotFound());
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
