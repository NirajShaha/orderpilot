param(
    [switch]$SkipBuild,
    [switch]$WithAi,
    [switch]$Delete
)

$ErrorActionPreference = "Continue"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (-not (Get-Command kind -ErrorAction SilentlyContinue)) { throw "kind is required (https://kind.sigs.k8s.io/docs/user/quick-start/#installation)" }
if (-not (Get-Command kubectl -ErrorAction SilentlyContinue)) { throw "kubectl is required" }
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw "docker is required" }

$clusterName = "orderpilot"

if ($Delete) {
    kind delete cluster --name $clusterName
    exit 0
}

$existing = (cmd /c "kind get clusters 2>nul" | Out-String)
if (-not ($existing -match "(?m)^$clusterName\s*$")) {
    Write-Host "Creating kind cluster '$clusterName' ..."
    kind create cluster --name $clusterName --config k8s/kind-config.yaml
    if ($LASTEXITCODE -ne 0) { throw "kind create cluster failed" }
} else {
    Write-Host "kind cluster '$clusterName' already exists."
}

if (-not $SkipBuild) {
    & "$PSScriptRoot/build-images.ps1" -WithAi:$WithAi
    if ($LASTEXITCODE -ne 0) { throw "image build failed" }
}

Write-Host "Preloading infrastructure images into kind ..."
$infraImages = @(
    "postgres:17-alpine",
    "mysql:8.4",
    "redis:7.4-alpine",
    "rabbitmq:4-management-alpine",
    "apache/kafka:4.4.0",
    "rustfs/rustfs:1.1.0",
    "busybox:1.37"
)
$imageCache = Join-Path $env:TEMP "orderpilot-kind-images"
New-Item -ItemType Directory -Force -Path $imageCache | Out-Null
foreach ($img in $infraImages) {
    $safeName = ($img -replace "[/:]", "_") + ".tar"
    $tar = Join-Path $imageCache $safeName
    docker pull --platform linux/amd64 $img | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "docker pull failed for $img" }
    docker save --platform linux/amd64 $img -o $tar
    if ($LASTEXITCODE -ne 0) { throw "docker save failed for $img" }
    kind load image-archive $tar --name $clusterName
    if ($LASTEXITCODE -ne 0) { throw "kind load failed for $img" }
    Remove-Item $tar -ErrorAction SilentlyContinue
}

Write-Host "Installing ingress-nginx (controller-v1.15.1) ..."
kubectl apply -f https://raw.githubusercontent.com/kubernetes/ingress-nginx/controller-v1.15.1/deploy/static/provider/kind/deploy.yaml
if ($LASTEXITCODE -ne 0) { throw "ingress-nginx apply failed" }
kubectl wait --namespace ingress-nginx --for=condition=Ready pod --selector=app.kubernetes.io/component=controller --timeout=240s
if ($LASTEXITCODE -ne 0) { throw "ingress-nginx did not become ready" }

Write-Host "Installing metrics-server (v0.9.2) for HPA ..."
kubectl apply -f https://github.com/kubernetes-sigs/metrics-server/releases/download/v0.9.2/components.yaml
if ($LASTEXITCODE -ne 0) { throw "metrics-server apply failed" }
$metricsArgs = kubectl -n kube-system get deployment metrics-server -o jsonpath='{.spec.template.spec.containers[0].args}' 2>$null
if ($metricsArgs -notmatch "kubelet-insecure-tls") {
    kubectl patch deployment metrics-server -n kube-system --type=json --patch-file "$root\k8s\metrics-server-patch.json"
    if ($LASTEXITCODE -ne 0) { throw "metrics-server patch failed" }
}
kubectl -n kube-system rollout status deployment/metrics-server --timeout=180s
if ($LASTEXITCODE -ne 0) { throw "metrics-server did not become ready" }

Write-Host "Applying OrderPilot manifests ..."
kubectl apply -k k8s
if ($LASTEXITCODE -ne 0) { throw "kubectl apply -k k8s failed" }

$statefulSets = @("postgres", "mysql", "redis", "rabbitmq", "kafka", "rustfs")
foreach ($name in $statefulSets) {
    kubectl -n orderpilot rollout status "statefulset/$name" --timeout=420s
    if ($LASTEXITCODE -ne 0) { throw "statefulset/$name not ready" }
}

$deployments = @("discovery-server", "auth-service", "catalog-service", "inventory-service", "order-service", "payment-service", "notification-service", "api-gateway", "frontend")
foreach ($name in $deployments) {
    kubectl -n orderpilot rollout status "deployment/$name" --timeout=600s
    if ($LASTEXITCODE -ne 0) { throw "deployment/$name not ready" }
}

if ($WithAi) {
    if ([string]::IsNullOrWhiteSpace($env:GEMINI_API_KEY)) {
        Write-Warning "GEMINI_API_KEY is not set; skipping ai-service. Set it and rerun with -WithAi -SkipBuild."
    } else {
        kubectl -n orderpilot create secret generic orderpilot-ai-secret --from-literal="GEMINI_API_KEY=$($env:GEMINI_API_KEY)" --dry-run=client -o yaml | kubectl apply -f -
        if ($LASTEXITCODE -ne 0) { throw "creating orderpilot-ai-secret failed" }
        kubectl apply -f k8s/optional/ai-service.yaml
        if ($LASTEXITCODE -ne 0) { throw "applying ai-service failed" }
        kubectl -n orderpilot rollout status deployment/ai-service --timeout=420s
        if ($LASTEXITCODE -ne 0) { throw "ai-service not ready" }
    }
}

Write-Host ""
Write-Host "OrderPilot is running on kind."
Write-Host "  App:      http://localhost:8080"
Write-Host "  API:      http://localhost:8080/api/catalog/products"
Write-Host "  Pods:     kubectl -n orderpilot get pods"
Write-Host "  HPA:      kubectl -n orderpilot get hpa"
Write-Host "  Cleanup:  .\k8s\deploy.ps1 -Delete"
