package vn.elearning.backend_elearing.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Khai báo exchange, queue, binding cho thông báo.
 * <pre>
 * elearning.notification.exchange (direct)
 *   ├─ notification.inapp → elearning.notification.inapp.queue
 *   └─ notification.email → elearning.notification.email.queue
 * Lỗi quá số lần thử lại → elearning.notification.dlx → elearning.notification.dlq
 * </pre>
 * Thử lại cấu hình ở spring.rabbitmq.listener.simple.retry (application-dev.yaml).
 */
@Configuration
public class RabbitMQConfiguration {

    public static final String NOTIFICATION_EXCHANGE = "elearning.notification.exchange";
    public static final String INAPP_QUEUE = "elearning.notification.inapp.queue";
    public static final String EMAIL_QUEUE = "elearning.notification.email.queue";
    public static final String INAPP_ROUTING_KEY = "notification.inapp";
    public static final String EMAIL_ROUTING_KEY = "notification.email";

    public static final String DEAD_LETTER_EXCHANGE = "elearning.notification.dlx";
    public static final String DEAD_LETTER_QUEUE = "elearning.notification.dlq";
    public static final String DEAD_LETTER_ROUTING_KEY = "notification.dead";

    private static final String TRUSTED_PACKAGE = "vn.elearning.backend_elearing.notification.dto";

    @Bean
    DirectExchange notificationExchange() {
        return new DirectExchange(NOTIFICATION_EXCHANGE);
    }

    @Bean
    Queue inAppQueue() {
        return withDeadLetter(QueueBuilder.durable(INAPP_QUEUE)).build();
    }

    @Bean
    Queue emailQueue() {
        return withDeadLetter(QueueBuilder.durable(EMAIL_QUEUE)).build();
    }

    @Bean
    Binding inAppBinding(Queue inAppQueue, DirectExchange notificationExchange) {
        return BindingBuilder.bind(inAppQueue).to(notificationExchange).with(INAPP_ROUTING_KEY);
    }

    @Bean
    Binding emailBinding(Queue emailQueue, DirectExchange notificationExchange) {
        return BindingBuilder.bind(emailQueue).to(notificationExchange).with(EMAIL_ROUTING_KEY);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE);
    }

    @Bean
    Queue deadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding deadLetterBinding(Queue deadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(DEAD_LETTER_ROUTING_KEY);
    }

    /**
     * Message dạng JSON; Spring Boot gắn converter này vào RabbitTemplate và listener.
     * Chỉ tin class trong package dto của thông báo (chặn message giả mạo kiểu class khác).
     */
    @Bean
    MessageConverter notificationMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter(TRUSTED_PACKAGE);
        return converter;
    }

    private static QueueBuilder withDeadLetter(QueueBuilder builder) {
        return builder.deadLetterExchange(DEAD_LETTER_EXCHANGE).deadLetterRoutingKey(DEAD_LETTER_ROUTING_KEY);
    }
}
