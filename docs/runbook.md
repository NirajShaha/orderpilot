# OrderPilot Runbook

## 1. Local development (Docker Compose)

```powershell
cd C:\Users\niraj\projects\orderpilot

# 1. Start infra (Postgres, MySQL, Redis, RabbitMQ, RustFS, Kafka)
docker compose up -d

# 2. Start all 8 backend services (frontend is separate, see below)
docker compose --profile apps up -d --build

# 3. Optional: AI assistant (needs GEMINI_API_KEY in this shell)
$env:GEMINI_API_KEY = ((Get-Content ..\nightcli\.env | Where-Object { $_ -match '^\s*GEMINI_API_KEY\s*=' } | Select-Object -First 1) -split '=', 2)[1].Trim().Trim('"').Trim("'")
docker compose --profile apps --profile ai up -d --build

# 4. Optional: run the frontend in Docker instead of `bun dev`
docker compose --profile apps --profile ai --profile web up -d --build
```

| Entry point | URL |
|---|---|
| API gateway | http://localhost:8080 |
| Frontend (dev) | http://localhost:3000 (`cd frontend; bun install; bun dev`) |
| RabbitMQ management | http://localhost:15672 (`orderpilot` / `orderpilot`) |
| RustFS console | http://localhost:9001 (`orderpilot` / `orderpilot`) |
| RustFS S3 API | http://localhost:9000 |

If Docker was busy building images and Compose exits with `dependency failed to start: container orderpilot-rabbitmq is unhealthy` (or Kafka), the build used all CPU and healthchecks timed out. The infra containers recover on their own. Start the remaining containers without rebuilding:

```powershell
docker compose --profile apps up -d
```

### Health checklist

```powershell
docker compose --profile apps ps
curl.exe -s http://localhost:8080/actuator/health
curl.exe -s http://localhost:8080/api/catalog/products

# Eureka registrations
docker exec orderpilot-discovery-server wget -qO- --header="Accept: application/json" http://localhost:8761/eureka/apps

# Recent saga logs
docker logs orderpilot-order-service --tail 80
docker logs orderpilot-inventory-service --tail 80
docker logs orderpilot-payment-service --tail 80
```

Full order smoke (admin creates product + stock, customer orders, invoice downloads):

```powershell
$admin = (Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login -ContentType "application/json" -Body (@{ email = "alice@example.com"; password = "password123" } | ConvertTo-Json)).accessToken
$bob   = (Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login -ContentType "application/json" -Body (@{ email = "bob@example.com"; password = "password123" } | ConvertTo-Json)).accessToken
$product = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/catalog/products -ContentType "application/json" -Headers @{ Authorization = "Bearer $admin" } -Body (@{ name = "Runbook Mouse $(Get-Random)"; description = "runbook check"; price = 1499.00; currency = "INR" } | ConvertTo-Json)
Invoke-RestMethod -Method Put -Uri "http://localhost:8080/api/inventory/stock/$($product.id)" -ContentType "application/json" -Headers @{ Authorization = "Bearer $admin" } -Body (@{ availableQuantity = 5 } | ConvertTo-Json)
$order = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/orders -ContentType "application/json" -Headers @{ Authorization = "Bearer $bob" } -Body (@{ items = @(@{ productId = $product.id; quantity = 2 }) } | ConvertTo-Json -Depth 5)
Start-Sleep -Seconds 12
(Invoke-RestMethod "http://localhost:8080/api/orders/$($order.id)" -Headers @{ Authorization = "Bearer $bob" }).status   # expect CONFIRMED
$inv = Invoke-RestMethod "http://localhost:8080/api/orders/$($order.id)/invoice-url" -Headers @{ Authorization = "Bearer $bob" }
curl.exe -s -o "$env:TEMP\invoice.pdf" -w "%{http_code} %{content_type}`n" "$($inv.url)"   # expect 200 application/pdf
```

### Reset local data

```powershell
docker compose --profile apps --profile ai --profile web down -v   # WARNING: deletes Postgres/MySQL/Kafka/RustFS/Redis/RabbitMQ volumes
docker compose up -d
```

After a reset, register a user through `/register`, then promote it to admin:

```powershell
docker exec orderpilot-postgres psql -U orderpilot -d orderpilot_auth -c "UPDATE users SET role='ADMIN' WHERE email='you@example.com';"
```

---

## 2. Kubernetes (kind)

```powershell
# Free ports 8080/9000 (and 3000) used by Compose
docker compose --profile apps --profile ai --profile web down

