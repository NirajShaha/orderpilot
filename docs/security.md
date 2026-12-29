# OrderPilot Security Notes

This is a portfolio project that runs **locally at zero cost**. The controls below are implemented and tested; the gaps are listed honestly so nothing is overclaimed.

## Implemented controls

- **Authentication:** `auth-service` hashes passwords with BCrypt, normalizes email, and issues 1-hour HS256 JWTs (`sub`, `email`, `name`, `role`, `iss=orderpilot-auth`). Every other service is an OAuth2 resource server validating signature, expiry and issuer.
- **Login brute-force lockout:** `auth-service` counts failed logins per email in Redis (`auth:login:attempts:<email>`). After 5 failures the account is locked for 15 minutes and returns `429 Too Many Requests`; a successful login clears the counter. Both limits are configurable (`LOGIN_MAX_ATTEMPTS`, `LOGIN_LOCK_DURATION`).
- **Authorization:**
  - catalog writes, stock updates, reservations, payment admin API require `ROLE_ADMIN` (`@PreAuthorize` + method security)
  - orders, payments, notifications and the AI assistant require a valid JWT
  - order and invoice reads verify ownership (`order.userId == sub`), admins may read any order; other users' order ids return `404` instead of `403` so ids are not confirmed
  - the AI `list_my_orders` tool only receives the caller's own `Authorization` header through Spring AI `ToolContext`
- **Input validation:** Bean Validation on every request DTO (email, password length 8–72, quantity bounds, price/amount `@Digits`, currency `[A-Za-z]{3}`, message size ≤ 2000).
- **SQL injection:** Spring Data JPA / parameterized queries only; Flyway owns all DDL.
- **Secrets:** no real credentials or API keys are committed. `JWT_SECRET`, `GEMINI_API_KEY`, DB/S3 creds come from environment variables; local-dev defaults (`orderpilot`) exist only for the disposable local stack and are obvious in `docker-compose.yml` / `k8s/01-config.yaml`.
- **Object storage:** RustFS buckets are private; browsers only get short-lived presigned URLs (10 min for product images, 15 min for invoices). CORS is restricted to explicit localhost origins. Image keys are server-generated under `products/{id}/{uuid}.{ext}`; content types are allow-listed (`image/png`, `image/jpeg`, `image/webp`); setting an image verifies the key prefix, `HEAD` object existence and the 5 MB size limit server-side.
- **Upload flow:** the browser uploads directly to RustFS with a presigned PUT that signs `content-type`; catalog-service never accepts raw file bytes.
- **Transport to browser:** the frontend proxies `/api/*` through Next.js same-origin rewrites, so no wildcard CORS is opened on backend services.
- **Security headers:** Next.js sets `Content-Security-Policy`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy` (camera/microphone/geolocation disabled) and disables the `X-Powered-By` header.
- **Error messages:** Spring Boot 4 `spring.web.error.include-message: always` is enabled so API errors are useful in this demo; stack traces and exception classes remain disabled.
- **Supply chain & CI checks:**
  - `.github/workflows/ci.yml` runs **gitleaks** over full git history (`.gitleaks.toml` extends the default rules) and `bun audit --production --audit-level=high` on the frontend.
  - `.github/workflows/cd.yml` scans every one of the 10 images with **Trivy** (`HIGH`/`CRITICAL`, fixed vulnerabilities only) and publishes a CycloneDX **SBOM** artifact per image (14-day retention).
  - Base images run `apk upgrade --no-cache` at build time; transitive Maven CVEs found by Trivy (`guava`, `lz4-java`, `snappy-java`) are pinned to patched versions in the root `pom.xml`; the frontend runner removes npm (bundled `node-tar` had CVEs and npm is not needed at runtime).
  - Dependabot (`.github/dependabot.yml`) checks Maven, Bun, GitHub Actions and Docker weekly, grouping minor/patch updates.

## Known limitations (do not claim otherwise)

- JWT signing uses a **shared HS256 secret** across services; production should use asymmetric keys via OIDC/JWKS, refresh tokens and revocation.
- Tokens live in `localStorage` in the frontend; a production app should prefer `HttpOnly` cookies with CSRF protection.
- `orderpilot-ai-secret` / local dev Secret values are plain Kubernetes `Secret` (base64 only). Production needs External Secrets, sealed-secrets, SOPS or a cloud secret manager.
- No global rate limiting or WAF; only per-account login lockout (keyed by email in Redis). No email verification or password reset.
- The CSP allows `'unsafe-inline'` and `'unsafe-eval'` scripts because Next.js needs them; a stricter nonce-based CSP belongs in production.
- Mock payment provider is intentionally fake and declines amounts above 50,000.
- Image scanning is fixed-vulnerability HIGH/CRITICAL only (Trivy OS + library). There is no DAST/pen test, runtime admission policy, or image signing yet.
- The local stack has no TLS; ingress-nginx runs HTTP on localhost. Production would terminate TLS at the ingress/load balancer.
- Kafka/RabbitMQ/DBs are single-node with local dev credentials and no network policies in kind.

## Reporting a problem

This is a personal portfolio repository. Please open a GitHub issue (do not paste real secrets or personal data).
