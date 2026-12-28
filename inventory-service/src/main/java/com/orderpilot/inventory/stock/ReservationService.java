package com.orderpilot.inventory.stock;

import com.orderpilot.inventory.lock.RedisLockService;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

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

    public Optional<ReservationResponse> releaseIfPresent(UUID orderId, Long productId) {
        return withLock(productId, () -> inventoryService.releaseIfPresent(orderId, productId));
    }

    public ReservationResponse commit(UUID orderId, Long productId) {
        return withLock(productId, () -> inventoryService.commit(orderId, productId));
    }

    public Optional<ReservationResponse> commitIfPresent(UUID orderId, Long productId) {
        return withLock(productId, () -> inventoryService.commitIfPresent(orderId, productId));
    }

    private <T> T withLock(Long productId, Supplier<T> action) {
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