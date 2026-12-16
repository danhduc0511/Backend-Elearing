package vn.elearning.backend_elearing.comon.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestLoggingFilterTest {

    private final RequestLoggingFilter filter = new RequestLoggingFilter();
    private final Logger logger = (Logger) LoggerFactory.getLogger(RequestLoggingFilter.LOGGER_NAME);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attach() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detach() {
        logger.detachAppender(appender);
        MDC.clear();
    }

    @Test
    void logsOneLineWithRequestIdHeaderAndNoQueryString() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/courses/5");
        request.setQueryString("keyword=secret@mail.vn");
        request.setRemoteAddr("203.0.113.7");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> idInsideChain = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> {
            idInsideChain.set(MDC.get(RequestLoggingFilter.MDC_REQUEST_ID));
            ((HttpServletResponse) res).setStatus(200);
        });

        String requestId = response.getHeader(RequestLoggingFilter.REQUEST_ID_HEADER);
        assertThat(requestId).matches("[0-9a-f]{12}");
        assertThat(idInsideChain.get()).isEqualTo(requestId);
        assertThat(appender.list).hasSize(1);
        ILoggingEvent event = appender.list.get(0);
        assertThat(event.getLevel()).isEqualTo(Level.INFO);
        assertThat(event.getFormattedMessage())
                .matches("GET /api/v1/courses/5 200 \\d+ms ip=203\\.0\\.113\\.7")
                .doesNotContain("secret");
        assertThat(event.getMDCPropertyMap()).containsEntry(RequestLoggingFilter.MDC_REQUEST_ID, requestId);
    }

    @Test
    void clearsMdcAfterRequest() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/x"), new MockHttpServletResponse(),
                (req, res) -> MDC.put(RequestLoggingFilter.MDC_USER_ID, "12"));

        assertThat(appender.list.get(0).getMDCPropertyMap()).containsEntry(RequestLoggingFilter.MDC_USER_ID, "12");
        assertThat(MDC.get(RequestLoggingFilter.MDC_REQUEST_ID)).isNull();
        assertThat(MDC.get(RequestLoggingFilter.MDC_USER_ID)).isNull();
    }

    @Test
    void ignoresClientSuppliedRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/x");
        request.addHeader(RequestLoggingFilter.REQUEST_ID_HEADER, "forged-id");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(response.getHeader(RequestLoggingFilter.REQUEST_ID_HEADER)).isNotEqualTo("forged-id");
    }

    @Test
    void serverErrorIsWarn() throws Exception {
        filter.doFilter(new MockHttpServletRequest("POST", "/api/v1/auth/login"), new MockHttpServletResponse(),
                (req, res) -> ((HttpServletResponse) res).setStatus(503));

        assertThat(appender.list.get(0).getLevel()).isEqualTo(Level.WARN);
        assertThat(appender.list.get(0).getFormattedMessage()).startsWith("POST /api/v1/auth/login 503 ");
    }

    @Test
    void slowRequestIsWarn() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/x"), new MockHttpServletResponse(),
                (req, res) -> sleep(RequestLoggingFilter.SLOW_MS + 50));

        assertThat(appender.list.get(0).getLevel()).isEqualTo(Level.WARN);
        assertThat(appender.list.get(0).getFormattedMessage()).startsWith("GET /api/v1/x 200 ");
    }

    @Test
    void unhandledExceptionIsLoggedAs500AndRethrown() {
        FilterChain failing = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/x"),
                new MockHttpServletResponse(), failing)).isInstanceOf(IllegalStateException.class);
        assertThat(appender.list.get(0).getLevel()).isEqualTo(Level.WARN);
        assertThat(appender.list.get(0).getFormattedMessage()).startsWith("GET /api/v1/x 500 ");
        assertThat(MDC.get(RequestLoggingFilter.MDC_REQUEST_ID)).isNull();
    }

    @Test
    void usesFirstForwardedIp() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/x");
        request.addHeader("X-Forwarded-For", "198.51.100.9, 10.0.0.1");

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> { });

        assertThat(appender.list.get(0).getFormattedMessage()).endsWith("ip=198.51.100.9");
    }

    @Test
    void skipsSwaggerActuatorAndPreflight() throws Exception {
        for (MockHttpServletRequest request : new MockHttpServletRequest[]{
                new MockHttpServletRequest("GET", "/swagger-ui/index.html"),
                new MockHttpServletRequest("GET", "/swagger-ui.html"),
                new MockHttpServletRequest("GET", "/api-docs/swagger-config"),
                new MockHttpServletRequest("GET", "/actuator/health"),
                new MockHttpServletRequest("OPTIONS", "/api/v1/courses")}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request, response, (req, res) -> { });
            assertThat(response.getHeader(RequestLoggingFilter.REQUEST_ID_HEADER)).isNull();
        }

        assertThat(appender.list).isEmpty();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
