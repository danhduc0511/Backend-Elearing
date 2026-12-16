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
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.auth.enums.TokenType;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm tra luật chặn /api/v1/admin/** trong SecurityConfig bằng access token thật (HS512).
 */
@WebMvcTest(controllers = AdminAccessSecurityTest.PingController.class)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class,
        AdminAccessSecurityTest.PingController.class})
@TestPropertySource(properties = "jwt.secret=" + AdminAccessSecurityTest.SECRET)
class AdminAccessSecurityTest {

    static final String SECRET =
            "test-secret-key-for-admin-security-test-must-be-at-least-64-bytes-long-0123456789";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    // Lớp main có @EnableJpaAuditing nên slice web cần bean này.
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @RestController
    static class PingController {
        @GetMapping("/api/v1/admin/ping")
        String adminPing() {
            return "admin";
        }

        @GetMapping("/api/v1/other/ping")
        String otherPing() {
            return "other";
        }
    }

    @Test
    void admin_canCallAdminApi() throws Exception {
        mockMvc.perform(get("/api/v1/admin/ping").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"STUDENT", "TEACHER"})
    void nonAdmin_getsForbiddenWithErrorBody(String role) throws Exception {
        mockMvc.perform(get("/api/v1/admin/ping").header("Authorization", bearer(role)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004))
                .andExpect(jsonPath("$.path").value("/api/v1/admin/ping"));
    }

    @Test
    void anonymous_getsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/admin/ping"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
    }

    @Test
    void nonAdmin_canStillCallOtherApis() throws Exception {
        mockMvc.perform(get("/api/v1/other/ping").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk());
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
