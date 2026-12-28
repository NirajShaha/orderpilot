package com.orderpilot.notification.event;

import com.orderpilot.notification.config.NotificationRabbitConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class NotificationEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public NotificationEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishSend(UUID notificationId) {
        rabbitTemplate.convertAndSend(
                NotificationRabbitConfig.EXCHANGE,
                NotificationRabbitConfig.SEND_ROUTING_KEY,
                notificationId.toString()
        );
    }

    public void publishRetry(UUID notificationId) {
        rabbitTemplate.convertAndSend(
                NotificationRabbitConfig.EXCHANGE,
                NotificationRabbitConfig.RETRY_ROUTING_KEY,
                notificationId.toString()
        );
    }
}