package com.orderpilot.inventory.event;

import com.orderpilot.inventory.config.InventoryKafkaConfig;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class InventoryEventPublisher {

    private static final int SEND_TIMEOUT_SECONDS = 5;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public InventoryEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void publishReserved(OrderEvent orderEvent) {
        publish("inventory.reserved", orderEvent, null);
    }

    public void publishFailed(OrderEvent orderEvent, String reason) {
        publish("inventory.failed", orderEvent, reason);
    }

    private void publish(String eventType, OrderEvent orderEvent, String reason) {
        List<InventoryEventPayload.Item> items = orderEvent.items().stream()
                .map(item -> new InventoryEventPayload.Item(item.productId(), item.quantity()))
                .toList();
        InventoryEventPayload payload = new InventoryEventPayload(
                UUID.randomUUID(),
                eventType,
                orderEvent.orderId(),
                orderEvent.totalAmount(),
                orderEvent.currency(),
                items,
                reason,
                Instant.now()
        );

        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize " + eventType + " event", ex);
        }

        try {
            kafkaTemplate.send(InventoryKafkaConfig.INVENTORY_EVENTS_TOPIC, orderEvent.orderId().toString(), json)
                    .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to publish " + eventType + " for order " + orderEvent.orderId(), ex);
        }
    }
}