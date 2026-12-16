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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.auth.enums.TokenType;
import vn.elearning.backend_elearing.comon.logging.RequestLoggingFilter;
import vn.elearning.backend_elearing.ratelimit.RateLimitConfig;
import vn.elearning.backend_elearing.ratelimit.RateLimitFilter;
import vn.elearning.backend_elearing.ratelimit.RateLimitProperties;
import vn.elearning.backend_elearing.ratelimit.RateLimitResult;
import vn.elearning.backend_elearing.ratelimit.TokenBucketRateLimiter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * RateLimitFilter trong chuỗi Security thật, nhóm giới hạn đọc từ application.yaml.
 * Redis được thay bằng limiter giả lập.
 */
@WebMvcTest(controllers = RateLimitSecurityTest.StubController.class)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class,
        AllowAllUserAccessChecker.class, RequestLoggingFilter.class, RateLimitConfig.class,
        RateLimitSecurityTest.StubController.class})
@TestPropertySource(properties = "jwt.secret=" + RateLimitSecurityTest.SECRET)
class RateLimitSecurityTest {

    static final String SECRET =
            "test-secret-key-for-rate-limit-security-test-must-be-64-bytes-long-0123456789abcdef";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenBucketRateLimiter limiter;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    private final Logger logger = (Logger) LoggerFactory.getLogger("http-access");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @RestController
    static class StubController {
        @PostMapping("/api/v1/auth/login")
        String login() {
            return "token";
        }

        @GetMapping("/api/v1/courses/mine")
        String courses() {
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
    void sixthLoginInARow_isRejectedWith429_andStillLogged() throws Exception {
        RateLimitResult ok = new RateLimitResult(true, 0, 0);
        when(limiter.tryConsume(any(), anyString()))
                .thenReturn(ok, ok, ok, ok, ok, new RateLimitResult(false, 0, 11_000));

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")).andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/v1/auth/login"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "11"))
                .andExpect(header().string(RateLimitFilter.LIMIT_HEADER, "5"))
                .andExpect(jsonPath("$.code").value(1013));

        // Nhóm auth (từ application.yaml), tính theo IP
        verify(limiter, org.mockito.Mockito.times(6))
                .tryConsume(argThat(policy -> policy.name().equals("auth")), eq("ip:127.0.0.1"));
        assertThat(appender.list).last()
                .extracting(ILoggingEvent::getFormattedMessage)
                .asString().startsWith("POST /api/v1/auth/login 429 ");
    }

    @Test
    void authenticatedRequest_isLimitedByUserId() throws Exception {
        when(limiter.tryConsume(any(), anyString())).thenReturn(new RateLimitResult(true, 59, 0));

        mockMvc.perform(get("/api/v1/courses/mine").header("Authorization", bearer(12L)))
                .andExpect(status().isOk())
                .andExpect(header().string(RateLimitFilter.REMAINING_HEADER, "59"));

        verify(limiter).tryConsume(argThat((RateLimitProperties.Policy p) -> p.name().equals("default")), eq("u:12"));
    }

    @Test
    void invalidToken_isRejectedBeforeRateLimit() throws Exception {
        mockMvc.perform(get("/api/v1/courses/mine").header("Authorization", "Bearer bad"))
                .andExpect(status().isUnauthorized());

        org.mockito.Mockito.verifyNoInteractions(limiter);
    }

    @Test
    void rateLimitHeadersAreExposedToBrowser() throws Exception {
        when(limiter.tryConsume(any(), anyString())).thenReturn(new RateLimitResult(true, 59, 0));

        mockMvc.perform(get("/api/v1/courses/mine")
                        .header("Origin", "http://localhost:5173")
                        .header("Authorization", bearer(12L)))
                .andExpect(header().string("Access-Control-Expose-Headers",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("Retry-After"),
                                org.hamcrest.Matchers.containsString(RateLimitFilter.REMAINING_HEADER))));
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
