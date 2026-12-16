package vn.elearning.backend_elearing.security;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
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
import vn.elearning.backend_elearing.comon.logging.RequestLoggingFilter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Log request qua chuỗi Security thật: có token thì log mang uid, bị 401 vẫn được ghi. */
@WebMvcTest(controllers = RequestLoggingSecurityTest.PingController.class)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class,
        AllowAllUserAccessChecker.class, RequestLoggingFilter.class, RequestLoggingSecurityTest.PingController.class})
@TestPropertySource(properties = "jwt.secret=" + RequestLoggingSecurityTest.SECRET)
class RequestLoggingSecurityTest {

    static final String SECRET =
            "test-secret-key-for-request-logging-security-test-must-be-64-bytes-long-0123456789";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    private final Logger logger = (Logger) LoggerFactory.getLogger("http-access");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @RestController
    static class PingController {
        @GetMapping("/api/v1/other/ping")
        String ping() {
            return "ok";
        }
    }

    @BeforeEach
    void attach() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detach() {
        logger.detachAppender(appender);
    }

    @Test
    void authenticatedRequest_logsUserId() throws Exception {
        mockMvc.perform(get("/api/v1/other/ping").header("Authorization", bearer(12L)))
                .andExpect(status().isOk())
                .andExpect(header().exists(RequestLoggingFilter.REQUEST_ID_HEADER));

        assertThat(appender.list).hasSize(1);
        assertThat(appender.list.get(0).getFormattedMessage()).startsWith("GET /api/v1/other/ping 200 ");
        assertThat(appender.list.get(0).getMDCPropertyMap())
                .containsEntry(RequestLoggingFilter.MDC_USER_ID, "12")
                .containsKey(RequestLoggingFilter.MDC_REQUEST_ID);
    }

    @Test
    void unauthorizedRequest_isStillLoggedWithoutUserId() throws Exception {
        mockMvc.perform(get("/api/v1/other/ping"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(RequestLoggingFilter.REQUEST_ID_HEADER));

        assertThat(appender.list).hasSize(1);
        assertThat(appender.list.get(0).getFormattedMessage()).startsWith("GET /api/v1/other/ping 401 ");
        assertThat(appender.list.get(0).getMDCPropertyMap()).doesNotContainKey(RequestLoggingFilter.MDC_USER_ID);
    }

    @Test
    void requestIdHeaderIsExposedToBrowser() throws Exception {
        mockMvc.perform(get("/api/v1/other/ping")
                        .header("Origin", "http://localhost:5173")
                        .header("Authorization", bearer(12L)))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Expose-Headers",
                        org.hamcrest.Matchers.containsString(RequestLoggingFilter.REQUEST_ID_HEADER)));
    }

    private static String bearer(Long userId) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .jwtID(UUID.randomUUID().toString())
                .claim("tokenType", TokenType.ACCESS_TOKEN.name())
                .claim("authorities", "STUDENT")
                .build();
        JWSObject jws = new JWSObject(new JWSHeader(JWSAlgorithm.HS512), new Payload(claims.toJSONObject()));
        jws.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return "Bearer " + jws.serialize();
    }
}
