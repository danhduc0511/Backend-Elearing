package vn.elearning.backend_elearing.security;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Chỉ tài khoản monitoring.* đọc được /actuator/prometheus; tài khoản đó không vào được API khác.
 */
@WebMvcTest(controllers = MetricsSecurityTest.StubController.class)
@Import({SecurityConfig.class, MetricsSecurityConfig.class, CustomAccessDeniedHandler.class,
        CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class, MetricsSecurityTest.StubController.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-metrics-security-test-must-be-64-bytes-long-0123456789",
        "monitoring.username=prometheus",
        "monitoring.password=metrics-test-password",
        "rate-limit.enabled=false"
})
class MetricsSecurityTest {

    private static final String METRICS = "/actuator/prometheus";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @RestController
    static class StubController {
        @GetMapping(METRICS)
        String metrics() {
            return "metrics";
        }

        @GetMapping("/api/v1/other/ping")
        String other() {
            return "other";
        }
    }

    @Test
    void monitoringAccount_canReadMetrics() throws Exception {
        mockMvc.perform(get(METRICS).header("Authorization", basic("prometheus", "metrics-test-password")))
                .andExpect(status().isOk());
    }

    @Test
    void anonymousOrWrongPassword_isRejected() throws Exception {
        mockMvc.perform(get(METRICS)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(METRICS).header("Authorization", basic("prometheus", "wrong")))
                .andExpect(status().isUnauthorized());
        // Không tra bảng users của hệ thống
        mockMvc.perform(get(METRICS).header("Authorization", basic("admin01@example.com", "any")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(userDetailsService);
    }

    @Test
    void monitoringAccount_cannotCallOtherApis() throws Exception {
        mockMvc.perform(get("/api/v1/other/ping").header("Authorization", basic("prometheus", "metrics-test-password")))
                .andExpect(status().isUnauthorized());
    }

    private static String basic(String username, String password) {
        return "Basic " + HttpHeaders.encodeBasicAuth(username, password, StandardCharsets.UTF_8);
    }

    @Nested
    @TestPropertySource(properties = "monitoring.password=")
    class WithoutPassword {

        @Test
        void nobodyCanReadMetrics() throws Exception {
            mockMvc.perform(get(METRICS).header("Authorization", basic("prometheus", "")))
                    .andExpect(status().isUnauthorized());
        }
    }
}
