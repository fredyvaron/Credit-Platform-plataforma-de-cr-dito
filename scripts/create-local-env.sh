#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-${ROOT}/.env.local}"

command -v openssl >/dev/null 2>&1 || {
  echo "openssl es obligatorio para generar credenciales locales." >&2
  exit 1
}

umask 077
touch "${ENV_FILE}"
chmod 600 "${ENV_FILE}"

ensure_value() {
  local name="$1"
  local value="$2"
  if ! grep -Eq "^${name}=.+" "${ENV_FILE}"; then
    printf '%s=%s\n' "${name}" "${value}" >>"${ENV_FILE}"
    return 0
  fi
  return 1
}

created=0
if ensure_value "JWT_SECRET" "$(openssl rand -base64 48 | tr -d '\n')"; then
  created=1
fi
if ensure_value "SMOKE_DEMO_PASSWORD" "$(openssl rand -hex 24)"; then
  created=1
fi
if ensure_value "INTERNAL_SERVICE_TOKEN" "$(openssl rand -hex 32)"; then
  created=1
fi
if ensure_value "CREDITS_DATA_ENCRYPTION_KEY" "$(openssl rand -hex 32)"; then
  created=1
fi
if ensure_value "GRAFANA_ADMIN_PASSWORD" "$(openssl rand -hex 24)"; then
  created=1
fi

for db in AUTH CLIENTS EMPLOYEES POLICIES RISKS CREDITS OFFICES; do
  if ensure_value "${db}_DB_PASSWORD" "$(openssl rand -hex 24)"; then
    created=1
  fi
done

if [[ "${created}" == "1" ]]; then
  echo "Credenciales locales creadas en ${ENV_FILE} (sin imprimir sus valores)."
else
  echo "Usando credenciales existentes de ${ENV_FILE}."
fi
