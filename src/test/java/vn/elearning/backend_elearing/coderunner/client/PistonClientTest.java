package vn.elearning.backend_elearing.coderunner.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PistonClientTest {

    private MockRestServiceServer server;
    private PistonClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://piston");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new PistonClient(builder.build());
    }

    private static PistonExecuteRequest request() {
        return new PistonExecuteRequest("python", "3.12.0",
                List.of(new PistonExecuteRequest.PistonFile("main.py", "print(1)")), "", 10000L, 2000L, 1L, 1L);
    }

    @Test
    void execute_sendsSnakeCaseAndReadsRun() {
        server.expect(requestTo("http://piston/api/v2/execute"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.run_timeout").value(2000))
                .andExpect(jsonPath("$.files[0].name").value("main.py"))
                .andRespond(withSuccess("""
                        {"language":"python","version":"3.12.0","extra":1,
                         "run":{"stdout":"1\\n","stderr":"","code":0,"signal":null,"status":null,"wall_time":15}}""",
                        MediaType.APPLICATION_JSON));

        PistonExecuteResponse response = client.execute(request());

        assertThat(response.run().stdout()).isEqualTo("1\n");
        assertThat(response.run().wallTime()).isEqualTo(15L);
        assertThat(response.compile()).isNull();
        server.verify();
    }

    @Test
    void execute_serverErrorOrMissingRun_isUnavailable() {
        server.expect(requestTo("http://piston/api/v2/execute")).andRespond(withServerError());
        assertUnavailable();
        server.reset();
        server.expect(requestTo("http://piston/api/v2/execute"))
                .andRespond(withSuccess("{\"language\":\"python\"}", MediaType.APPLICATION_JSON));
        assertUnavailable();
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> client.execute(request()))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CODE_RUNNER_UNAVAILABLE));
    }
}
