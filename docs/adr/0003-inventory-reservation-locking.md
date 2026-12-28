# ADR-0003: Inventory reservation with Redis locks, row locks and idempotency

- **Status:** Accepted
- **Date:** 2026-12-28

## Context

Concurrent orders for the same product must not oversell stock, and Kafka delivers at least once — the same `order.created` event can arrive twice.

## Decision

- Before reserving an item, `inventory-service` acquires a Redis lock `lock:inventory:{productId}` with a 5 s TTL and waits up to 2 s. Failing to acquire returns a conflict, which becomes `inventory.failed`.
- Inside the database transaction the inventory row is loaded with `PESSIMISTIC_WRITE` (`findByProductIdForUpdate`) before checking `availableQuantity`.
- Reservations are stored in `stock_reservations` with a unique `(order_id, product_id)` constraint. Re-delivering the same event returns the existing reservation when the state and quantity match, and fails the order when they conflict.
- If any item cannot be reserved, all already-reserved items of that order are released before `inventory.failed` is published.
- `order.confirmed` commits reservations (`available` is already decremented at reserve time; reserved quantity drops); `order.cancelled` releases them back to available stock. Commit/release are idempotent and ignore missing reservations.

## Consequences

- Positive: no overselling under concurrent requests; duplicate events are harmless; compensation is explicit.
- Negative: stock availability is temporarily reduced while an order is pending (up to the 30 s expiry window); the lock is advisory because the database row lock is the real correctness guard.
