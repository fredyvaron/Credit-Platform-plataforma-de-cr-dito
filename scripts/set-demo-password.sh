#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-${ROOT}/.env.local}"
cd "${ROOT}"

if [[ ! -f "${ENV_FILE}" ]]; then
  echo "No existe ${ENV_FILE}. Ejecute scripts/create-local-env.sh." >&2
  exit 1
fi

set -a
# shellcheck disable=SC1090
source "${ENV_FILE}"
set +a

if [[ -z "${SMOKE_DEMO_PASSWORD:-}" ]]; then
  echo "SMOKE_DEMO_PASSWORD no está definido en ${ENV_FILE}." >&2
  exit 1
fi
if ! command -v htpasswd >/dev/null 2>&1; then
  echo "htpasswd es obligatorio para generar el hash BCrypt local." >&2
  exit 1
fi

hash="$(
  printf '%s\n' "${SMOKE_DEMO_PASSWORD}" |
    htpasswd -niBC 12 '' |
    tr -d '\r' |
    cut -d: -f2
)"
if [[ "${hash}" != \$2* ]]; then
  echo "No fue posible generar el hash BCrypt." >&2
  exit 1
fi

users="'riesgo','analista','asesor','cajero','analista_credito','subgerente','gerente','director','auditor','cumplimiento'"
sql="UPDATE app_users SET password_hash = '${hash}' WHERE username IN (${users});"

result="$(
  printf '%s\n' "${sql}" |
    docker compose exec -T auth-db psql -U auth_user -d credit_auth -v ON_ERROR_STOP=1
)"

if [[ "${result}" != *"UPDATE 10"* ]]; then
  echo "No se actualizaron las 10 cuentas demo. Salida: ${result}" >&2
  exit 1
fi

echo "Contraseña demo sincronizada para 10 usuarios locales."
