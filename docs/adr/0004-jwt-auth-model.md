# ADR-0004: Self-issued HS256 JWTs validated as resource servers

- **Status:** Accepted
- **Date:** 2026-12-28

## Context

The platform is a set of stateless Spring Boot services behind a gateway. It needs authenticated customers, an admin role for catalog and inventory writes, and ownership checks on orders — without running a separate identity provider.

## Decision

- `auth-service` owns users (PostgreSQL + Flyway), hashes passwords with BCrypt, and issues 1-hour **HS256 JWTs** with claims `sub` (user id), `email`, `name`, `role` and issuer `orderpilot-auth`.
- The signing secret is `JWT_SECRET` (environment variable; a clearly local-dev default exists in `application.yml`).
- Every other service is an OAuth2 resource server validating the same secret and issuer; the custom `role` claim is mapped to `ROLE_*` authorities.
- Authorization is enforced with Spring Security: public reads for catalog products, images and stock; `@PreAuthorize("hasRole('ADMIN')")` on admin writes; order/payment/notification/assistant endpoints require a valid token; order reads check `order.userId == sub || role == ADMIN` and return 404 for other users' orders to avoid leaking ids.
- The AI assistant forwards the caller's `Authorization` header into its order tool so it can only list that user's orders.
- The Next.js frontend stores the token in `localStorage`, verifies it with `/api/auth/me`, and attaches it as a Bearer header to same-origin `/api/*` requests proxied by Next rewrites.

## Consequences

- Positive: zero cost, stateless verification in every service, simple local development.
- Negative: a shared symmetric secret means any service could mint tokens and rotation requires restarting all services; no refresh tokens or revocation list. Production would use an OIDC provider with asymmetric keys (JWKS) and short-lived access + refresh tokens.
