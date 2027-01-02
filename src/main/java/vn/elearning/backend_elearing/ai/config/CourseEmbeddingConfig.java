package vn.elearning.backend_elearing.ai.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(CourseEmbeddingProperties.class)
public class CourseEmbeddingConfig {
}