# One-command deploy: creates kind cluster, builds/loads images, installs ingress-nginx + metrics-server, applies k8s/
.\k8s\deploy.ps1
```

See [k8s/README.md](../k8s/README.md) for manifest layout, optional AI service, HPA checks and cleanup.

Rebuild after code changes:

```powershell
.\k8s\build-images.ps1
kubectl -n orderpilot rollout restart deployment/<name>
kubectl -n orderpilot rollout status deployment/<name>
```

---

## 3. CI/CD (GitHub Actions)

| Workflow | Trigger | What it does |
|---|---|---|
| `CI` (`.github/workflows/ci.yml`) | PR, push to `main`, manual | gitleaks full-history scan + backend `mvn -B -ntp verify` (107 unit tests) + frontend `bun audit --production --audit-level=high`, `bun run lint`, `bun run build` |
| `CD` (`.github/workflows/cd.yml`) | push to `main`, manual | Matrix build + push of 10 images to GHCR (`sha-<commit>`, `latest`), **Trivy** HIGH/CRITICAL scan + CycloneDX SBOM per image → kind cluster on runner → load commit images → apply `k8s/` with commit tag → wait rollouts → `scripts/k8s-smoke.sh` full order + invoice check |

Failure triage:
- **Image build job failed:** open the matrix job log; backend jobs build the corresponding Maven module, frontend job builds `frontend/Dockerfile`.
- **kind deploy job failed before smoke:** download logs from the `Collect diagnostics on failure` step; check `kubectl -n orderpilot get pods`, events, init containers waiting on dependencies.
- **Smoke failed:** check API through ingress, order status, notification/payment logs in the diagnostics block. Re-run via **Actions → CD → Run workflow**.

Rollback: images are tagged per commit, so redeploy an earlier tag with `kubectl -n orderpilot set image` (or re-run the CD workflow for the older commit after a revert). No cloud resources exist outside GHCR packages.

---

## 4. Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| Gateway returns `503 Unable to find instance for ...` right after startup | Services not yet registered in Eureka / gateway cache not refreshed | Wait 30–90 s (JVM startup is slow under load), check Eureka apps endpoint, retry. In kind check pods are Ready. |
| `mvn package` fails renaming `*.jar.original` on Windows | Local `java -jar` service still holds the jar | Stop the running Java processes, then rebuild. |
| RabbitMQ container exits (1) on first start | Volume ownership after manual volume edits | `docker compose down` then `up -d`; if still failing, `docker compose down -v` (destroys local data). |
| `docker compose up --build` ends with unhealthy dependency | Parallel Maven build starved healthchecks | Run `docker compose --profile apps up -d` again without rebuilding; wait for infra healthy. |
| Product image upload fails with CORS error | RustFS S3 API not allowing the browser origin | `docker-compose.yml` / ConfigMap must have `RUSTFS_CORS_ALLOWED_ORIGINS` containing the frontend origin (`http://localhost:3000` in Compose, `http://localhost:8080` in kind); recreate RustFS. |
| Presigned URL points to `rustfs:9000` from the browser | `S3_PUBLIC_ENDPOINT` missing/mismatched | Set `S3_PUBLIC_ENDPOINT=http://localhost:9000` (both Compose and kind). |
| `/assistant` shows "AI assistant is temporarily unavailable" | `ai-service` not running, missing `GEMINI_API_KEY`, or upstream Gemini failure | Start with `--profile ai` and key loaded (Compose) or apply `k8s/optional/ai-service.yaml` with secret; check `ai-service` logs for `Incomplete Google GenAI configuration`. |
| Order stays `PENDING` then `CANCELLED` | Insufficient stock, total above 50,000 (mock decline), or 30 s expiry | Check inventory stock, payment DB (`payments.status`), notification DB; re-order with valid stock/amount. |
| After restart previously placed orders do not change | Consumers use `auto-offset-reset: latest` | Expected for local dev; create a new order to exercise the saga. |
| `kind create cluster` fails with port in use | Compose still binds 8080/9000 | Stop Compose containers first. |
| HPA shows `<unknown>` metrics | metrics-server not ready or TLS rejected | Wait 60 s; ensure `--kubelet-insecure-tls` patch from `deploy.ps1` was applied; `kubectl top pods -n orderpilot`. |
| Frontend loads but API calls fail | Gateway not running or `API_URL` wrong | Browser calls same-origin `/api/*`; Next rewrites to `API_URL` (default `http://localhost:8080`, in K8s `http://api-gateway:8080`). Check gateway health. |

---

## 5. Secret rotation (local/demo)

| Secret | Where it is used | Steps |
|---|---|---|
| `JWT_SECRET` | auth (signing) + all resource servers (validation) | Change in Compose env / `k8s/01-config.yaml`, recreate all services. All existing tokens become invalid. |
| DB credentials | Compose infra + `orderpilot-secrets` | Change in DB and app env consistently; local dev can reset volumes. |
| `GEMINI_API_KEY` | `ai-service` only | Replace in shell env (Compose) or recreate `orderpilot-ai-secret` (kind) and restart `ai-service`. Never commit it. |
| GHCR access | GitHub Actions `GITHUB_TOKEN` | Managed by GitHub; rotate PATs if using personal tokens for local pushes. |
