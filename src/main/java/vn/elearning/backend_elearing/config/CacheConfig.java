package vn.elearning.backend_elearing.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.BatchStrategies;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.Map;

// Lưu ý khi gắn @Cacheable: giá trị trả về phải là DTO/record hoặc collection thường (ArrayList...).
// List.of()/toList() hay LocalDateTime đứng riêng là lớp final, không được lưu kèm @class nên đọc lại sẽ lỗi.
@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory,
                                   GenericJacksonJsonRedisSerializer redisJsonSerializer) {
        RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(10))
                .computePrefixWith(cacheName -> "elearning:" + cacheName + "::")
                .serializeKeysWith(SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(SerializationPair.fromSerializer(redisJsonSerializer))
                .disableCachingNullValues();

        // Thời hạn riêng: danh sách đổi thường hơn chi tiết, danh mục gần như không đổi
        Map<String, RedisCacheConfiguration> perCache = Map.of(
                CacheNames.COURSE_LIST, defaults.entryTtl(Duration.ofMinutes(5)),
                CacheNames.COURSE_DETAIL, defaults.entryTtl(Duration.ofMinutes(30)),
                CacheNames.CATEGORIES, defaults.entryTtl(Duration.ofHours(1)));

        // Xóa hàng loạt (allEntries) bằng SCAN thay vì KEYS để không chặn Redis
        RedisCacheWriter writer = RedisCacheWriter.nonLockingRedisCacheWriter(
                connectionFactory, BatchStrategies.scan(1000));

        return RedisCacheManager.builder(writer)
                .cacheDefaults(defaults)
                .withInitialCacheConfigurations(perCache)
                // Ghi/xóa cache chỉ chạy sau khi transaction commit, tránh đọc lại dữ liệu cũ
                .transactionAware()
                .build();
    }
}
