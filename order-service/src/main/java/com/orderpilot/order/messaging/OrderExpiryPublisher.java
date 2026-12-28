package com.orderpilot.order.messaging;

import com.orderpilot.order.config.OrderExpiryRabbitConfig;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class OrderExpiryPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final long expiryDelayMs;

    public OrderExpiryPublisher(RabbitTemplate rabbitTemplate,
                                @Value("${app.order.expiry-delay-ms}") long expiryDelayMs) {
        this.rabbitTemplate = rabbitTemplate;
        this.expiryDelayMs = expiryDelayMs;
    }

    public void scheduleExpiry(UUID orderId) {
        MessagePostProcessor messagePostProcessor = message -> {
            message.getMessageProperties().setExpiration(Long.toString(expiryDelayMs));
            message.getMessageProperties().setContentType("text/plain");
            return message;
        };

        rabbitTemplate.convertAndSend(
                OrderExpiryRabbitConfig.EXCHANGE,
                OrderExpiryRabbitConfig.DELAY_ROUTING_KEY,
                orderId.toString(),
                messagePostProcessor
        );
    }
}