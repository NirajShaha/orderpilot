# ADR-0006: Zero-cost deployment — kind locally, GHCR images + kind smoke test in CD

- **Status:** Accepted
- **Date:** 2026-12-28

## Context

The full stack needs ~8 JVM services plus Kafka, RabbitMQ, Redis, two SQL databases and S3. No free cloud tier can host that 24/7 without trials or usage limits, and the project rule is **$0 with no usage meters**.

## Decision

- **Local Kubernetes:** one-node [kind](https://kind.sigs.k8s.io/) cluster (`k8s/kind-config.yaml`) runs every infra and app workload. kind maps host `8080 → node :80` for ingress-nginx and host `9000 → node NodePort 30090` so browser presigned URLs to `http://localhost:9000` keep working inside Kubernetes.
- **Manifests:** plain Kubernetes YAML rendered with Kustomize (`kubectl apply -k k8s`):
  - StatefulSets + PVCs for Postgres, MySQL, Redis, RabbitMQ, Kafka, RustFS
  - Deployments + Services for the 8 backend services and Next.js frontend
  - ConfigMap + Secret (local dev values), initContainers waiting on dependencies, startup/readiness/liveness probes, resource requests/limits
  - Ingress (`/api` → gateway, `/` → frontend) and HPA v2 (CPU 70%, 1→3) for gateway, catalog and frontend
- **CD pipeline:** GitHub Actions builds all 10 images in a matrix and pushes them to GHCR tagged with the commit SHA and `latest`; a deploy job then starts kind on the runner, loads the exact commit images, installs ingress-nginx + metrics-server, applies the manifests (with image tags rewritten to the SHA), waits for rollouts and runs an end-to-end smoke test (register → promote admin → create product/stock → place order → wait for `CONFIRMED` → download invoice PDF from RustFS → check frontend).
- **No public live URL:** rather than faking availability, the README states that the app runs locally via Docker Compose or kind; container images are published to GHCR.

## Consequences

- Positive: $0, reproducible local deploy, every push to `main` is proven to deploy and complete a real order saga in Kubernetes, images are ready for any future cluster.
- Negative: no public demo URL and no cloud-managed database/queue; kind uses local-path PVCs and single replicas. A production deployment would swap the secret store, storage class, managed data services and ingress TLS without changing the app architecture.
