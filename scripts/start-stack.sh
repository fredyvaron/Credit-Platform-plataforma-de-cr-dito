#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-${ROOT}/.env.local}"
cd "${ROOT}"

if ! docker info >/dev/null 2>&1; then
  echo "Docker no está disponible. Inicie Docker Desktop e intente nuevamente." >&2
  exit 1
fi

if [[ ! -f "${ENV_FILE}" ]]; then
  "${ROOT}/scripts/create-local-env.sh"
fi

set -a
# shellcheck disable=SC1090
source "${ENV_FILE}"
set +a

if [[ -z "${JWT_SECRET:-}" ]] || (( ${#JWT_SECRET} < 32 )); then
  echo "JWT_SECRET debe tener al menos 32 caracteres en ${ENV_FILE}." >&2
  exit 1
fi

if [[ -z "${INTERNAL_SERVICE_TOKEN:-}" ]] || (( ${#INTERNAL_SERVICE_TOKEN} < 32 )); then
  echo "INTERNAL_SERVICE_TOKEN debe tener al menos 32 caracteres en ${ENV_FILE}." >&2
  exit 1
fi

wait_for() {
  local name="$1"
  local url="$2"
  local attempts="${3:-120}"
  for ((i = 1; i <= attempts; i++)); do
    if curl -fsS --max-time 3 "${url}" >/dev/null 2>&1; then
      printf '  %-12s OK\n' "${name}"
      return 0
    fi
    sleep 2
  done
  echo "${name} no respondió en ${url}." >&2
  return 1
}

echo "Construyendo y levantando backend y frontend..."
docker compose up --build -d

echo "Esperando servicios..."
wait_for "frontend" "http://127.0.0.1:8088/"
wait_for "gateway" "http://127.0.0.1:8080/actuator/health"
for port in 8081 8082 8083 8084 8085 8086 8087; do
  wait_for "servicio:${port}" "http://127.0.0.1:${port}/actuator/health"
done

# Precalentamiento: el primer request tras un arranque puede superar el presupuesto del gateway (503).
# Sin credenciales solo se calientan las rutas del gateway; con datos demo y SMOKE_DEMO_PASSWORD se hacen
# lecturas autenticadas con el usuario de solo lectura "auditor". El token nunca se imprime.
# Limitación: no crea solicitudes, así que el camino de creación (credits -> clients/risks) queda frío.
echo "Precalentando rutas..."
GATEWAY="http://127.0.0.1:8080"
for path in /api/credits /api/clients /api/risks /api/policies/current /api/offices; do
  curl -sS -o /dev/null --max-time 20 "${GATEWAY}${path}" || true
done
if [[ "${LIQUIBASE_CONTEXTS:-default}" == *demo* && -n "${SMOKE_DEMO_PASSWORD:-}" ]]; then
  # El primer login en frío puede tardar o recibir 503: se reintenta solo ante 5xx o timeout,
  # nunca ante 401, para no sumar intentos fallidos que bloqueen al usuario.
  warmup_token=""
  warmup_body="$(mktemp)"
  for attempt in 1 2 3; do
    status="$(
      python3 -c 'import json,os; print(json.dumps({"username": "auditor", "password": os.environ["SMOKE_DEMO_PASSWORD"]}))' \
        | curl -sS -o "${warmup_body}" -w '%{http_code}' --max-time 30 -X POST "${GATEWAY}/api/auth/login" \
          -H 'Content-Type: application/json' --data-binary @- 2>/dev/null || true
    )"
    if [[ "${status}" == "200" ]]; then
      warmup_token="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1])).get("token",""))' "${warmup_body}" 2>/dev/null || true)"
      break
    fi
    if [[ "${status}" != 5* && "${status}" != "000" && -n "${status}" ]]; then
      break
    fi
    sleep 3
  done
  rm -f "${warmup_body}"
  if [[ -n "${warmup_token}" ]]; then
    for path in /api/credits /api/clients /api/risks /api/policies/current /api/offices; do
      curl -sS -o /dev/null --max-time 20 -H "Authorization: Bearer ${warmup_token}" "${GATEWAY}${path}" || true
    done
    echo "  lecturas autenticadas OK"
  else
    echo "  sin token de auditor: solo se calentaron las rutas del gateway" >&2
  fi
  unset warmup_token
fi

echo
echo "Stack disponible:"
echo "  Frontend: http://localhost:8088"
echo "  Gateway:  http://localhost:8080"
echo "Las credenciales locales están en ${ENV_FILE}; no se imprimen."
