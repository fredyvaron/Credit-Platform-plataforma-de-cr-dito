#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
DEMO_PASSWORD="${SMOKE_DEMO_PASSWORD:-}"
CORRELATION_ID="${SMOKE_CORRELATION_ID:-smoke-$(date +%s)-$$}"
HEADERS_FILE="$(mktemp)"
trap 'rm -f "${HEADERS_FILE}"' EXIT

if [[ -z "${DEMO_PASSWORD}" ]]; then
  echo "SMOKE_DEMO_PASSWORD is required" >&2
  exit 1
fi

json_field() {
  python3 -c 'import json,sys; print(json.load(sys.stdin)[sys.argv[1]])' "$1"
}

check_correlation_id() {
  if ! grep -qi "x-correlation-id: ${CORRELATION_ID}" "${HEADERS_FILE}"; then
    echo "Missing X-Correlation-Id in response" >&2
    exit 1
  fi
}

wait_for_gateway() {
  for _ in $(seq 1 60); do
    if curl -fsS "${BASE_URL}/actuator/health" >/dev/null 2>&1; then
      return 0
    fi
    sleep 2
  done
  echo "Gateway did not become healthy at ${BASE_URL}" >&2
  exit 1
}

login() {
  local username="$1"
  curl --fail-with-body -sS -X POST "${BASE_URL}/api/auth/login" \
    -H "Content-Type: application/json" \
    -H "X-Correlation-Id: ${CORRELATION_ID}" \
    -D "${HEADERS_FILE}" \
    -d "{\"username\":\"${username}\",\"password\":\"${DEMO_PASSWORD}\"}" \
    | json_field token
  check_correlation_id
}

call() {
  local method="$1"
  local path="$2"
  local token="$3"
  local body="${4:-}"
  local args=(-sS --fail-with-body -X "${method}" "${BASE_URL}${path}"
    -H "Authorization: Bearer ${token}"
    -H "X-Correlation-Id: ${CORRELATION_ID}"
    -D "${HEADERS_FILE}")
  if [[ -n "${body}" ]]; then
    args+=(-H "Content-Type: application/json" -d "${body}")
  fi
  curl "${args[@]}"
  check_correlation_id
}

wait_for_gateway

echo "1/7 login demo users"
SALES_TOKEN="$(login asesor)"
RISK_TOKEN="$(login riesgo)"
BRANCH_TOKEN="$(login gerente)"
CASHIER_TOKEN="$(login cajero)"

stamp="$(date +%s)-$$"
# Documento único cuyo score en el buró simulado cae en GR3 (601-720, riesgo MEDIUM con los grupos
# por defecto). Replica SimulatedBureauClient: SHA-256 del documento normalizado, primeros 4 bytes.
document="$(python3 -c '
import hashlib, sys
base = sys.argv[1].replace("-", "").upper()
for n in range(100000):
    doc = f"SMOKE{base}{n}"
    value = int.from_bytes(hashlib.sha256(doc.encode()).digest()[:4], "big")
    score = 0 if value % 20 == 0 else 150 + value % 850
    if 601 <= score <= 720:
        print(doc)
        break
' "${stamp}")"
office_code="CENTRAL"

echo "2/7 resolve demo central office"
offices_json="$(call GET /api/offices "${RISK_TOKEN}")"
office_id="$(printf '%s' "${offices_json}" | python3 -c 'import json,sys; print(next(o["id"] for o in json.load(sys.stdin) if o["code"]=="CENTRAL"))')"

echo "3/7 create or update current risk policy with approval rules"
call PUT /api/policies/current "${RISK_TOKEN}" \
  "{\"policyName\":\"Smoke ${stamp}\",\"minScore\":60,\"maxAmountAutoApprove\":5000,\"lowRiskMinScore\":80,\"mediumRiskMinScore\":60,\"approvalRules\":[{\"minAmount\":0,\"maxAmount\":null,\"officeCode\":null,\"officeRiskLevel\":null,\"clientRiskLevel\":null,\"requiredRole\":\"GERENTE_RIESGO\",\"officeScoped\":false,\"priority\":0,\"active\":true},{\"minAmount\":0,\"maxAmount\":5000,\"officeCode\":\"${office_code}\",\"officeRiskLevel\":null,\"clientRiskLevel\":\"MEDIUM\",\"requiredRole\":\"GERENTE_SUCURSAL\",\"officeScoped\":false,\"priority\":10,\"active\":true}],\"changeReason\":\"Smoke test ${stamp}\"}" \
  >/dev/null

echo "4/7 create client assigned to the office"
client_id="$(call POST /api/clients "${SALES_TOKEN}" \
  "{\"documentNumber\":\"${document}\",\"fullName\":\"Smoke Test\",\"email\":\"smoke-${stamp}@example.test\",\"phone\":\"5550000\",\"segment\":\"STANDARD\",\"officeId\":${office_id},\"clientType\":\"PERSONA_NATURAL\",\"birthDate\":\"1990-05-15\"}" \
  | json_field id)"

echo "5/7 create credit, evaluate risk and resolve approval rule"
credit_json="$(call POST /api/credits "${SALES_TOKEN}" \
  "{\"clientId\":${client_id},\"requestedAmount\":1000,\"termMonths\":12,\"monthlyIncome\":2000000,\"otherMonthlyObligations\":0,\"incomeProofReference\":\"smoke/${stamp}/ingresos.pdf\",\"pep\":false,\"foreignTaxResident\":false}")"
credit_id="$(printf '%s' "${credit_json}" | json_field id)"
risk_result="$(printf '%s' "${credit_json}" | json_field riskResult)"
[[ "${risk_result}" == "APPROVED" ]] || {
  echo "Unexpected risk result: ${risk_result}" >&2
  exit 1
}
[[ "$(printf '%s' "${credit_json}" | json_field clientRiskLevel)" == "MEDIUM" ]] || {
  echo "Unexpected client risk level" >&2
  exit 1
}
[[ "$(printf '%s' "${credit_json}" | json_field requiredApprovalRole)" == "GERENTE_SUCURSAL" ]] || {
  echo "Unexpected approval rule" >&2
  exit 1
}

echo "6/7 approve credit with the required role"
approved_json="$(call POST "/api/credits/${credit_id}/approve" "${BRANCH_TOKEN}")"
[[ "$(printf '%s' "${approved_json}" | json_field status)" == "APPROVED" ]] || {
  echo "Credit was not approved" >&2
  exit 1
}

echo "7/7 disburse credit"
disbursed_json="$(call POST "/api/credits/${credit_id}/disburse" "${CASHIER_TOKEN}")"
[[ "$(printf '%s' "${disbursed_json}" | json_field status)" == "DISBURSED" ]] || {
  echo "Credit was not disbursed" >&2
  exit 1
}

echo "Smoke test OK (credit ${credit_id}, office ${office_code}, correlation ${CORRELATION_ID})"
