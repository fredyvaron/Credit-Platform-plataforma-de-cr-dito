#!/usr/bin/env bash
# Crea un usuario de la consola en la base de auth del stack local (docker compose).
# Uso: ./scripts/create-user.sh <usuario> <ROL> [CODIGO_OFICINA]
#
# - La contraseña se pide dos veces sin mostrarla en pantalla; no se recibe por argumento
#   ni se escribe en archivos o logs.
# - El hash BCrypt (costo 12) se calcula con htpasswd leyendo la contraseña por stdin.
# - Los roles de sucursal exigen código de oficina; los nacionales no la llevan.
# - No modifica usuarios existentes: si el usuario ya existe, termina con error.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${ROOT}"

NATIONAL_ROLES="GERENTE_RIESGO ANALISTA_RIESGOS ANALISTA_CREDITO OFICIAL_CUMPLIMIENTO AUDITOR ADMINISTRADOR_RRHH"
BRANCH_ROLES="ASESOR_COMERCIAL CAJERO SUBGERENTE_SUCURSAL GERENTE_SUCURSAL DIRECTOR_SUCURSAL"

usage() {
  echo "Uso: $0 <usuario> <ROL> [CODIGO_OFICINA]" >&2
  echo "Roles nacionales: ${NATIONAL_ROLES}" >&2
  echo "Roles de sucursal (requieren oficina): ${BRANCH_ROLES}" >&2
  exit 1
}

[[ $# -ge 2 && $# -le 3 ]] || usage
username="$1"
role="$2"
office="${3:-}"

if [[ ! "${username}" =~ ^[a-z][a-z0-9._-]{2,49}$ ]]; then
  echo "Usuario inválido: use 3 a 50 caracteres en minúscula, números, punto, guion o guion bajo." >&2
  exit 1
fi
if [[ " ${NATIONAL_ROLES} " == *" ${role} "* ]]; then
  if [[ -n "${office}" ]]; then
    echo "El rol ${role} es nacional: no lleva oficina." >&2
    exit 1
  fi
elif [[ " ${BRANCH_ROLES} " == *" ${role} "* ]]; then
  if [[ ! "${office}" =~ ^[A-Z0-9_-]{2,50}$ ]]; then
    echo "El rol ${role} es de sucursal: indique el código de oficina (mayúsculas, p. ej. CENTRAL)." >&2
    exit 1
  fi
else
  usage
fi

if ! command -v htpasswd >/dev/null 2>&1; then
  echo "htpasswd es obligatorio para generar el hash BCrypt (viene con Apache en macOS)." >&2
  exit 1
fi

read -rsp "Contraseña para ${username}: " password
echo
read -rsp "Repita la contraseña: " confirmation
echo
if [[ "${password}" != "${confirmation}" ]]; then
  unset password confirmation
  echo "Las contraseñas no coinciden." >&2
  exit 1
fi
unset confirmation
if [[ ${#password} -lt 12 ]]; then
  unset password
  echo "La contraseña debe tener al menos 12 caracteres." >&2
  exit 1
fi

hash="$(printf '%s\n' "${password}" | htpasswd -niBC 12 '' | tr -d '\r\n' | cut -d: -f2)"
unset password
if [[ ! "${hash}" =~ ^\$2[aby]\$12\$[./A-Za-z0-9]{53}$ ]]; then
  echo "No fue posible generar el hash BCrypt." >&2
  exit 1
fi

if [[ -n "${office}" ]]; then
  office_sql="'${office}'"
else
  office_sql="NULL"
fi
# Todos los valores ya se validaron con expresiones que excluyen comillas.
sql="INSERT INTO app_users (username, password_hash, role, enabled, created_at, office_code)
VALUES ('${username}', '${hash}', '${role}', TRUE, NOW(), ${office_sql})
ON CONFLICT (username) DO NOTHING;"

result="$(printf '%s\n' "${sql}" |
  docker compose exec -T auth-db psql -U auth_user -d credit_auth -v ON_ERROR_STOP=1 2>&1)" || {
  # No se imprime la salida de psql: un error de SQL repetiría la sentencia con el hash.
  echo "No se pudo crear el usuario. Verifique que el stack esté levantado (docker compose ps)." >&2
  exit 1
}
unset hash sql

if [[ "${result}" == *"INSERT 0 1"* ]]; then
  echo "Usuario ${username} creado con rol ${role}${office:+ en la oficina ${office}}."
else
  echo "El usuario ${username} ya existe; no se modificó." >&2
  exit 1
fi
