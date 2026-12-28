package com.orderpilot.inventory.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InventoryEventPayload(
        UUID eventId,
        String eventType,
        UUID orderId,
        BigDecimal totalAmount,
        String currency,
        List<Item> items,
        String reason,
        Instant occurredAt
) {
    public record Item(Long productId, int quantity) {
    }
}