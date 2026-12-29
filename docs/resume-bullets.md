# OrderPilot — Resume Bullets & Interview Talking Points

## Resume bullets (truthful)

- Built **OrderPilot**, an event-driven order management platform with **Java 25, Spring Boot 4.2 and Spring Cloud** (Eureka + Gateway): 9 Maven modules, PostgreSQL/MySQL with Flyway, Redis, Kafka (KRaft), RabbitMQ, and RustFS (S3-compatible storage).
- Implemented a **choreographed order saga** using a transactional outbox, Kafka topics/consumer groups and idempotent consumers; inventory reservations use Redis locks plus `SELECT … FOR UPDATE` and unique constraints to prevent overselling.
- Added resilience features with **RabbitMQ delayed expiry** (auto-cancel unconfirmed orders) and notification retry/dead-letter queues, plus **PDF invoices generated on demand** and stored in RustFS with short-lived presigned URLs.
- Built a **Spring AI 2.1 assistant** with tool calling that answers catalog, live inventory and "my orders" questions from real service APIs; scoped order access by forwarding the caller's JWT into the tool context, with bounded conversation history and markdown rendering.
- Developed a **Next.js 16.5 / React 19 / Tailwind v4** frontend with storefront, cart, JWT auth, live order saga tracking, invoice download, an admin console for product CRUD/deactivation, stock, direct presigned image uploads and recent-order review, plus security headers/CSP.
- Hardened the delivery pipeline with **gitleaks** secret scanning, `bun audit`, **Trivy** image scans + CycloneDX SBOMs, Dependabot, Redis-backed login lockout and patched base/transitive dependencies.
- Containerised all services with a multi-stage Dockerfile and Compose profiles (including an optional `web` profile for the frontend), authored **Kubernetes manifests** (StatefulSets, Deployments, probes, ConfigMap/Secret, Ingress, HPA) for local **kind**, and built a GitHub Actions **CI/CD** pipeline that tests (107 unit tests + frontend lint/build), pushes images to GHCR and runs an end-to-end order/invoice smoke test on kind.
- Wrote **107 unit tests** (JUnit 5 + Mockito) covering saga state transitions, inventory reservations, payments, auth/JWT/lockout, catalog/product images, notification retries/DLQ, AI tools and conversation history.

## Talking points (be ready to explain)

- **Why a saga?** Two databases cannot share a transaction; the outbox guarantees "DB commit ⇒ event will be published" and consumers are idempotent, so retries are safe. Statuses move `PENDING → INVENTORY_RESERVED → CONFIRMED / CANCELLED`.
- **How do you avoid overselling?** Redis lock reduces contention per product; the DB row lock and availability check are the source of truth; unique `(order_id, product_id)` makes duplicate Kafka deliveries idempotent; partial reservations are released on failure.
- **Why both Kafka and RabbitMQ?** Kafka is the durable event log/saga backbone with partitions keyed by order id; RabbitMQ is a better fit for per-message delays and retry/DLQ routing.
- **Why presigned URLs?** Files bypass Java services; bucket stays private; the service validates product existence/prefix/content type and signs short-lived PUT/GET URLs. Container endpoint (`rustfs:9000`) differs from browser endpoint (`localhost:9000`), handled with `S3_PUBLIC_ENDPOINT`.
- **Kubernetes:** probes use Spring Boot health groups; initContainers wait for dependencies; HPA targets stateless gateway/catalog/frontend; RustFS is exposed via NodePort mapped to host 9000 so browser presigned URLs work in kind.
- **What would you change for production?** OIDC/asymmetric JWT, secret manager, managed Kafka/DBs, replicated storage, network policies, TLS, observability (OpenTelemetry/Sentry), nonce-based CSP, image signing/admission policy, integration tests with Testcontainers.

## Honest limitations (do not overclaim)

- There is **no public live demo URL**: 9 JVM services plus Kafka/RabbitMQ/DBs cannot run 24/7 on free tiers without usage limits. The live target is local Docker Compose or kind; CD proves a full deploy + order/invoice smoke test on kind and publishes images to GHCR.
- Payment is a mock provider (declines > 50,000); email is mocked (`MockEmailSender`), with retries/DLQ exercised in unit tests.
- AWS/Kubernetes cloud labs were intentionally replaced with zero-cost local RustFS + kind.
