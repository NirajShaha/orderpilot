# OrderPilot

**Event-driven order, inventory and fulfillment platform** — a production-style Java microservices portfolio project that runs entirely at **$0** on your machine (Docker Compose or kind), with no cloud trials or usage meters.

**Stack:** Java 25 · Spring Boot 4.2 · Spring Cloud (Gateway + Eureka) · Spring AI 2.1 · Apache Kafka 4.4 (KRaft) · RabbitMQ 4 · Redis 7 · PostgreSQL 17 · MySQL 8.4 · RustFS 1.1 (S3-compatible, replaces MinIO) · Next.js 16.5 / React 19 / Tailwind CSS v4 · Docker · Kubernetes (kind) · GitHub Actions (CI/CD + GHCR)

> **Deployment note:** there is intentionally **no public live URL**. Nine JVM services plus Kafka, RabbitMQ, Redis, Postgres, MySQL and object storage cannot run 24/7 on free cloud tiers without trials or usage limits. The app runs locally with Docker Compose or kind; GitHub Actions CD publishes images to GHCR and deploys + smoke-tests the full stack on a fresh kind cluster for every push to `main`.

---

## What it does

- **Storefront & cart:** browse products with live stock, search, add to cart, place orders.
- **Real order saga:** order → inventory reservation → mock payment → confirmation/cancellation, coordinated through Kafka, a transactional outbox and idempotent consumers.
- **Live order tracking:** the order page polls until `CONFIRMED` or `CANCELLED` and then offers a **PDF invoice** stored in RustFS (short-lived presigned URL).
- **Self-service admin:** create/edit/deactivate products, set stock, upload product images directly to RustFS with presigned PUTs, and review recent orders across all customers.
- **AI assistant:** Spring AI tool-calling assistant answers catalog, stock and "my orders" questions from live service data (scoped to the signed-in user), renders markdown and remembers recent turns within the browser conversation.
- **Reliability features:** RabbitMQ delayed order expiry (auto-cancel unconfirmed orders after 30 s), notification retries with dead-letter queue, Redis locks + DB row locks against overselling.
- **Zero-cost delivery:** Docker Compose profiles, kind manifests with probes/Ingress/HPA, GHCR images, CI + CD pipelines.

## Architecture

```mermaid
flowchart LR
  Browser["Browser (storefront / admin / AI chat)"]
  FE["Next.js frontend :3000"]
  GW["API Gateway :8080"]
  EU["Eureka discovery-server :8761"]

  subgraph Services
    AUTH["auth-service :8081"]
    CAT["catalog-service :8082"]
    ORD["order-service :8083"]
    INV["inventory-service :8084"]
    PAY["payment-service :8085"]
    NOTIF["notification-service :8086"]
    AI["ai-service :8087"]
  end

  subgraph Infra
    PG[(PostgreSQL 17)]
    MY[(MySQL 8.4)]
    RD[(Redis 7)]
    KF[[Kafka 4.4 KRaft]]
    RMQ[[RabbitMQ 4]]
    S3[(RustFS S3)]
  end

  Browser --> FE
  FE -->|"/api/* rewrite"| GW
  Browser -->|"presigned PUT / GET"| S3
  GW --> AUTH
  GW --> CAT
  GW --> ORD
  GW --> INV
  GW --> PAY
  GW --> AI

  AUTH --> PG
  ORD --> PG
  INV --> PG
  PAY --> PG
  NOTIF --> PG
  CAT --> MY
  CAT --> RD
  INV --> RD
  ORD <--> KF
  INV <--> KF
  PAY <--> KF
  NOTIF <--> KF
  ORD <--> RMQ
  NOTIF <--> RMQ
  CAT --> S3
  ORD --> S3
  AI -->|"REST via Eureka"| CAT
  AI --> INV
  AI --> ORD
```

### Order saga

