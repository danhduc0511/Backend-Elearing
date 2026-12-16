package vn.elearning.backend_elearing.comon.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.elearning.backend_elearing.comon.util.ClientIp;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Ghi một dòng log cho mỗi request API. Chạy ngoài cùng, trước Spring Security,
 * nên request bị 401/403 cũng được ghi. Không ghi query string, body hay header Authorization.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String MDC_REQUEST_ID = "requestId";
    public static final String MDC_USER_ID = "userId";
    static final String LOGGER_NAME = "http-access";
    static final long SLOW_MS = 1000;

    private static final Logger log = LoggerFactory.getLogger(LOGGER_NAME);
    private static final List<String> SKIPPED_PREFIXES =
            List.of("/swagger-ui", "/api-docs", "/actuator", "/favicon.ico");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.equals("/swagger-ui.html") || SKIPPED_PREFIXES.stream().anyMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // Luôn tự sinh, không nhận mã client gửi lên để tránh giả mạo
        String requestId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        MDC.put(MDC_REQUEST_ID, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);
        long start = System.nanoTime();
        boolean failed = false;
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException e) {
            failed = true;
            throw e;
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            // Lỗi chưa được xử lý sẽ thành 500 ở container dù response chưa kịp đặt mã
            int status = failed ? HttpServletResponse.SC_INTERNAL_SERVER_ERROR : response.getStatus();
            String line = "{} {} {} {}ms ip={}";
            Object[] args = {request.getMethod(), request.getRequestURI(), status, ms, ClientIp.of(request)};
            if (status >= 500 || ms > SLOW_MS) {
                log.warn(line, args);
            } else {
                log.info(line, args);
            }
            MDC.remove(MDC_USER_ID);
            MDC.remove(MDC_REQUEST_ID);
        }
    }
}
