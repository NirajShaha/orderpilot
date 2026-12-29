# OrderPilot — Repository Guide

Event-driven order, inventory and fulfillment platform. Zero-cost portfolio project: everything runs locally (Docker Compose or kind), with no cloud trials or usage meters.

## Stack

- **Backend:** Java 25, Spring Boot 4.2.1, Spring Cloud 2026.0.1 (Gateway + Eureka), Spring AI 2.1.1, Maven multi-module
- **Data / messaging:** PostgreSQL 17 + Flyway, MySQL 8.4 + Flyway, Redis 7, Apache Kafka 4.4 (KRaft), RabbitMQ 4, RustFS 1.1 (S3-compatible; MinIO removed in 2026)
- **Frontend:** Next.js 16.5 App Router, React 19, Tailwind CSS v4, Bun 1.5 (`frontend/`)
- **Ops:** Dockerfile + Docker Compose profiles, Kubernetes manifests for kind (`k8s/`), GitHub Actions CI + CD (GHCR images + kind smoke test)

## Modules

| Module | Port | Notes |
|---|---|---|
| `discovery-server` | 8761 | Eureka registry |
| `api-gateway` | 8080 | Spring Cloud Gateway — single entry point |
| `auth-service` | 8081 | Users, BCrypt, HS256 JWT |
| `catalog-service` | 8082 | Products (MySQL), Redis cache, presigned RustFS images |
| `order-service` | 8083 | Orders, transactional outbox, Kafka saga, Rabbit expiry, PDF invoices |
| `inventory-service` | 8084 | Stock, reservations, Redis lock + row lock, Kafka consumer |
| `payment-service` | 8085 | Mock payment provider (declines > 50,000), Kafka consumer |
| `notification-service` | 8086 | RabbitMQ retries + DLQ, notification records |
| `ai-service` | 8087 | Spring AI assistant with catalog/inventory/order tools |
| `frontend` | 3000 | Storefront, cart, orders, admin, AI chat |

## Commands

```powershell
# Backend tests (107 tests)
mvn -B -ntp verify

# Frontend
cd frontend; bun install; bun run lint; bun run build; bun dev

# Local stack (infra always; apps under profile; ai needs GEMINI_API_KEY; web adds containerised frontend)
docker compose up -d
docker compose --profile apps up -d --build
docker compose --profile apps --profile ai up -d --build
docker compose --profile apps --profile ai --profile web up -d --build

# kind deployment
.\k8s\deploy.ps1            # or -SkipBuild / -WithAi / -Delete
```

## Conventions & rules

- **Never commit secrets.** `JWT_SECRET`, DB passwords, `GEMINI_API_KEY` come from environment variables. Local dev defaults (`orderpilot`) are only for the disposable local stack; the values in `k8s/01-config.yaml` are local-only.
- **Schema changes go through Flyway migrations** (`src/main/resources/db/migration`) and `spring.jpa.hibernate.ddl-auto=validate`. Never rely on `ddl-auto=update`.
- **Spring Boot 4 note:** error message inclusion is `spring.web.error.include-message` (not the Boot 3 `server.error.*` key).
- **Service-to-service calls** use Eureka `lb://` URIs / `@LoadBalanced` clients. Set `eureka.instance.prefer-ip-address: true` (Windows hostname contains `_`).
- **Kafka:** events are keyed by order id; consumers are idempotent; local dev uses `auto-offset-reset: latest`. Topic names: `order-events`, `inventory-events`, `payment-events`.
- **RabbitMQ:** order expiry exchange `order.expiry.exchange` (delay queue + DLX), notification exchange `notification.exchange` (send/retry/DLX + DLQ). Use `spring-boot-starter-rabbitmq` (not `spring-boot-starter-amqp`, which is AMQP 1.0).
- **Presigned URLs:** container S3 endpoint is `http://rustfs:9000`, browser public endpoint is `http://localhost:9000` via `S3_PUBLIC_ENDPOINT`; browser origins must be in `RUSTFS_CORS_ALLOWED_ORIGINS`.
- **Saga invariants:** order status flows `PENDING → INVENTORY_RESERVED → CONFIRMED | CANCELLED`; stock is reserved (available decremented) before payment; commit/release are idempotent.
- **Frontend:** client components fetch same-origin `/api/*` (Next rewrites to `API_URL`); JWT in localStorage; all mutations validate client-side too; use sonner toasts for feedback. Next 16 Cache Components requires URL hooks (`usePathname`/`useParams`) inside Suspense on dynamic routes.
- **Windows:** stop running `java -jar` processes before `mvn package` (jar file lock). Use UTF-8 without BOM for JSON files passed to `curl.exe`.
- **Workflow:** feature branch → PR → CI green → squash merge → delete branch → pull `main`. Update `PROGRESS.md` and `docs/learning-log.md` after meaningful milestones.

## Docs

- [`README.md`](README.md) — overview, architecture, quick start, env table
- [`docs/adr/`](docs/adr/) — architecture decisions
- [`docs/runbook.md`](docs/runbook.md) — operations + troubleshooting
- [`docs/security.md`](docs/security.md) — security controls and limits
- [`docs/resume-bullets.md`](docs/resume-bullets.md) — resume bullets + talking points
- [`k8s/README.md`](k8s/README.md) — kind deployment guide
