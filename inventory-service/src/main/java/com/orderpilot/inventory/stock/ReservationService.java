package com.orderpilot.inventory.stock;

import com.orderpilot.inventory.lock.RedisLockService;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class ReservationService {

    private final InventoryService inventoryService;
    private final RedisLockService redisLockService;

    public ReservationService(InventoryService inventoryService, RedisLockService redisLockService) {
        this.inventoryService = inventoryService;
        this.redisLockService = redisLockService;
    }

    public ReservationResponse reserve(UUID orderId, Long productId, int quantity) {
        return withLock(productId, () -> inventoryService.reserve(orderId, productId, quantity));
    }

    public ReservationResponse release(UUID orderId, Long productId) {
        return withLock(productId, () -> inventoryService.release(orderId, productId));
    }

    public ReservationResponse commit(UUID orderId, Long productId) {
        return withLock(productId, () -> inventoryService.commit(orderId, productId));
    }

    private ReservationResponse withLock(Long productId, java.util.function.Supplier<ReservationResponse> action) {
        String key = lockKey(productId);
        String token = redisLockService.acquire(key);
        try {
            return action.get();
        } finally {
            redisLockService.release(key, token);
        }
    }

    private String lockKey(Long productId) {
        return "lock:inventory:" + productId;
    }
}