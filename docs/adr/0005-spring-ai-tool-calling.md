# ADR-0005: Spring AI assistant with scoped tool calling

- **Status:** Accepted
- **Date:** 2026-12-28

## Context

Users should be able to ask questions such as "what is in stock?" or "show my recent orders" and get answers grounded in live service data, not model hallucinations.

## Decision

- `ai-service` uses **Spring AI 2.1.1** with the Google GenAI starter (`gemini-3.5-flash-lite` by default, override with `AI_MODEL`), configured with `GEMINI_API_KEY`.
- Three tool components expose read-only operations over Eureka-discovered services via `@LoadBalanced RestClient`:
  - `CatalogTools`: `list_products`, `get_product` → catalog-service
  - `InventoryTools`: `get_product_stock` → inventory-service
  - `OrderTools`: `list_my_orders` → order-service, forwarding the caller's `Authorization` header from Spring AI's `ToolContext`
- `ChatService` installs a system prompt that forbids inventing prices, stock or order details and configures the tools as defaults. Responses are truncated before being returned to the model to bound prompt size.
- `POST /api/ai/chat` requires a valid JWT and returns `{ "reply": "..." }`; model or upstream failures become HTTP 502 with a safe message.
- Because Spring AI fails fast when no API key is present, the service is opt-in: separate Compose profile (`ai`) and optional Kubernetes manifest.

## Consequences

- Positive: answers are grounded in the same services the UI uses; authorization scoping is preserved for orders; no vector database needed for this use case.
- Negative: the assistant is read-only (it cannot place orders), depends on an external free-tier API key, and needs the other services to be up to answer data questions.
