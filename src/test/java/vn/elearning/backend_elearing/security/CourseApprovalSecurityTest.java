package vn.elearning.backend_elearing.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.elearning.backend_elearing.admin.controller.AdminCourseController;
import vn.elearning.backend_elearing.admin.service.AdminCourseReviewService;
import vn.elearning.backend_elearing.auth.enums.TokenType;
import vn.elearning.backend_elearing.course.controller.CourseController;
import vn.elearning.backend_elearing.course.service.CourseReviewService;
import vn.elearning.backend_elearing.course.service.CourseService;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Luồng duyệt khóa học qua bộ lọc bảo mật thật: API admin chỉ cho ADMIN, API gửi duyệt cho người đăng nhập;
 * lỗi validate/sai kiểu tham số trả body ErrorResponse chuẩn.
 */
@WebMvcTest(controllers = {AdminCourseController.class, CourseController.class})
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class})
@TestPropertySource(properties = "jwt.secret=" + CourseApprovalSecurityTest.SECRET)
class CourseApprovalSecurityTest {

    static final String SECRET =
            "test-secret-key-for-course-approval-security-test-at-least-64-bytes-0123456789abcdef";
    private static final long USER_ID = 42L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminCourseReviewService adminCourseReviewService;
    @MockitoBean
    private CourseReviewService courseReviewService;
    @MockitoBean
    private CourseService courseService;
    @MockitoBean
    private UserDetailsService userDetailsService;
    // Lớp main có @EnableJpaAuditing nên slice web cần bean này.
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1/admin/courses/approvals, STUDENT",
            "GET, /api/v1/admin/courses/approvals, TEACHER",
            "POST, /api/v1/admin/courses/10/approve, TEACHER",
            "POST, /api/v1/admin/courses/10/reject, TEACHER",
            "GET, /api/v1/admin/courses/10/reviews, TEACHER"
    })
    void nonAdmin_isForbiddenFromAdminCourseApis(String method, String path, String role) throws Exception {
        mockMvc.perform(request(HttpMethod.valueOf(method), path).header("Authorization", bearer(role))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004));
        verifyNoInteractions(adminCourseReviewService);
    }

    @Test
    void anonymous_isUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/admin/courses/10/approve"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
        mockMvc.perform(post("/api/v1/courses/10/submit-review"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
        verifyNoInteractions(adminCourseReviewService, courseReviewService);
    }

    @Test
    void admin_approvesWithOwnIdFromToken() throws Exception {
        mockMvc.perform(post("/api/v1/admin/courses/10/approve").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
        verify(adminCourseReviewService).approve(USER_ID, 10L);
    }

    @Test
    void teacher_submitsWithOwnIdFromToken() throws Exception {
        mockMvc.perform(post("/api/v1/courses/10/submit-review").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk());
        verify(courseReviewService).submitForReview(10L, USER_ID);
    }

    @Test
    void reject_blankReasonReturnsStandardErrorBody() throws Exception {
        mockMvc.perform(post("/api/v1/admin/courses/10/reject").header("Authorization", bearer("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("Lý do từ chối không được để trống"))
                .andExpect(jsonPath("$.path").value("/api/v1/admin/courses/10/reject"));
        verify(adminCourseReviewService, never()).reject(any(), any(), any());
    }

    @Test
    void approve_nonPositiveIdReturnsStandardErrorBody() throws Exception {
        mockMvc.perform(post("/api/v1/admin/courses/0/approve").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").exists());
        verify(adminCourseReviewService, never()).approve(any(), any());
    }

    @Test
    void approvals_invalidStatusReturnsInvalidRequest() throws Exception {
        mockMvc.perform(get("/api/v1/admin/courses/approvals").param("status", "OPEN")
                        .header("Authorization", bearer("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1002));
        verifyNoInteractions(adminCourseReviewService);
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
