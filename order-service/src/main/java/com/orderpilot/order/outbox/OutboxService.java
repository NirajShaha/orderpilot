package com.orderpilot.order.outbox;

import com.orderpilot.order.domain.Order;
import com.orderpilot.order.event.OrderEventPayload;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

@Service
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public OutboxService(OutboxEventRepository outboxEventRepository, ObjectMapper objectMapper) {
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    public OutboxEvent enqueueOrderEvent(String eventType, Order order) {
        UUID eventId = UUID.randomUUID();
        OrderEventPayload payload = new OrderEventPayload(
                eventId,
                eventType,
                order.getId(),
                order.getUserId(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getItems().stream()
                        .map(item -> new OrderEventPayload.OrderEventItem(item.getProductId(), item.getQuantity()))
                        .toList(),
                Instant.now()
        );

        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize order event " + eventType, ex);
        }

        OutboxEvent event = new OutboxEvent(eventId, "ORDER", order.getId(), eventType, json);
        return outboxEventRepository.save(event);
    }
}