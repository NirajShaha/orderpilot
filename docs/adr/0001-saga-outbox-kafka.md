# ADR-0001: Choreographed saga with a transactional outbox and Kafka

- **Status:** Accepted
- **Date:** 2026-12-28

## Context

Placing an order touches three services: order (price snapshot, status), inventory (reserve stock) and payment (charge a mock provider). A distributed transaction across PostgreSQL databases is not available, and synchronous HTTP chains would leave half-committed state when a downstream service is down or slow.

## Decision

- `order-service` creates orders in `PENDING` and writes an `order.created` event to an `outbox_events` table **in the same database transaction**.
- A poller (`OutboxPublisher`) publishes committed outbox rows to Kafka topic `order-events` keyed by order id and marks them `PUBLISHED`.
- `inventory-service` consumes `order.created`, reserves every item (Redis lock + `SELECT ... FOR UPDATE` + unique `(order_id, product_id)` reservation), then emits `inventory.reserved` or `inventory.failed` to `inventory-events`.
- `payment-service` consumes `inventory.reserved`, records an idempotent payment (mock decline above 50,000), then emits `payment.succeeded` or `payment.failed` to `payment-events`.
- `order-service` consumes inventory and payment events with row-level locks (`findByIdForUpdate`) and transitions to `INVENTORY_RESERVED`, `CONFIRMED` or `CANCELLED`, enqueuing `order.confirmed` / `order.cancelled` through the outbox.
- `inventory-service` consumes `order.confirmed` / `order.cancelled` to commit or release reservations.

## Consequences

- Positive: services stay decoupled, events survive process crashes, retries are safe through idempotency checks, and the order state machine is explicit.
- Negative: the system is eventually consistent — clients poll the order (the UI polls every 2.5 s) until `CONFIRMED` or `CANCELLED`; operating Kafka and consumer groups adds local complexity.
- Tested with unit tests for order, inventory and payment saga logic plus an end-to-end smoke test in Docker Compose, kind and CD.