```mermaid
sequenceDiagram
  autonumber
  participant C as Customer
  participant O as order-service
  participant K as Kafka
  participant I as inventory-service
  participant P as payment-service
  participant N as notification-service
  participant R as RabbitMQ

  C->>O: POST /api/orders
  O->>O: tx: order PENDING + outbox order.created + expiry message
  O-->>K: order.created
  K->>I: reserve items (Redis lock + row lock + idempotency)
  alt all items reserved
    I-->>K: inventory.reserved
    K->>P: process mock payment (decline > 50,000)
    P-->>K: payment.succeeded
    K->>O: confirm order
    O-->>K: order.confirmed
    K->>I: commit reservations
    K->>N: send confirmation notification (retry + DLQ)
  else reservation failed, payment declined or 30 s expiry
    O-->>K: order.cancelled
    K->>I: release reserved stock
    K->>N: send cancellation notification
  end
```

## Services

| Module | Port | Data / integration | Role |
|---|---|---|---|
| `discovery-server` | 8761 | Eureka | Service registry |
| `api-gateway` | 8080 | Spring Cloud Gateway | Single API entry point (`/api/**`) |
| `auth-service` | 8081 | PostgreSQL + Flyway | Register, login, BCrypt, HS256 JWT, `/me` |
| `catalog-service` | 8082 | MySQL + Flyway, Redis cache, RustFS | Products, admin writes, presigned image uploads |
| `inventory-service` | 8084 | PostgreSQL + Flyway, Redis lock, Kafka | Stock, reservations, commit/release, Kafka consumer |
| `order-service` | 8083 | PostgreSQL + Flyway, Kafka, RabbitMQ, RustFS | Orders, outbox, saga orchestration, expiry, PDF invoices |
| `payment-service` | 8085 | PostgreSQL + Flyway, Kafka | Mock payment provider (declines > 50,000), ledger |
| `notification-service` | 8086 | PostgreSQL + Flyway, Kafka, RabbitMQ | Email notifications with retry queue + DLQ |
| `ai-service` | 8087 | Spring AI + Google GenAI | Tool-calling assistant (catalog, stock, my orders) |
| `frontend` | 3000 | Next.js 16.5, React 19, Tailwind v4 | Storefront, cart, orders, admin console, AI chat |

## Quick start (3 commands)

