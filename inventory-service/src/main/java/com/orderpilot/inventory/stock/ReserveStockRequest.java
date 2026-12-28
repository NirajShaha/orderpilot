package com.orderpilot.inventory.stock;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ReserveStockRequest(
        @NotNull UUID orderId,
        @NotNull Long productId,
        @NotNull @Min(1) Integer quantity
) {
}