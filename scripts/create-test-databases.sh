#!/usr/bin/env bash
set -euo pipefail

PSQL="${PSQL:-psql}"
PGHOST="${PGHOST:-localhost}"
PGPORT="${PGPORT:-5432}"
PGADMIN_DB="${PGADMIN_DB:-postgres}"

for service in auth offices clients employees policies risks credits; do
  user="${service}_user"
  password="${service}_pass"
  database="credit_${service}_test"

  if [[ "$("${PSQL}" -h "${PGHOST}" -p "${PGPORT}" -d "${PGADMIN_DB}" -tAc \
    "SELECT 1 FROM pg_roles WHERE rolname = '${user}'")" != "1" ]]; then
    "${PSQL}" -h "${PGHOST}" -p "${PGPORT}" -d "${PGADMIN_DB}" -v ON_ERROR_STOP=1 \
      -c "CREATE ROLE ${user} LOGIN PASSWORD '${password}'"
  fi

  if [[ "$("${PSQL}" -h "${PGHOST}" -p "${PGPORT}" -d "${PGADMIN_DB}" -tAc \
    "SELECT 1 FROM pg_database WHERE datname = '${database}'")" != "1" ]]; then
    "${PSQL}" -h "${PGHOST}" -p "${PGPORT}" -d "${PGADMIN_DB}" -v ON_ERROR_STOP=1 \
      -c "CREATE DATABASE ${database} OWNER ${user}"
  fi
done
