package com.orderpilot.payment.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentEventPayload(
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