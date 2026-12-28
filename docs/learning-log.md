# OrderPilot Learning Log

## 2026-12-28 — Frontend UI, Docker, Kubernetes (kind), CI/CD and docs

- **Built:** Next.js 16.5 storefront/admin/assistant UI, Docker images for all services, plain-Kubernetes manifests for kind (StatefulSets, probes, Ingress, HPA), GitHub Actions CD (GHCR images + kind deploy smoke test), 68 additional unit tests (90 total), README/ADRs/runbook/security notes.
- **Why:** OrderPilot replaces the earlier SupportDesk plan as Project 2. It needed a real user interface and a zero-cost deployment story; the full stack is too heavy for free cloud tiers, so kind + local Compose are the deploy targets.
- **What broke / lessons:**
  - Spring Boot 4 renamed `server.error.include-message` to `spring.web.error.include-message`; the old key is silently ignored.
  - Browser presigned uploads to RustFS need `RUSTFS_CORS_ALLOWED_ORIGINS`; container S3 endpoint (`rustfs:9000`) and browser endpoint (`localhost:9000`) must be separate (`S3_PUBLIC_ENDPOINT`).
  - Next.js 16 with Cache Components requires URL hooks (`usePathname`, `useParams`) inside Suspense on dynamic routes; we removed `usePathname` from the header and wrapped the order detail page.
  - Docker Compose parallel Maven builds starved RabbitMQ/Kafka healthchecks; build first, wait for infra healthy, then `up -d`.
  - kind maps host 8080→node 80 for ingress and host 9000→NodePort 30090 for RustFS so browser presigned URLs work.
- **Revision question:** Why is a Redis lock alone not enough to prevent overselling? *Because TTL expiry or client failure can let two reservations through; the database row lock (`SELECT … FOR UPDATE`) plus the availability check and unique reservation constraint are the source of truth.*
