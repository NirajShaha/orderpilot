# OrderPilot on Kubernetes (kind)

Zero-cost local Kubernetes lab: one [kind](https://kind.sigs.k8s.io/) cluster runs the full OrderPilot stack — 6 stateful infra services and the Java + Next.js apps — with probes, ConfigMap/Secret, Ingress and HPA.

```
Browser ──▶ localhost:8080 ──▶ Ingress (ingress-nginx)
                                ├── /api ──▶ api-gateway:8080 ──▶ Eureka services
                                └── /    ──▶ frontend:3000 (Next.js)
Browser ──▶ localhost:9000 ──▶ NodePort 30090 ──▶ rustfs:9000 (presigned S3 URLs)
```

## Prerequisites

- Docker Desktop (running) with ~8 GB free memory
- [kind](https://kind.sigs.k8s.io/docs/user/quick-start/#installation) (tested with v0.33.0)
- `kubectl` (bundled with Docker Desktop is fine)
- Stop the Docker Compose stack first, because kind publishes host ports `8080` and `9000`:
  `docker compose --profile apps --profile ai down`

## One-command deploy (PowerShell)

```powershell
cd C:\Users\niraj\projects\orderpilot
.\k8s\deploy.ps1
```

The script:
1. Creates kind cluster `orderpilot` from `k8s/kind-config.yaml` (if missing)
2. Builds the 8 backend images + frontend image and loads them into kind (`k8s/build-images.ps1`)
3. Preloads the infrastructure images (`postgres`, `mysql`, `redis`, `rabbitmq`, `kafka`, `rustfs`, `busybox`) via `docker pull` / `docker save` / `kind load image-archive` — this avoids slow or stuck direct containerd pulls on Docker Desktop
4. Installs ingress-nginx (`controller-v1.15.1`) and metrics-server (`v0.9.2`, patched with `k8s/metrics-server-patch.json` to allow kind's self-signed kubelet certs)
5. Applies `kubectl apply -k k8s` and waits for every StatefulSet/Deployment rollout

First startup on a single-node kind cluster can take several minutes because 8 JVMs warm up together; pods have long startup probes so they are not killed while warming up.

Options:

| Flag | Effect |
|---|---|
| `-SkipBuild` | Reuse images already loaded in kind |
| `-WithAi` | Also build/load `ai-service` and deploy `k8s/optional/ai-service.yaml`; needs `$env:GEMINI_API_KEY` |
| `-Delete` | Delete the kind cluster |

With AI:

```powershell
$env:GEMINI_API_KEY = ((Get-Content ..\nightcli\.env | Where-Object { $_ -match '^\s*GEMINI_API_KEY\s*=' } | Select-Object -First 1) -split '=', 2)[1].Trim().Trim('"').Trim("'")
.\k8s\deploy.ps1 -WithAi
```

## Manual steps

```powershell
# 1. Cluster with ingress + RustFS host port mappings
kind create cluster --name orderpilot --config k8s/kind-config.yaml

# 2. Build images and load them into the kind node
.\k8s\build-images.ps1            # add -WithAi to also build ai-service

# 3. ingress-nginx + metrics-server
kubectl apply -f https://raw.githubusercontent.com/kubernetes/ingress-nginx/controller-v1.15.1/deploy/static/provider/kind/deploy.yaml
kubectl wait --namespace ingress-nginx --for=condition=Ready pod --selector=app.kubernetes.io/component=controller --timeout=240s

kubectl apply -f https://github.com/kubernetes-sigs/metrics-server/releases/download/v0.9.2/components.yaml
kubectl patch deployment metrics-server -n kube-system --type=json -p='[{"op":"add","path":"/spec/template/spec/containers/0/args/-","value":"--kubelet-insecure-tls"}]'

# 4. Apply the stack
kubectl apply -k k8s
kubectl -n orderpilot get pods -w
```

## What gets deployed

| Area | Resources |
|---|---|
| Namespace | `orderpilot` (`k8s/00-namespace.yaml`) |
| Config | ConfigMap `orderpilot-config` (service endpoints, storage, probes), Secret `orderpilot-secrets` (local dev creds only) |
| Infra | StatefulSets + headless Services + PVCs: `postgres`, `mysql` (catalog), `redis`, `rabbitmq`, `kafka` (KRaft), `rustfs`; plus NodePort `rustfs-host:30090` for host presigned URLs |
| Backend | Deployments + Services: `discovery-server` (8761), `auth-service` (8081), `catalog-service` (8082), `order-service` (8083), `inventory-service` (8084), `payment-service` (8085), `notification-service` (8086), `api-gateway` (8080) |
| Frontend | Deployment + Service `frontend` (3000), built with `frontend/Dockerfile` (Next.js standalone, `API_URL=http://api-gateway:8080`) |
| Optional | `k8s/optional/ai-service.yaml` (8087), needs Secret `orderpilot-ai-secret` with `GEMINI_API_KEY` |
| Traffic | Ingress `orderpilot`: `/api` → `api-gateway:8080`, `/` → `frontend:3000` |
| Scaling | HPA v2 (CPU 70%, 1→3 replicas): `api-gateway`, `catalog-service`, `frontend` |

Every app Pod has:
- **initContainers** that wait for its dependencies (`postgres`, `mysql`, `redis`, `rabbitmq`, `kafka`, `rustfs`, `discovery-server`)
- **startupProbe** → **readinessProbe** → **livenessProbe**: Spring Boot `/actuator/health/liveness` and `/actuator/health/readiness` (the public `/actuator/health/**` paths are permitted in each service's `SecurityConfig`), frontend `/`
- **Kafka/RabbitMQ** infra probes use TCP sockets (`9092`, `5672`) to avoid spawning JVM/Erlang CLI processes on every probe under local CPU contention
- CPU/memory **requests + limits** so the scheduler and HPA can work, and rolling updates use `maxSurge: 0, maxUnavailable: 1` so a single-node kind lab never runs two copies of every JVM during an update

## Verify

```powershell
kubectl -n orderpilot get pods
kubectl -n orderpilot get svc,ingress,hpa
kubectl -n orderpilot get pvc

# App
curl.exe -s http://localhost:8080/api/catalog/products
curl.exe -s -o NUL -w "%{http_code}`n" http://localhost:8080/

# HPA metrics (after ~1 minute of metrics-server running)
kubectl -n orderpilot get hpa
kubectl top pods -n orderpilot
```

Register/login in the UI at `<http://localhost:8080>`. Presigned image uploads and invoice downloads use `http://localhost:9000` (mapped to the RustFS NodePort by `k8s/kind-config.yaml`).

### AI service

```powershell
kubectl -n orderpilot create secret generic orderpilot-ai-secret --from-literal="GEMINI_API_KEY=$env:GEMINI_API_KEY"
kubectl apply -f k8s/optional/ai-service.yaml
kubectl -n orderpilot rollout status deployment/ai-service
```

### Useful commands

```powershell
kubectl -n orderpilot logs deployment/order-service --tail=100
kubectl -n orderpilot exec -it statefulset/postgres -- psql -U orderpilot -d orderpilot_order -c "select id,status,total_amount from orders order by created_at desc limit 5;"
kubectl -n orderpilot port-forward svc/rabbitmq 15672:15672   # management UI (orderpilot / orderpilot)
kubectl -n orderpilot port-forward svc/rustfs 9001:9001       # RustFS console
```

## Cleanup

```powershell
.\k8s\deploy.ps1 -Delete
# or: kind delete cluster --name orderpilot
```

## Notes & limits

- This is a **local zero-cost lab**, not a production topology: databases and queues run in-cluster with `ReadWriteOnce` PVCs on kind's local-path provisioner and single replicas. Production would use managed Postgres/MySQL/Redis/Kafka, replicated storage classes, PodDisruptionBudgets, anti-affinity, NetworkPolicies and external secret management.
- The dev Secret values live in `k8s/01-config.yaml` on purpose so the lab is reproducible; replace them with a real secret store for anything beyond local kind.
- HPA needs metrics-server; kind nodes serve self-signed kubelet certs, hence `--kubelet-insecure-tls` (applied by `deploy.ps1` from `metrics-server-patch.json`). HPA uses a 300 s scale-up stabilization window so JVM warm-up CPU spikes on a single-node kind cluster don't trigger unnecessary scale-ups; sustained load still scales to 3 replicas. Re-applying `kubectl apply -k k8s` resets Deployment replicas to 1; HPA scales them back as needed.
- Rebuilding an image after changes: `.\k8s\build-images.ps1` then `kubectl -n orderpilot rollout restart deployment/<name>` (or recreate the StatefulSet pod).
- `imagePullPolicy: IfNotPresent` lets kind use locally loaded images tagged `ghcr.io/nirajshaha/orderpilot-<service>:local`; a CI/CD pipeline can push the same names with a version tag instead.
