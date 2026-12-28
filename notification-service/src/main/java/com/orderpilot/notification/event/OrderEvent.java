package com.orderpilot.notification.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderEvent(
        UUID eventId,
        String eventType,
        UUID orderId,
        UUID userId,
        BigDecimal totalAmount,
        String currency,
        List<Item> items,
        Instant occurredAt
) {
    public record Item(Long productId, int quantity) {
    }
}