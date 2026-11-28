#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-${ROOT}/.env.local}"
cd "${ROOT}"

"${ROOT}/scripts/start-stack.sh"
"${ROOT}/scripts/set-demo-password.sh"

set -a
# shellcheck disable=SC1090
source "${ENV_FILE}"
set +a

if [[ ! -x "${ROOT}/frontend/node_modules/.bin/playwright" ]]; then
  echo "Faltan dependencias del frontend. Ejecute: cd frontend && npm ci" >&2
  exit 1
fi

echo "Ejecutando E2E real con los 8 usuarios..."
cd "${ROOT}/frontend"
E2E_BASE_URL="${E2E_BASE_URL:-http://127.0.0.1:8088}" \
SMOKE_DEMO_PASSWORD="${SMOKE_DEMO_PASSWORD}" \
  npx playwright test e2e/live-users.spec.ts
