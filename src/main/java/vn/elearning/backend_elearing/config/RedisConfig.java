package vn.elearning.backend_elearing.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

import java.time.Duration;

@Configuration
public class RedisConfig {

    @Value("${spring.data.redis.host:localhost}")
    private String host;

    @Value("${spring.data.redis.port:6379}")
    private Integer port;

    @Value("${spring.data.redis.username:default}")
    private String username;

    @Value("${spring.data.redis.password:}")
    private String password;

    @Value("${spring.data.redis.ssl.enabled:false}")
    private boolean sslEnabled;

    // Quản lý thông tin cấu hình và tạo kết nối (Non-blocking qua Netty) tới Redis Server
    @Bean
    LettuceConnectionFactory lettuceConnectionFactory() {
        RedisStandaloneConfiguration redisConfig = new RedisStandaloneConfiguration(host, port);
        if (username != null && !username.isEmpty()) {
            redisConfig.setUsername(username);
        }
        if (password != null && !password.isEmpty()) {
            redisConfig.setPassword(password);
        }

        LettuceClientConfiguration.LettuceClientConfigurationBuilder builder = LettuceClientConfiguration.builder()
                .commandTimeout(Duration.ofSeconds(2))
                .shutdownTimeout(Duration.ofMillis(100));

        if (sslEnabled) {
            builder.useSsl();
        }

        return new LettuceConnectionFactory(redisConfig, builder.build());
    }

    // Cung cấp công cụ thao tác dữ liệu (đọc/ghi) với Redis và tự động chuyển đổi Object sang JSON
    @Bean
    RedisTemplate<String, Object> redisTemplate(GenericJacksonJsonRedisSerializer redisJsonSerializer) {
        RedisTemplate<String, Object> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(lettuceConnectionFactory());

        // Serialize Key và HashKey dạng String thân thiện
        redisTemplate.setKeySerializer(new StringRedisSerializer());
        redisTemplate.setHashKeySerializer(new StringRedisSerializer());

        // Serialize Value và HashValue dạng JSON
        redisTemplate.setValueSerializer(redisJsonSerializer);
        redisTemplate.setHashValueSerializer(redisJsonSerializer);

        return redisTemplate;
    }

    // Serializer JSON dùng chung cho RedisTemplate và cache (kế thừa cấu hình JsonMapper của Spring Boot 4),
    // lưu kèm trường @class để đọc ra đúng DTO thay vì LinkedHashMap
    @Bean
    GenericJacksonJsonRedisSerializer redisJsonSerializer(JsonMapper jsonMapper) {
        return GenericJacksonJsonRedisSerializer
                .builder(jsonMapper::rebuild)
                .enableDefaultTyping(cacheTypeValidator())
                .enableSpringCacheNullValueSupport()
                .build();
    }

    // Chỉ cho phép dựng lại lớp của dự án và kiểu chuẩn của Java từ @class,
    // tránh lỗ hổng deserialize lớp tùy ý nếu dữ liệu trong Redis bị chèn
    private static PolymorphicTypeValidator cacheTypeValidator() {
        return BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("vn.elearning.backend_elearing.")
                .allowIfSubType("java.util.")
                .allowIfSubType("java.time.")
                .allowIfSubType("java.math.")
                .allowIfSubType("java.lang.")
                .build();
    }
}
