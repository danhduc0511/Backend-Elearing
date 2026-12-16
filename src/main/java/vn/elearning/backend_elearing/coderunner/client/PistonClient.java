package vn.elearning.backend_elearing.coderunner.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.util.List;

// Gọi Piston; mọi lỗi kết nối, quá giờ, 4xx/5xx đều thành CODE_RUNNER_UNAVAILABLE (503)
@Slf4j
@Component
@RequiredArgsConstructor
public class PistonClient {

    private final RestClient pistonRestClient;

    public PistonExecuteResponse execute(PistonExecuteRequest request) {
        try {
            PistonExecuteResponse response = pistonRestClient.post()
                    .uri("/api/v2/execute")
                    .body(request)
                    .retrieve()
                    .body(PistonExecuteResponse.class);
            if (response == null || response.run() == null) {
                throw new AppException(ErrorCode.CODE_RUNNER_UNAVAILABLE);
            }
            return response;
        } catch (RestClientException e) {
            log.warn("Gọi Piston lỗi: {} {}", request.language(), e.getMessage());
            throw new AppException(ErrorCode.CODE_RUNNER_UNAVAILABLE);
        }
    }

    // Các gói đang cài trên Piston
    public List<PistonRuntime> runtimes() {
        try {
            List<PistonRuntime> runtimes = pistonRestClient.get()
                    .uri("/api/v2/runtimes")
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<PistonRuntime>>() {
                    });
            return runtimes == null ? List.of() : runtimes;
        } catch (RestClientException e) {
            log.warn("Lấy runtimes Piston lỗi: {}", e.getMessage());
            throw new AppException(ErrorCode.CODE_RUNNER_UNAVAILABLE);
        }
    }
}
