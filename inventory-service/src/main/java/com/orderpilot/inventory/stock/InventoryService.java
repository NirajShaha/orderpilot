package com.orderpilot.inventory.stock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final InventoryItemRepository inventoryItemRepository;

    public InventoryService(InventoryItemRepository inventoryItemRepository) {
        this.inventoryItemRepository = inventoryItemRepository;
    }

    @Transactional(readOnly = true)
    public StockResponse getStock(Long productId) {
        return inventoryItemRepository.findById(productId)
                .map(StockResponse::from)
                .orElseGet(() -> StockResponse.empty(productId));
    }

    @Transactional
    public StockResponse setAvailable(Long productId, SetStockRequest request) {
        InventoryItem item = inventoryItemRepository.findById(productId)
                .orElseGet(() -> new InventoryItem(productId, 0, 0));
        item.updateAvailableQuantity(request.availableQuantity());
        return StockResponse.from(inventoryItemRepository.saveAndFlush(item));
    }
}