# OrderPilot Security Notes

This is a portfolio project that runs **locally at zero cost**. The controls below are implemented and tested; the gaps are listed honestly so nothing is overclaimed.

## Implemented controls

- **Authentication:** `auth-service` hashes passwords with BCrypt, normalizes email, and issues 1-hour HS256 JWTs (`sub`, `email`, `name`, `role`, `iss=orderpilot-auth`). Every other service is an OAuth2 resource server validating signature, expiry and issuer.
- **Authorization:**
  - catalog writes, stock updates, reservations, payment admin API require `ROLE_ADMIN` (`@PreAuthorize` + method security)
  - orders, payments, notifications and the AI assistant require a valid JWT
  - order and invoice reads verify ownership (`order.userId == sub`), admins may read any order; other users' order ids return `404` instead of `403` so ids are not confirmed
  - the AI `list_my_orders` tool only receives the caller's own `Authorization` header through Spring AI `ToolContext`
- **Input validation:** Bean Validation on every request DTO (email, password length 8–72, quantity bounds, price/amount `@Digits`, currency `[A-Za-z]{3}`, message size ≤ 2000).
- **SQL injection:** Spring Data JPA / parameterized queries only; Flyway owns all DDL.
- **Secrets:** no real credentials or API keys are committed. `JWT_SECRET`, `GEMINI_API_KEY`, DB/S3 creds come from environment variables; local-dev defaults (`orderpilot`) exist only for the disposable local stack and are obvious in `docker-compose.yml` / `k8s/01-config.yaml`.
- **Object storage:** RustFS buckets are private; browsers only get short-lived presigned URLs (10 min for product images, 15 min for invoices). CORS is restricted to explicit localhost origins. Image keys are server-generated under `products/{id}/{uuid}.{ext}`; content types are allow-listed (`image/png`, `image/jpeg`, `image/webp`); setting an image verifies the key prefix and `HEAD` object existence.
- **Upload flow:** the browser uploads directly to RustFS with a presigned PUT that signs `content-type`; catalog-service never accepts raw file bytes.
- **Transport to browser:** the frontend proxies `/api/*` through Next.js same-origin rewrites, so no wildcard CORS is opened on backend services.
- **Error messages:** Spring Boot 4 `spring.web.error.include-message: always` is enabled so API errors are useful in this demo; stack traces and exception classes remain disabled.
- **Dependencies:** Maven and Bun lockfiles are committed; Dependabot-friendly standard manifests.

## Known limitations (do not claim otherwise)

- JWT signing uses a **shared HS256 secret** across services; production should use asymmetric keys via OIDC/JWKS, refresh tokens and revocation.
- Tokens live in `localStorage` in the frontend; a production app should prefer `HttpOnly` cookies with CSRF protection.
- `orderpilot-ai-secret` / local dev Secret values are plain Kubernetes `Secret` (base64 only). Production needs External Secrets, sealed-secrets, SOPS or a cloud secret manager.
- No rate limiting / WAF / account lockout; no email verification or password reset.
- Mock payment provider is intentionally fake and declines amounts above 50,000.
- Docker images are not scanned by Trivy in the current CD workflow; adding image scanning and SBOM generation is a clear next step.
- The local stack has no TLS; ingress-nginx runs HTTP on localhost. Production would terminate TLS at the ingress/load balancer.
- Kafka/RabbitMQ/DBs are single-node with local dev credentials and no network policies in kind.

## Reporting a problem

This is a personal portfolio repository. Please open a GitHub issue (do not paste real secrets or personal data).
