package vn.elearning.backend_elearing.ratelimit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.server.PathContainer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import tools.jackson.databind.json.JsonMapper;
import vn.elearning.backend_elearing.comon.dto.ErrorResponse;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.util.ClientIp;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Giới hạn tần suất request theo Token Bucket. Chạy trong chuỗi Security, ngay sau khi token
 * được xác thực, nên biết userId. Hết token thì trả 429 kèm Retry-After.
 * Không là bean: SecurityConfig chỉ gắn khi có TokenBucketRateLimiter (rate-limit.enabled).
 */
public class RateLimitFilter extends OncePerRequestFilter {

    public static final String LIMIT_HEADER = "X-RateLimit-Limit";
    public static final String REMAINING_HEADER = "X-RateLimit-Remaining";

    private final TokenBucketRateLimiter limiter;
    private final boolean trustForwardedFor;
    private final List<CompiledPolicy> policies;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public RateLimitFilter(TokenBucketRateLimiter limiter, RateLimitProperties properties) {
        this.limiter = limiter;
        this.trustForwardedFor = properties.trustForwardedFor();
        this.policies = properties.policies().stream().map(CompiledPolicy::of).toList();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return HttpMethod.OPTIONS.matches(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        RateLimitProperties.Policy policy = match(request);
        if (policy == null) {
            chain.doFilter(request, response);
            return;
        }
        RateLimitResult result = limiter.tryConsume(policy, subject(request, policy));
        if (result.checked()) {
            response.setHeader(LIMIT_HEADER, Integer.toString(policy.capacity()));
            response.setHeader(REMAINING_HEADER, Long.toString(result.remaining()));
        }
        if (!result.allowed()) {
            reject(request, response, result);
            return;
        }
        chain.doFilter(request, response);
    }

    // Nhóm đầu tiên khớp phương thức và đường dẫn
    RateLimitProperties.Policy match(HttpServletRequest request) {
        PathContainer path = PathContainer.parsePath(
                request.getRequestURI().substring(request.getContextPath().length()));
        for (CompiledPolicy compiled : policies) {
            if (compiled.matches(request.getMethod(), path)) {
                return compiled.policy();
            }
        }
        return null;
    }

    // "u:<userId>" khi nhóm tính theo user và có token hợp lệ, còn lại "ip:<ip>"
    String subject(HttpServletRequest request, RateLimitProperties.Policy policy) {
        if (policy.by() == RateLimitProperties.KeyBy.USER) {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken jwt && jwt.getToken().getSubject() != null) {
                return "u:" + jwt.getToken().getSubject();
            }
        }
        return "ip:" + ClientIp.of(request, trustForwardedFor);
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, RateLimitResult result)
            throws IOException {
        ErrorCode errorCode = ErrorCode.TOO_MANY_REQUESTS;
        response.setStatus(errorCode.getStatus().value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(result.retryAfterSeconds()));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        ErrorResponse body = ErrorResponse.builder()
                .code(errorCode.getCode())
                .error(errorCode.getStatus().getReasonPhrase())
                .message(errorCode.getMessage())
                .timestamp(Instant.now())
                .path(request.getRequestURI())
                .build();
        response.getWriter().write(jsonMapper.writeValueAsString(body));
        response.flushBuffer();
    }

    // Một dòng paths: "POST /api/v1/auth/login" hoặc "/api/v1/**" (mọi phương thức)
    private record Route(String method, PathPattern pattern) {

        static Route parse(String spec) {
            String trimmed = spec.strip();
            int space = trimmed.indexOf(' ');
            String method = space > 0 ? trimmed.substring(0, space).toUpperCase() : null;
            String pattern = space > 0 ? trimmed.substring(space + 1).strip() : trimmed;
            return new Route(method, PathPatternParser.defaultInstance.parse(pattern));
        }

        boolean matches(String requestMethod, PathContainer path) {
            return (method == null || method.equalsIgnoreCase(requestMethod)) && pattern.matches(path);
        }
    }

    private record CompiledPolicy(RateLimitProperties.Policy policy, List<Route> routes) {

        static CompiledPolicy of(RateLimitProperties.Policy policy) {
            return new CompiledPolicy(policy, policy.paths().stream().map(Route::parse).toList());
        }

        boolean matches(String method, PathContainer path) {
            return routes.stream().anyMatch(route -> route.matches(method, path));
        }
    }
}
