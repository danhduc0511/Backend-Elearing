package vn.elearning.backend_elearing.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Chuỗi Security riêng cho /actuator/prometheus: HTTP Basic với tài khoản monitoring.* trong cấu hình,
 * không dùng JWT vì access token hết hạn. Tài khoản người dùng của hệ thống không đọc được metric.
 */
@Configuration
public class MetricsSecurityConfig {

    static final String METRICS_PATH = "/actuator/prometheus";

    // Đứng trước chuỗi chung ở SecurityConfig
    @Bean
    @Order(1)
    public SecurityFilterChain metricsSecurityFilterChain(
            HttpSecurity http,
            PasswordEncoder passwordEncoder,
            @Value("${monitoring.username}") String username,
            @Value("${monitoring.password}") String password) throws Exception {
        // Chưa đặt mật khẩu thì không có tài khoản nào, mọi request nhận 401
        InMemoryUserDetailsManager users = new InMemoryUserDetailsManager();
        if (!password.isBlank()) {
            users.createUser(User.withUsername(username)
                    .password(passwordEncoder.encode(password))
                    .authorities("METRICS")
                    .build());
        }
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(passwordEncoder);

        return http
                .securityMatcher(METRICS_PATH)
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authenticationManager(new ProviderManager(provider))
                .authorizeHttpRequests(auth -> auth.anyRequest().hasAuthority("METRICS"))
                .httpBasic(Customizer.withDefaults())
                .build();
    }
}
