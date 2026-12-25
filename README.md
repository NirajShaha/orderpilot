# OrderPilot

Event-driven order, inventory and fulfillment platform.

**Stack:** Java 25, Spring Boot 4.2, Spring Cloud (Gateway + Eureka), Apache Kafka, RabbitMQ, Redis, PostgreSQL, MySQL, MinIO (S3 API), Docker, Kubernetes (kind), Next.js.

> Status: Session 1 - multi-module Maven skeleton. Docs, Docker and Kubernetes arrive in later sessions.

## Modules

| Module | Port | Role |
|---|---|---|
| discovery-server | 8761 | Eureka service registry |
| api-gateway | 8080 | Spring Cloud Gateway (single entry point) |
| auth-service | 8081 | Users, login, JWT issuing |
| catalog-service | 8082 | Products (MySQL) |
| order-service | 8083 | Orders and saga orchestration |
| inventory-service | 8084 | Stock reservation and release |
| payment-service | 8085 | Mock payment provider |
| notification-service | 8086 | Emails / notifications |
| ai-service | 8087 | AI assistant (Spring AI) |

## Local infrastructure (Docker)

```powershell
docker compose up -d
docker compose ps
```

| Container | Image | Port | Used by |
|---|---|---|---|
| orderpilot-postgres | postgres:17-alpine | 5432 | auth, order, inventory, payment, notification (one database each) |
| orderpilot-mysql | mysql:8.4 | 3306 | catalog (`orderpilot_catalog`) |
| orderpilot-redis | redis:7.4-alpine | 6379 | cache, rate limits, locks, idempotency keys |
| orderpilot-rabbitmq | rabbitmq:4-management-alpine | 5672 (AMQP), 15672 (UI) | delayed order expiry, retries, dead-letter queues |
| orderpilot-rustfs | rustfs/rustfs:1.1.0 | 9000 (S3 API), 9001 (console) | product images, invoice PDFs, presigned URLs |
| orderpilot-kafka | apache/kafka:4.4.0 | 9092 | Kafka in KRaft mode (order saga events) |

RabbitMQ management UI: http://localhost:15672 (`orderpilot` / `orderpilot`).
RustFS console: http://localhost:9001 (`orderpilot` / `orderpilot`).

`docker compose down` stops the containers and keeps data volumes; `docker compose down -v` also deletes local data.
The credentials in `docker-compose.yml` (`orderpilot` / `orderpilot`) are for local development only.