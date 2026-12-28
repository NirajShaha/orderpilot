package com.orderpilot.notification.event;

import com.orderpilot.notification.service.NotificationService;
import com.orderpilot.notification.service.NotificationView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class OrderEventNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventNotificationListener.class);

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;
    private final NotificationEventPublisher eventPublisher;

    public OrderEventNotificationListener(ObjectMapper objectMapper,
                                          NotificationService notificationService,
                                          NotificationEventPublisher eventPublisher) {
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
    }

    @KafkaListener(topics = "order-events", groupId = "${spring.kafka.consumer.group-id}")
    public void onOrderEvent(String payload) {
        OrderEvent event;
        try {
            event = objectMapper.readValue(payload, OrderEvent.class);
        } catch (Exception ex) {
            log.error("Ignoring unreadable order event: {}", ex.getMessage());
            return;
        }

        if (!"order.confirmed".equals(event.eventType()) && !"order.cancelled".equals(event.eventType())) {
            log.debug("Ignoring order event type {}", event.eventType());
            return;
        }

        NotificationView created = notificationService.createFromOrderEvent(event);
        if (created == null) {
            log.info("Notification already exists for order {} event {}", event.orderId(), event.eventType());
            return;
        }

        eventPublisher.publishSend(created.id());
        log.info("Queued notification {} for order {} ({})", created.id(), event.orderId(), event.eventType());
    }
}