# ADR-0002: Local zero-cost infrastructure (RustFS, KRaft Kafka, Postgres + MySQL)

- **Status:** Accepted
- **Date:** 2026-12-28

## Context

The project must demonstrate a realistic polyglot persistence and messaging stack (PostgreSQL, MySQL, Redis, Kafka, RabbitMQ, S3) while staying at **$0** and not depending on cloud trials or usage meters. MinIO's unrestricted Docker Hub distribution ended in 2026, so an S3-compatible alternative was needed.

## Decision

- **Object storage:** [RustFS](https://docs.rustfs.com/) `1.1.0`, S3-compatible, used for product images (`orderpilot-products`) and invoice PDFs (`orderpilot-invoices`). The Spring services use the official AWS SDK v2 with path-style access and a configurable **public endpoint** for presigned URLs, because containers talk to `http://rustfs:9000` while browsers on the host open `http://localhost:9000`.
- **Kafka:** single-node KRaft (`apache/kafka:4.4.0`), no ZooKeeper; topics are created by Spring `KafkaAdmin` (3 partitions for `order-events`).
- **RabbitMQ:** used where delayed/retry semantics differ from the event log:
  - order expiry: per-message TTL delay queue with dead-letter exchange, consumed by `order-service` to cancel unconfirmed orders after 30 s
  - notification delivery: retry queue with TTL and `max-attempts`, dead-letter queue after exhaustion
- **Databases:** PostgreSQL holds auth, order, inventory, payment and notification schemas (separate logical databases); MySQL holds the catalog because it is a natural fit for product data and keeps the polyglot requirement honest. Flyway owns all schema migrations; Hibernate runs with `ddl-auto: validate`.
- **Redis:** product read cache in catalog and short-lived distributed locks (`lock:inventory:{productId}`) in inventory.
- **Docker Compose:** infra services always on; backend services under `--profile apps`; `ai-service` under `--profile ai` so the stack can start without a Gemini key; the Next.js frontend is under an optional `--profile web` (default remains running it locally with Bun for dev).

## Consequences

- Positive: identical images work in Docker Compose and kind; no paid managed services; presigned browser uploads and downloads work in both environments.
- Negative: single-node Kafka/RabbitMQ/DBs are not highly available; backups and production hardening are documented as limitations, not simulated.
