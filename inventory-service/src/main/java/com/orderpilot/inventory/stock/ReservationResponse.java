package com.orderpilot.inventory.stock;

import java.time.Instant;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        UUID orderId,
        Long productId,
        int quantity,
        ReservationStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static ReservationResponse from(StockReservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getOrderId(),
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getCreatedAt(),
                reservation.getUpdatedAt()
        );
    }
}