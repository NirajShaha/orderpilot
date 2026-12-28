package com.orderpilot.order.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderEventPayload(
        UUID eventId,
        String eventType,
        UUID orderId,
        UUID userId,
        BigDecimal totalAmount,
        String currency,
        List<OrderEventItem> items,
        Instant occurredAt
) {
    public record OrderEventItem(Long productId, int quantity) {
    }
}