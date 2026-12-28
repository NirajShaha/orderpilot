package com.orderpilot.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class NotificationRabbitConfig {

    public static final String EXCHANGE = "notification.exchange";
    public static final String SEND_QUEUE = "notification.send.queue";
    public static final String SEND_ROUTING_KEY = "notification.send";
    public static final String RETRY_QUEUE = "notification.retry.queue";
    public static final String RETRY_ROUTING_KEY = "notification.retry";
    public static final String DLX = "notification.dlx";
    public static final String DLQ = "notification.dlq";
    public static final String DLQ_ROUTING_KEY = "notification.dead";

    @Bean
    DirectExchange notificationExchange() {
        return ExchangeBuilder.directExchange(EXCHANGE).durable(true).build();
    }

    @Bean
    DirectExchange notificationDlx() {
        return ExchangeBuilder.directExchange(DLX).durable(true).build();
    }

    @Bean
    Queue notificationSendQueue() {
        return QueueBuilder.durable(SEND_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    Queue notificationRetryQueue(@Value("${app.notification.retry-delay-ms}") long retryDelayMs) {
        return QueueBuilder.durable(RETRY_QUEUE)
                .withArgument("x-message-ttl", Math.toIntExact(retryDelayMs))
                .withArgument("x-dead-letter-exchange", EXCHANGE)
                .withArgument("x-dead-letter-routing-key", SEND_ROUTING_KEY)
                .build();
    }

    @Bean
    Queue notificationDlq() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    Binding notificationSendBinding(@Qualifier("notificationSendQueue") Queue queue,
                                    @Qualifier("notificationExchange") DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(SEND_ROUTING_KEY);
    }

    @Bean
    Binding notificationRetryBinding(@Qualifier("notificationRetryQueue") Queue queue,
                                     @Qualifier("notificationExchange") DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(RETRY_ROUTING_KEY);
    }

    @Bean
    Binding notificationDlqBinding(@Qualifier("notificationDlq") Queue queue,
                                   @Qualifier("notificationDlx") DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(DLQ_ROUTING_KEY);
    }
}