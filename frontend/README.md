# OrderPilot Frontend

Next.js 16.5 (App Router, React 19, Tailwind CSS v4) customer & admin UI for OrderPilot.

## Pages

| Route | What it does |
|---|---|
| `/` | Storefront: products, live stock, search, add to cart |
| `/login`, `/register` | JWT auth (stored in localStorage, verified via `/api/auth/me`) |
| `/cart` | Cart with quantities, totals and order placement |
| `/orders` | Order history with automatic status refresh |
| `/orders/[id]` | Live saga progress, invoice PDF download |
| `/admin` | ADMIN only: create/edit/deactivate products, set stock, upload images (presigned RustFS PUT), review recent orders across all customers |
| `/assistant` | Spring AI chat assistant (catalog, stock and order tools) with markdown rendering and multi-turn history |

All browser requests go to same-origin `/api/...`; Next.js rewrites proxy them to the API gateway (`API_URL`, default `http://localhost:8080`), so the browser never needs CORS against the Java services.

## Run locally

Backend gateway must be running on `http://localhost:8080` (for example `docker compose --profile apps --profile ai up -d` from the repo root; set `GEMINI_API_KEY` for `/assistant`).

```bash
bun install
bun dev
```

Open http://localhost:3000.

Or run the frontend in Docker instead of Bun (from the repo root):

```powershell
docker compose --profile apps --profile ai --profile web up -d --build
```

```bash
bun run lint     # ESLint (Next.js config)
bun run build    # production build
bun start        # serve production build
```

## Environment

| Variable | Default | Purpose |
|---|---|---|
| `API_URL` | `http://localhost:8080` | Gateway base URL used by the `/api/*` rewrite proxy |
