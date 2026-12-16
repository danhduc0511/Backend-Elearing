package vn.elearning.backend_elearing.security;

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
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.elearning.backend_elearing.ai.controller.CourseAssistantController;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantStarterResponse;
import vn.elearning.backend_elearing.ai.service.CourseAssistantService;
import vn.elearning.backend_elearing.auth.enums.TokenType;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm tra luật chỉ cho STUDENT gọi /api/v1/ai/course-assistant/** bằng access token thật (HS512).
 */
@WebMvcTest(controllers = CourseAssistantController.class)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class})
@TestPropertySource(properties = "jwt.secret=" + CourseAssistantSecurityTest.SECRET)
class CourseAssistantSecurityTest {

    static final String SECRET =
            "test-secret-key-for-course-assistant-security-test-at-least-64-bytes-long-0123456789";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CourseAssistantService courseAssistantService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    // Lớp main có @EnableJpaAuditing nên slice web cần bean này.
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @Test
    void student_canOpenAssistant() throws Exception {
        when(courseAssistantService.starter(1L)).thenReturn(new CourseAssistantStarterResponse("Chào bạn", List.of()));

        mockMvc.perform(get("/api/v1/ai/course-assistant/starter").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.greeting").value("Chào bạn"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TEACHER", "ADMIN"})
    void otherRoles_getForbidden(String role) throws Exception {
        mockMvc.perform(post("/api/v1/ai/course-assistant/chat")
                        .header("Authorization", bearer(role))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"Java\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004));

        verifyNoInteractions(courseAssistantService);
    }

    @Test
    void anonymous_getsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/ai/course-assistant/starter"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));

        verifyNoInteractions(courseAssistantService);
    }

    private static String bearer(String role) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("1")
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
