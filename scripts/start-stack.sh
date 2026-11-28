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

echo
echo "Stack disponible:"
echo "  Frontend: http://localhost:8088"
echo "  Gateway:  http://localhost:8080"
echo "Las credenciales locales están en ${ENV_FILE}; no se imprimen."
