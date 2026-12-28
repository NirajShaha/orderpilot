#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
NAMESPACE="${NAMESPACE:-orderpilot}"
SUFFIX="$(date +%s)"
ADMIN_EMAIL="ci-admin-${SUFFIX}@example.com"
CUSTOMER_EMAIL="ci-customer-${SUFFIX}@example.com"
PASSWORD="password123"

echo "Waiting for OrderPilot API at ${BASE_URL} ..."
ready=0
for _ in $(seq 1 60); do
  if curl -fsS --max-time 5 "${BASE_URL}/api/catalog/products" > /dev/null 2>&1; then
    ready=1
    break
  fi
  sleep 5
done
if [ "${ready}" -ne 1 ]; then
  echo "API did not become ready at ${BASE_URL}" >&2
  exit 1
fi

echo "Registering admin and customer ..."
curl -fsS -X POST "${BASE_URL}/api/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${ADMIN_EMAIL}\",\"password\":\"${PASSWORD}\",\"fullName\":\"CI Admin\"}" > /dev/null
curl -fsS -X POST "${BASE_URL}/api/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${CUSTOMER_EMAIL}\",\"password\":\"${PASSWORD}\",\"fullName\":\"CI Customer\"}" > /dev/null

kubectl -n "${NAMESPACE}" exec postgres-0 -- \
  psql -U orderpilot -d orderpilot_auth \
  -c "UPDATE users SET role = 'ADMIN' WHERE email = '${ADMIN_EMAIL}';" > /dev/null

ADMIN_TOKEN="$(curl -fsS -X POST "${BASE_URL}/api/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${ADMIN_EMAIL}\",\"password\":\"${PASSWORD}\"}" | jq -r .accessToken)"
CUSTOMER_TOKEN="$(curl -fsS -X POST "${BASE_URL}/api/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${CUSTOMER_EMAIL}\",\"password\":\"${PASSWORD}\"}" | jq -r .accessToken)"
[ -n "${ADMIN_TOKEN}" ] && [ "${ADMIN_TOKEN}" != "null" ]
[ -n "${CUSTOMER_TOKEN}" ] && [ "${CUSTOMER_TOKEN}" != "null" ]

echo "Creating product and stock as admin ..."
PRODUCT_ID="$(curl -fsS -X POST "${BASE_URL}/api/catalog/products" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -d "{\"name\":\"CI Smoke Mouse ${SUFFIX}\",\"description\":\"Created by the CD smoke test\",\"price\":1499.00,\"currency\":\"INR\"}" | jq -r .id)"
[ -n "${PRODUCT_ID}" ] && [ "${PRODUCT_ID}" != "null" ]

curl -fsS -X PUT "${BASE_URL}/api/inventory/stock/${PRODUCT_ID}" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -d '{"availableQuantity":5}' > /dev/null

echo "Placing order as customer ..."
ORDER_ID="$(curl -fsS -X POST "${BASE_URL}/api/orders" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ${CUSTOMER_TOKEN}" \
  -d "{\"items\":[{\"productId\":${PRODUCT_ID},\"quantity\":2}]}" | jq -r .id)"
[ -n "${ORDER_ID}" ] && [ "${ORDER_ID}" != "null" ]
echo "Order ${ORDER_ID} created; waiting for saga ..."

STATUS="PENDING"
for _ in $(seq 1 60); do
  STATUS="$(curl -fsS "${BASE_URL}/api/orders/${ORDER_ID}" \
    -H "Authorization: Bearer ${CUSTOMER_TOKEN}" | jq -r .status)"
  if [ "${STATUS}" = "CONFIRMED" ]; then
    break
  fi
  if [ "${STATUS}" = "CANCELLED" ]; then
    echo "Order was cancelled unexpectedly" >&2
    exit 1
  fi
  sleep 2
done
if [ "${STATUS}" != "CONFIRMED" ]; then
  echo "Order did not reach CONFIRMED (last status: ${STATUS})" >&2
  exit 1
fi

echo "Verifying invoice PDF download from RustFS ..."
INVOICE_URL="$(curl -fsS "${BASE_URL}/api/orders/${ORDER_ID}/invoice-url" \
  -H "Authorization: Bearer ${CUSTOMER_TOKEN}" | jq -r .url)"
INVOICE_FILE="$(mktemp)"
curl -fsS "${INVOICE_URL}" -o "${INVOICE_FILE}"
if ! head -c 5 "${INVOICE_FILE}" | grep -q '%PDF-'; then
  echo "Invoice download is not a PDF" >&2
  exit 1
fi
INVOICE_BYTES="$(wc -c < "${INVOICE_FILE}" | tr -d ' ')"
rm -f "${INVOICE_FILE}"

echo "Verifying frontend through Ingress ..."
curl -fsS "${BASE_URL}/" | grep -q "OrderPilot"

echo "Smoke test passed: order ${ORDER_ID} CONFIRMED, invoice ${INVOICE_BYTES} bytes, frontend served."
