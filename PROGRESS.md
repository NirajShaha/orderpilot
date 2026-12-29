# OrderPilot Progress

**Project:** OrderPilot — event-driven order, inventory and fulfillment platform (Project 2, replaces SupportDesk)
**Goal:** Production-style Java 25 / Spring Boot 4.2 microservices portfolio project at $0 local cost (Docker Compose + kind).
**Status:** Feature-complete; see checklist below.

## Milestones

| Area | Status | Details |
|---|---|---|
| Infra (Compose) | Done | Postgres 17, MySQL 8.4, Redis 7, RabbitMQ 4, RustFS 1.1, Kafka 4.4 KRaft (`docker-compose.yml`) |
| Backend services | Done | Eureka, Gateway, Auth (BCrypt + HS256 JWT), Catalog (MySQL + Redis + images), Inventory (reservations + Kafka consumer), Order (outbox + saga + expiry + PDF invoices), Payment (mock PSP + Kafka), Notification (Kafka + Rabbit retries/DLQ), AI (Spring AI tools) |
| Docker | Done | Multi-stage root `Dockerfile` (`ARG SERVICE`), `.dockerignore`, Compose profiles `apps` / `ai`, S3 public endpoint for browser presigned URLs |
| Frontend | Done | Next.js 16.5 storefront, auth, cart, live orders + invoice download, admin (products/stock/images/deactivate + orders tab), AI assistant (markdown + multi-turn history); Compose `web` profile; CI lint/build job |
| Kubernetes (kind) | Done | `k8s/` StatefulSets/Deployments/Services/ConfigMap/Secret, initContainers, probes, Ingress, HPA; `k8s/deploy.ps1` |
| CI/CD | Done | `.github/workflows/ci.yml` (gitleaks + backend 107 tests + `bun audit` + frontend lint/build), `.github/workflows/cd.yml` (GHCR images + Trivy scan/SBOM + kind deploy + end-to-end smoke), Dependabot |
| Tests | Done | 107 unit tests (order 10, inventory 8, payment 5, auth 17, catalog 24, notification 24, ai 19) |
| Docs | Done | README, 6 ADRs, runbook, security notes, resume bullets, learning log, k8s README, frontend README |
| AWS lab | Deferred | Optional and not required; zero-cost local RustFS covers S3 API; no AWS account created |

## Known limitations

- No public live URL (full stack too heavy for free tiers); local Compose/kind + GHCR images + CD kind smoke test.
- Shared HS256 JWT secret, dev-only K8s Secret, mock payment/email, single-node infra, token in localStorage.
- No cloud/K8s AWS lab. Security hardening in place: Redis login lockout, security headers, gitleaks, `bun audit`, Trivy scans + SBOM, Dependabot; still no TLS, global rate limiting or nonce-based CSP.
