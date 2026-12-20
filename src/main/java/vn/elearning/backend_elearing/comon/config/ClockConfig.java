package vn.elearning.backend_elearing.comon.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ClockConfig {

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    // Đồng hồ theo giờ Việt Nam cho thống kê và tự học; test truyền Clock.fixed
    @Bean
    public Clock clock() {
        return Clock.system(ZONE);
    }
}
