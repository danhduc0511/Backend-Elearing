package vn.elearning.backend_elearing.ratelimit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Chọn nhóm, chọn chủ thể, header và body 429 của RateLimitFilter. */
class RateLimitFilterTest {

    private static final RateLimitProperties.Policy AUTH = new RateLimitProperties.Policy("auth",
            List.of("POST /api/v1/auth/login"), RateLimitProperties.KeyBy.IP, 5, 1, Duration.ofSeconds(12));
    private static final RateLimitProperties.Policy AI = new RateLimitProperties.Policy("ai",
            List.of("POST /api/v1/mistakes/*/explain"), RateLimitProperties.KeyBy.USER, 5, 1, Duration.ofSeconds(6));
    private static final RateLimitProperties.Policy DEFAULT = new RateLimitProperties.Policy("default",
            List.of("/api/v1/**"), RateLimitProperties.KeyBy.USER, 60, 10, Duration.ofSeconds(1));

    private final TokenBucketRateLimiter limiter = mock(TokenBucketRateLimiter.class);

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void picksFirstMatchingPolicy_byMethodAndPath() {
        RateLimitFilter filter = filter(false);
        assertThat(filter.match(request("POST", "/api/v1/auth/login"))).isEqualTo(AUTH);
        // GET cùng đường dẫn không thuộc nhóm auth
        assertThat(filter.match(request("GET", "/api/v1/auth/login"))).isEqualTo(DEFAULT);
        assertThat(filter.match(request("POST", "/api/v1/mistakes/42/explain"))).isEqualTo(AI);
        assertThat(filter.match(request("GET", "/api/v1/courses"))).isEqualTo(DEFAULT);
        assertThat(filter.match(request("GET", "/swagger-ui/index.html"))).isNull();
    }

    @Test
    void subject_isUserIdWhenAuthenticated_otherwiseIp() {
        RateLimitFilter filter = filter(false);
        MockHttpServletRequest request = request("GET", "/api/v1/courses");
        request.setRemoteAddr("10.0.0.5");
        assertThat(filter.subject(request, DEFAULT)).isEqualTo("ip:10.0.0.5");

        authenticate("12");
        assertThat(filter.subject(request, DEFAULT)).isEqualTo("u:12");
        // Nhóm theo IP vẫn dùng IP dù đã đăng nhập
        assertThat(filter.subject(request, AUTH)).isEqualTo("ip:10.0.0.5");
    }

    @Test
    void forwardedFor_isIgnoredUnlessTrusted() {
        MockHttpServletRequest request = request("POST", "/api/v1/auth/login");
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "203.0.113.7, 10.0.0.1");

        assertThat(filter(false).subject(request, AUTH)).isEqualTo("ip:10.0.0.5");
        assertThat(filter(true).subject(request, AUTH)).isEqualTo("ip:203.0.113.7");
    }

    @Test
    void allowedRequest_passesWithRateLimitHeaders() throws Exception {
        when(limiter.tryConsume(eq(AUTH), anyString())).thenReturn(new RateLimitResult(true, 4, 0));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(false).doFilter(request("POST", "/api/v1/auth/login"), response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getHeader(RateLimitFilter.LIMIT_HEADER)).isEqualTo("5");
        assertThat(response.getHeader(RateLimitFilter.REMAINING_HEADER)).isEqualTo("4");
    }

    @Test
    void emptyBucket_returns429WithRetryAfterAndErrorBody() throws Exception {
        when(limiter.tryConsume(eq(AUTH), anyString())).thenReturn(new RateLimitResult(false, 0, 11_200));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(false).doFilter(request("POST", "/api/v1/auth/login"), response, chain);

        assertThat(chain.getRequest()).isNull();
        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("12");
        assertThat(response.getHeader(RateLimitFilter.REMAINING_HEADER)).isEqualTo("0");
        assertThat(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
                .contains("\"code\":1013")
                .contains("\"error\":\"Too Many Requests\"")
                .contains("\"path\":\"/api/v1/auth/login\"")
                .contains("Bạn gửi yêu cầu quá nhanh");
    }

    @Test
    void redisSkipped_passesWithoutHeaders() throws Exception {
        when(limiter.tryConsume(any(), anyString())).thenReturn(RateLimitResult.SKIPPED);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(false).doFilter(request("GET", "/api/v1/courses"), response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getHeader(RateLimitFilter.LIMIT_HEADER)).isNull();
    }

    @Test
    void optionsAndUnmatchedPaths_areNotLimited() throws Exception {
        filter(false).doFilter(request("OPTIONS", "/api/v1/courses"), new MockHttpServletResponse(), new MockFilterChain());
        filter(false).doFilter(request("GET", "/swagger-ui/index.html"), new MockHttpServletResponse(), new MockFilterChain());
        verifyNoInteractions(limiter);
    }

    @Test
    void authenticatedRequest_usesUserKey() throws Exception {
        when(limiter.tryConsume(any(), anyString())).thenReturn(new RateLimitResult(true, 59, 0));
        authenticate("7");

        filter(false).doFilter(request("GET", "/api/v1/courses"), new MockHttpServletResponse(), new MockFilterChain());

        verify(limiter).tryConsume(DEFAULT, "u:7");
    }

    private RateLimitFilter filter(boolean trustForwardedFor) {
        return new RateLimitFilter(limiter,
                new RateLimitProperties(true, trustForwardedFor, List.of(AUTH, AI, DEFAULT)));
    }

    private static MockHttpServletRequest request(String method, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRemoteAddr("10.0.0.5");
        return request;
    }

    private static void authenticate(String userId) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject(userId).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
