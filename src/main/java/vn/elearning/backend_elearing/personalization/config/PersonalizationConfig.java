package vn.elearning.backend_elearing.personalization.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class PersonalizationConfig {

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    // Đồng hồ theo giờ Việt Nam để tính "tuần này"; test truyền Clock.fixed
    @Bean
    public Clock personalizationClock() {
        return Clock.system(ZONE);
    }
}