Prerequisites: Docker Desktop, [Bun](https://bun.sh) 1.5+ (for the frontend). Optional: a free Gemini API key for the AI assistant.

```powershell
docker compose --profile apps up -d --build
cd frontend; bun install
bun dev
```

Then open **http://localhost:3000**.

> **Heads-up:** if the parallel Maven Docker build starves RabbitMQ/Kafka healthchecks and Compose exits with `dependency failed to start: container orderpilot-rabbitmq is unhealthy`, wait for the build to finish and run `docker compose --profile apps up -d` again (without `--build`). Everything recovers; see [docs/runbook.md](docs/runbook.md).

### One command: everything including the frontend

If you prefer Docker for the frontend too (no Bun needed), enable the `web` profile:

```powershell
docker compose --profile apps --profile ai --profile web up -d --build
```

That starts infra + 8 backend services + AI + the Next.js frontend on http://localhost:3000. Drop `--profile ai` if you don't have `GEMINI_API_KEY`, or drop `--profile web` to run the frontend with `bun dev` instead.

### Optional: AI assistant

```powershell
# from the repo root, in the same shell where you run Compose
$env:GEMINI_API_KEY = "<your free Gemini API key>"
docker compose --profile apps --profile ai up -d --build
```

Without a key, `ai-service` is skipped and `/assistant` shows a friendly error; the rest of the app works.

### First admin account

Register normally at http://localhost:3000/register (new accounts are `CUSTOMER`), then promote yourself locally:

```powershell
docker exec orderpilot-postgres psql -U orderpilot -d orderpilot_auth -c "UPDATE users SET role='ADMIN' WHERE email='you@example.com';"
```

Sign out and back in, and the **Admin** link appears.

## Screenshots

| Storefront | Order confirmed (live saga + invoice) |
|---|---|
| ![Storefront](docs/screenshots/storefront.png) | ![Order confirmed](docs/screenshots/order-confirmed.png) |
| **Admin console (stock + presigned image upload)** | **AI assistant (Spring AI tool calling)** |
| ![Admin](docs/screenshots/admin.png) | ![Assistant](docs/screenshots/assistant.png) |

## Frontend

Next.js app in [`frontend/`](frontend/README.md):

| Route | Purpose |
|---|---|
| `/` | Storefront: search, live stock per product, add to cart |
| `/login`, `/register` | Auth (JWT kept in localStorage, validated with `/api/auth/me`) |
| `/cart` | Quantities, totals, place order (requires sign-in) |
| `/orders`, `/orders/[id]` | Order history + live saga progress, cancellation banner, invoice download |
| `/admin` | ADMIN only: catalog products (create/edit/deactivate), stock, images, and recent orders across all customers |
| `/assistant` | Spring AI chat with suggested prompts, scoped tool calls, markdown rendering and multi-turn follow-ups |

The browser only talks to same-origin `/api/*`; Next.js rewrites proxy those requests to the gateway (`API_URL`, default `http://localhost:8080`). The browser talks to RustFS directly at `http://localhost:9000` using short-lived presigned URLs.

## API overview (via gateway `http://localhost:8080`)

| Route | Access | Endpoints |
|---|---|---|
| `/api/auth/**` | public register/login | `POST /register`, `POST /login`, `GET /me` |
| `/api/catalog/**` | GET public, writes ADMIN | `GET /products`, `GET /products/admin` (ADMIN), `GET /products/{id}`, `POST /products`, `PUT /products/{id}`, `PUT /products/{id}/active` (ADMIN), `POST /products/{id}/image-upload-url`, `PUT /products/{id}/image`, `GET /products/{id}/image-url` |
| `/api/inventory/**` | GET stock public, writes ADMIN | `GET /stock/{productId}`, `PUT /stock/{productId}`, reservation reserve/release/commit |
| `/api/orders/**` | authenticated owner/ADMIN | `POST /orders`, `GET /orders`, `GET /orders/admin` (ADMIN, latest 100), `GET /orders/{id}`, `GET /orders/{id}/invoice-url` |
| `/api/payments/**` | ADMIN | `POST /payments`, `GET /payments/{orderId}` |
| `/api/ai/**` | authenticated | `POST /chat` (optional `history` of up to 10 `{role, content}` turns) |

## Environment variables

All variables are optional for local development (defaults match Docker Compose). No real secrets are committed.

| Variable | Default | Used by | Purpose |
|---|---|---|---|
| `JWT_SECRET` | local dev secret in `application.yml` | auth + all resource servers | HS256 signing key (min 32 bytes) |
| `DB_URL` | per service (Postgres or MySQL) | auth, catalog, inventory, order, payment, notification | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `orderpilot` / `orderpilot` | same | Database credentials |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` (`kafka:29092` in Compose, `kafka:9092` in kind) | order, inventory, payment, notification | Kafka bootstrap |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | `localhost` / `5672` | order, notification | RabbitMQ endpoint |
| `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | `orderpilot` / `orderpilot` | order, notification | RabbitMQ credentials |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | `localhost` / `6379` / `orderpilot` | catalog, inventory, auth | Redis cache, locks and login-lockout counters |
| `LOGIN_MAX_ATTEMPTS` / `LOGIN_LOCK_DURATION` | `5` / `PT15M` | auth | Failed logins before lockout and lockout length (returns `429`) |
| `S3_ENDPOINT` | `http://localhost:9000` | catalog, order | Container-side RustFS endpoint |
| `S3_PUBLIC_ENDPOINT` | empty (falls back to `S3_ENDPOINT`) | catalog, order | Browser-facing endpoint for presigned URLs (`http://localhost:9000`) |
| `S3_ACCESS_KEY` / `S3_SECRET_KEY` / `S3_REGION` | `orderpilot` / `orderpilot` / `us-east-1` | catalog, order | S3/RustFS credentials and region |
| `S3_PRODUCTS_BUCKET` / `S3_INVOICES_BUCKET` | `orderpilot-products` / `orderpilot-invoices` | catalog / order | Buckets created on startup |
| `S3_PRESIGN_EXPIRY` | `PT10M` (catalog), `PT15M` (order) | catalog, order | Presigned URL lifetime |
| `ORDER_EXPIRY_DELAY_MS` | `30000` | order | Delayed expiry window for unconfirmed orders |
| `PAYMENT_MAX_AMOUNT` | `50000.00` | payment | Mock declines above this amount |
| `NOTIFICATION_MAX_ATTEMPTS` | `3` | notification | Attempts before DLQ |
| `NOTIFICATION_RETRY_DELAY_MS` | `2000` | notification | Retry queue delay |
| `NOTIFICATION_FAIL_EVENT_TYPE` | empty | notification | Set to `order.confirmed` to force failures (retry/DLQ demo) |
| `GEMINI_API_KEY` | empty | ai-service | Google GenAI key (required to start ai-service) |
| `AI_MODEL` | `gemini-3.5-flash-lite` | ai-service | Chat model |
| `API_URL` | `http://localhost:8080` (`http://api-gateway:8080` in K8s image) | frontend | Gateway URL for Next rewrites |

## Local infrastructure (Docker Compose)

| Container | Image | Host port | Used for |
|---|---|---|---|
| `orderpilot-postgres` | `postgres:17-alpine` | 5432 | auth, order, inventory, payment, notification databases |
| `orderpilot-mysql` | `mysql:8.4` | 3306 | catalog database |
| `orderpilot-redis` | `redis:7.4-alpine` | 6379 | catalog cache, inventory locks, auth login lockout |
| `orderpilot-rabbitmq` | `rabbitmq:4-management-alpine` | 5672, 15672 | delayed order expiry, notification retries/DLQ |
| `orderpilot-rustfs` | `rustfs/rustfs:1.1.0` | 9000, 9001 | product images and invoice PDFs (S3 API) |
| `orderpilot-kafka` | `apache/kafka:4.4.0` | 9092 | KRaft broker/controller (order saga events) |

Compose profiles: default = infra only; `--profile apps` adds the 8 backend services; `--profile ai` adds `ai-service`; `--profile web` adds the Next.js frontend container (`orderpilot-frontend`, port 3000, builds `frontend/Dockerfile`). `docker compose down` keeps volumes; `down -v` deletes local data.

RabbitMQ UI: http://localhost:15672 (`orderpilot` / `orderpilot`). RustFS console: http://localhost:9001 (`orderpilot` / `orderpilot`).

## Testing

```powershell
mvn -B -ntp verify                                  # 107 unit tests (JUnit 5 + Mockito)
cd frontend; bun run lint; bun run build             # ESLint + Next.js production build
```

Unit tests cover:

| Module | Tests | Focus |
|---|---|---|
| `order-service` | 10 | order creation pricing, duplicate products, saga state transitions, expiry, admin order list |
| `inventory-service` | 8 | reserve/release/commit, idempotency, insufficient stock |
| `payment-service` | 5 | mock ledger, idempotency, decline threshold |
| `auth-service` | 17 | registration/login/profile, duplicate email, HS256 JWT claims and signature, Redis login lockout |
| `catalog-service` | 24 | product CRUD rules, activate/deactivate, image key validation, 5 MB size check, presigned URLs, S3 `HEAD` handling |
| `notification-service` | 24 | event filtering, retries, DLQ transition, RabbitMQ listener behaviour |
| `ai-service` | 19 | catalog/inventory/order tools, auth forwarding, truncation, error handling, conversation history prompt |

End-to-end flows (Playwright against the Docker Compose stack and `scripts/k8s-smoke.sh` in kind CD) verify register → cart → order `CONFIRMED` → invoice PDF → admin product/stock/presigned image upload/edit → AI chat reply.

## Kubernetes (kind)

Full manifests live in [`k8s/`](k8s/README.md): StatefulSets + PVCs for Postgres/MySQL/Redis/RabbitMQ/Kafka/RustFS, Deployments + Services for 8 backend services and the frontend, ConfigMap/Secret, dependency initContainers, startup/readiness/liveness probes, Ingress (`/api` → gateway, `/` → frontend), and HPA v2 for gateway/catalog/frontend.

```powershell
docker compose --profile apps --profile ai --profile web down   # free host ports 8080, 9000 and 3000
.\k8s\deploy.ps1                                  # create cluster, build/load images, install ingress + metrics-server, apply, wait
# open http://localhost:8080 ; AI: .\k8s\deploy.ps1 -WithAi
.\k8s\deploy.ps1 -Delete                          # cleanup
```

See [k8s/README.md](k8s/README.md) for manual steps, HPA checks, AI secret setup and commands.

## CI/CD

| Workflow | Trigger | Steps |
|---|---|---|
| [`.github/workflows/ci.yml`](.github/workflows/ci.yml) | PR, push `main`, manual | **Secrets:** gitleaks full-history scan. **Backend:** Java 25 + Maven verify (107 tests). **Frontend:** Bun 1.5 install + `bun audit --production --audit-level=high` + lint + build |
| [`.github/workflows/cd.yml`](.github/workflows/cd.yml) | push `main`, manual | Matrix build & push of 10 images to GHCR (`sha-<commit>` + `latest`), **Trivy scan** (fixed HIGH/CRITICAL, fails the job on findings) and **CycloneDX SBOM** artifact per image → start kind on runner → load commit images → install ingress-nginx + metrics-server → `kubectl apply -k k8s` with commit tags → wait rollouts → `scripts/k8s-smoke.sh` (register, promote admin, create product/stock, place order, wait `CONFIRMED`, download invoice PDF from RustFS, verify frontend) |

Images published to GHCR: `ghcr.io/nirajshaha/orderpilot-<service>` for `discovery-server`, `auth-service`, `catalog-service`, `inventory-service`, `order-service`, `payment-service`, `notification-service`, `api-gateway`, `ai-service`, `frontend`. GitHub Packages for these images are currently private (GitHub's default), so pulling them outside the workflow requires `docker login ghcr.io` or changing package visibility in the repository settings.

No paid infrastructure, deploy hooks or secrets are required; the only credential is the workflow's `GITHUB_TOKEN`.

## Security

See [docs/security.md](docs/security.md) for implemented controls and honest gaps. Summary: BCrypt passwords, Redis-backed login lockout (5 failures → 15 min `429`), HS256 JWT validated by every service, `ROLE_ADMIN` method security, ownership checks on orders/invoices, Bean Validation, parameterized JPA, private buckets + short-lived presigned URLs with allow-listed content types, explicit RustFS CORS, CSP and security headers on the frontend, gitleaks + `bun audit` in CI, Trivy image scans + CycloneDX SBOMs in CD, Dependabot, no committed secrets. Known limits: shared symmetric JWT secret, token in localStorage, dev-only K8s Secret, mock payment/email, no TLS/global rate limiting, CSP still needs `'unsafe-inline'`/`'unsafe-eval'` for Next.js.

## Limitations & future work

- **No public cloud deployment:** deliberate zero-cost choice. All cloud labs (EKS/AWS) were replaced with local kind + RustFS; AWS Free-plan lab is optional and deferred.
- Single-node Kafka/RabbitMQ/DBs and local-path PVCs are local-lab topology, not HA.
- Mock payment and email providers (failure simulation is supported via env vars).
- Admin console covers catalog products/stock/images and the 100 most recent orders; there are no admin UI screens for payments or notifications (use the APIs/logs/DB). Product and order lists are not paginated.
- Assistant conversation history is kept in the browser tab only (sent back as up to 10 turns per request); there is no server-side chat memory or streaming, and a page reload starts a new chat.
- Production hardening path: OIDC + asymmetric keys, secret manager, managed data services, TLS ingress, network policies, OpenTelemetry/Sentry, nonce-based CSP, image signing/admission policy, Testcontainers integration tests.

## Documentation

- [docs/adr/](docs/adr/) — architecture decision records (saga/outbox, local infra, locking, auth, Spring AI, kind + CD)
- [docs/runbook.md](docs/runbook.md) — local/K8s operations, verification, incidents, secret rotation
- [docs/security.md](docs/security.md) — security controls and gaps
- [docs/resume-bullets.md](docs/resume-bullets.md) — truthful resume bullets and interview talking points
- [docs/learning-log.md](docs/learning-log.md) — what was built, why, what broke
- [k8s/README.md](k8s/README.md) — Kubernetes kind deployment guide
- [frontend/README.md](frontend/README.md) — frontend pages and commands
