package vn.elearning.backend_elearing.ai.config;

import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.template.TemplateRenderer;
import org.springframework.ai.template.ValidationMode;
import org.springframework.ai.template.st.StTemplateRenderer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class AiConfig {

    // ChatClient dùng chung: system mặc định nạp từ file
    @Bean
    public ChatClient chatClient(ChatClient.Builder builder,
                                 @Value("classpath:prompts/default-system.st") Resource defaultSystem,
                                 TemplateRenderer templateRenderer) {
        return builder
                .defaultSystem(defaultSystem)
                // Biến trong system/user dạng <ten_bien>
                .defaultTemplateRenderer(templateRenderer)
                // Ghi log prompt và response (mức DEBUG)
                .defaultAdvisors(new SimpleLoggerAdvisor())
                // Ép JSON ở cấp API nhà cung cấp
                .defaultAdvisors(AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT)
                .build();
    }

    // Biến dạng <ten_bien>, để { } trong mẫu JSON không bị hiểu là biến
    @Bean
    public TemplateRenderer templateRenderer() {
        return StTemplateRenderer.builder()
                .startDelimiterToken('<')
                .endDelimiterToken('>')
                // Thiếu biến thì báo lỗi ngay
                .validationMode(ValidationMode.THROW)
                .build();
    }
}
