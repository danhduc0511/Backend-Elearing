package vn.elearning.backend_elearing.security;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import vn.elearning.backend_elearing.auth.enums.TokenType;
import vn.elearning.backend_elearing.comon.logging.AuthenticatedUserMdcFilter;
import vn.elearning.backend_elearing.comon.logging.RequestLoggingFilter;
import vn.elearning.backend_elearing.ratelimit.RateLimitFilter;
import vn.elearning.backend_elearing.ratelimit.RateLimitProperties;
import vn.elearning.backend_elearing.ratelimit.TokenBucketRateLimiter;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration
@EnableMethodSecurity
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private final UserDetailsService userDetailsService;
    @Value("${jwt.secret}")
    private String secretKey;

    private final CustomAccessDeniedHandler customAccessDeniedHandler;

    private final CustomAuthenticationEntryPoint customAuthenticationEntryPoint;

    private final UserAccessChecker userAccessChecker;

    // Không có khi rate-limit.enabled=false hoặc trong test lát cắt không có Redis
    private final ObjectProvider<TokenBucketRateLimiter> rateLimiter;

    private final ObjectProvider<RateLimitProperties> rateLimitProperties;

    @Bean
    public PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception{
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                                .requestMatchers(
                                        "/swagger-ui.html", "/swagger-ui/**",
                                        "/api-docs", "/api-docs/**"
                                ).permitAll()
                                // Chỉ đăng nhập, đăng ký, quên mật khẩu và làm mới token (xác thực bằng cookie refresh token)
                                // không cần access token; mọi API còn lại bắt buộc Bearer token.
                                .requestMatchers(
                                        HttpMethod.POST,
                                        "/api/v1/auth/login",
                                        "/api/v1/auth/refresh",
                                        "/api/v1/auth/forgot-password",
                                        "/api/v1/auth/verify-otp",
                                        "/api/v1/auth/reset-password",
                                        "/api/v1/users/create"
                                ).permitAll()
                                // SePay gọi webhook từ máy chủ của họ, không có JWT; controller tự kiểm tra header "Apikey"
                                .requestMatchers(HttpMethod.POST, "/api/v1/payments/sepay/webhook").permitAll()
                                // Toàn bộ API quản trị chỉ dành cho tài khoản ADMIN; vai trò khác nhận 403.
                                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                                // Trợ lý AI tìm khóa học chỉ dành cho học viên
                                .requestMatchers("/api/v1/ai/course-assistant/**").hasRole("STUDENT")
                                // Tự học chỉ dành cho học viên
                                .requestMatchers("/api/v1/self-study/**").hasRole("STUDENT")
                                .anyRequest().authenticated()
                        )
                .exceptionHandling(ex -> ex.accessDeniedHandler(new CustomAccessDeniedHandler()))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(customAuthenticationEntryPoint)
                        .accessDeniedHandler(customAccessDeniedHandler)
                        .jwt(jwt -> jwt.decoder(jwtDecoder())
                                .jwtAuthenticationConverter(jwtAuthenticationConverter())))
                // Gắn userId của token vào log request (RequestLoggingFilter)
                .addFilterAfter(new AuthenticatedUserMdcFilter(), BearerTokenAuthenticationFilter.class)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        // Giới hạn tần suất request (Token Bucket trên Redis), chạy sau khi đã biết userId
        TokenBucketRateLimiter limiter = rateLimiter.getIfAvailable();
        RateLimitProperties limits = rateLimitProperties.getIfAvailable();
        if (limiter != null && limits != null) {
            http.addFilterAfter(new RateLimitFilter(limiter, limits), AuthenticatedUserMdcFilter.class);
        }
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // Các origin frontend được phép truy cập API từ trình duyệt.
        configuration.setAllowedOrigins(List.of(
                "http://localhost:3000",
                "http://localhost:5173",
                "https://elearning.vn"
        ));
        // Các phương thức HTTP được phép dùng trong yêu cầu cross-origin.
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        // Các header frontend được phép gửi, gồm Authorization để mang Bearer token.
        configuration.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "Accept",
                "X-Requested-With",
                "Origin"
        ));
        // Cho phép yêu cầu kèm credentials như cookie phiên đăng nhập.
        // Cho FE đọc được mã request để hiện kèm thông báo lỗi.
        // Cho FE đọc số request còn lại và thời gian phải chờ khi bị 429.
        configuration.setExposedHeaders(List.of(
                RequestLoggingFilter.REQUEST_ID_HEADER,
                RateLimitFilter.LIMIT_HEADER,
                RateLimitFilter.REMAINING_HEADER,
                "Retry-After"));
        configuration.setAllowCredentials(true);
        // Cache kết quả preflight tối đa 1 giờ (đơn vị: giây).
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // Áp dụng cấu hình CORS cho mọi đường dẫn API.
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config){
        return config.getAuthenticationManager();
    }

    @Bean
    public AuthenticationProvider authenticationProvider(){
        DaoAuthenticationProvider daoAuthenticationProvider=new DaoAuthenticationProvider(userDetailsService);
        daoAuthenticationProvider.setPasswordEncoder(passwordEncoder());
        return daoAuthenticationProvider;
    }

    @Bean
    public JwtDecoder jwtDecoder(){
        SecretKeySpec secretKeySpec = new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA512");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKeySpec)
                .macAlgorithm(MacAlgorithm.HS512)
                .build();
        // Chỉ chấp nhận access token làm Bearer; refresh token không được dùng để gọi API.
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(),
                jwt -> TokenType.ACCESS_TOKEN.name().equals(jwt.getClaimAsString("tokenType"))
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(new OAuth2Error(
                                "invalid_token", "An access token is required", null)),
                // Tài khoản bị khóa / xóa / đổi vai trò thì token cũ hết dùng được ngay
                new ActiveUserJwtValidator(userAccessChecker)
        ));
        return decoder;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter(){
        JwtGrantedAuthoritiesConverter jwtGrantedAuthoritiesConverter=new JwtGrantedAuthoritiesConverter();
        jwtGrantedAuthoritiesConverter.setAuthoritiesClaimName("authorities");
        jwtGrantedAuthoritiesConverter.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter jwtAuthenticationConverter = new JwtAuthenticationConverter();
        jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(jwtGrantedAuthoritiesConverter);
        return jwtAuthenticationConverter;
    }
}
