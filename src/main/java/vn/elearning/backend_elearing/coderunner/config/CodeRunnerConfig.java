package vn.elearning.backend_elearing.coderunner.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
@EnableConfigurationProperties(CodeRunnerProperties.class)
public class CodeRunnerConfig {

    @Bean
    public RestClient pistonRestClient(CodeRunnerProperties properties) {
        // HTTP/1.1: Piston (Node) trả 400 với yêu cầu nâng cấp h2c mà JDK HttpClient gửi mặc định
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.requestTimeout());
        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(factory)
                .build();
    }

    // Chạy song song các test của một lần chấm; virtual thread vì chỉ chờ HTTP
    @Bean(destroyMethod = "close")
    public ExecutorService codeRunnerExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
