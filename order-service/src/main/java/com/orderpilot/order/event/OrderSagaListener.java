package com.orderpilot.order.event;

import com.orderpilot.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class OrderSagaListener {

    private static final Logger log = LoggerFactory.getLogger(OrderSagaListener.class);

    private final ObjectMapper objectMapper;
    private final OrderService orderService;

    public OrderSagaListener(ObjectMapper objectMapper, OrderService orderService) {
        this.objectMapper = objectMapper;
        this.orderService = orderService;
    }

    @KafkaListener(topics = "inventory-events", groupId = "${spring.kafka.consumer.group-id}-inventory")
    public void onInventoryEvent(String payload) {
        InventoryEvent event;
        try {
            event = objectMapper.readValue(payload, InventoryEvent.class);
        } catch (Exception ex) {
            log.error("Ignoring unreadable inventory event: {}", ex.getMessage());
            return;
        }

        switch (event.eventType()) {
            case "inventory.reserved" -> orderService.onInventoryReserved(event.orderId());
            case "inventory.failed" -> orderService.onInventoryFailed(event.orderId());
            default -> log.debug("Ignoring inventory event type {}", event.eventType());
        }
    }

    @KafkaListener(topics = "payment-events", groupId = "${spring.kafka.consumer.group-id}-payment")
    public void onPaymentEvent(String payload) {
        PaymentEvent event;
        try {
            event = objectMapper.readValue(payload, PaymentEvent.class);
        } catch (Exception ex) {
            log.error("Ignoring unreadable payment event: {}", ex.getMessage());
            return;
        }

        switch (event.eventType()) {
            case "payment.succeeded" -> orderService.onPaymentSucceeded(event.orderId());
            case "payment.failed" -> orderService.onPaymentFailed(event.orderId());
            default -> log.debug("Ignoring payment event type {}", event.eventType());
        }
    }
}