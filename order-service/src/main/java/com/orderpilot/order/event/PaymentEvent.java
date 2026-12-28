package com.orderpilot.order.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentEvent(
        UUID eventId,
        String eventType,
        UUID orderId,
        BigDecimal amount,
        String currency,
        String providerReference,
        String reason,
        Instant occurredAt
) {
}