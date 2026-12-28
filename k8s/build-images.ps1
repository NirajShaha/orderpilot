param(
    [switch]$WithAi
)

$ErrorActionPreference = "Continue"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw "docker is required" }
if (-not (Get-Command kind -ErrorAction SilentlyContinue)) { throw "kind is required (https://kind.sigs.k8s.io/docs/user/quick-start/#installation)" }

$backendServices = @(
    "discovery-server",
    "auth-service",
    "catalog-service",
    "inventory-service",
    "order-service",
    "payment-service",
    "notification-service",
    "api-gateway"
)
if ($WithAi) {
    $backendServices += "ai-service"
}

foreach ($service in $backendServices) {
    $image = "ghcr.io/nirajshaha/orderpilot-${service}:local"
    Write-Host "Building $image ..."
    docker build -f Dockerfile --build-arg "SERVICE=$service" -t $image .
    if ($LASTEXITCODE -ne 0) { throw "docker build failed for $service" }
    kind load docker-image $image --name orderpilot
    if ($LASTEXITCODE -ne 0) { throw "kind load failed for $service" }
}

$frontendImage = "ghcr.io/nirajshaha/orderpilot-frontend:local"
Write-Host "Building $frontendImage ..."
docker build -t $frontendImage frontend
if ($LASTEXITCODE -ne 0) { throw "docker build failed for frontend" }
kind load docker-image $frontendImage --name orderpilot
if ($LASTEXITCODE -ne 0) { throw "kind load failed for frontend" }

Write-Host "All images built and loaded into kind cluster 'orderpilot'."
