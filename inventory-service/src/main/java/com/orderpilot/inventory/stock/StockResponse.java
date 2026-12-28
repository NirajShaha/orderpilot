package com.orderpilot.inventory.stock;

import java.time.Instant;

public record StockResponse(
        Long productId,
        int availableQuantity,
        int reservedQuantity,
        Instant updatedAt
) {
    public static StockResponse from(InventoryItem item) {
        return new StockResponse(
                item.getProductId(),
                item.getAvailableQuantity(),
                item.getReservedQuantity(),
                item.getUpdatedAt()
        );
    }

    public static StockResponse empty(Long productId) {
        return new StockResponse(productId, 0, 0, null);
    }
}