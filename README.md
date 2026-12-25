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

`docker compose down` stops the containers and keeps data volumes; `docker compose down -v` also deletes local data.
The credentials in `docker-compose.yml` (`orderpilot` / `orderpilot`) are for local development only.