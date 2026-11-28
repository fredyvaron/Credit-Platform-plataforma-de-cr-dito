# auth-service

Emite JWT HS256 para los demas servicios. Persiste usuarios y roles en su propia base PostgreSQL.

- Puerto: `8081`
- Base local/Compose: `credit_auth` en `5438`
- Base de pruebas: `credit_auth_test`
- Dependencias externas: ninguna

## Variables

| Variable                            | Obligatoria     | Default                                        |
| ----------------------------------- | --------------- | ---------------------------------------------- |
| `JWT_SECRET`                        | si, >= 32 bytes | -                                              |
| `JWT_ISSUER`                        | no              | `auth-service`                                 |
| `JWT_TTL`                           | no              | `PT1H`                                         |
| `AUTH_DB_URL`                       | no              | `jdbc:postgresql://localhost:5438/credit_auth` |
| `AUTH_DB_USER` / `AUTH_DB_PASSWORD` | no              | `auth_user` / `auth_pass`                      |
| `LIQUIBASE_CONTEXTS`                | no              | `default`; usar `demo` para datos demo         |

## Ejecucion local

```bash
export JWT_SECRET="$(openssl rand -base64 48)"
mvn -f auth-service/pom.xml spring-boot:run
```

`POST /api/auth/login` recibe `username` y `password` y devuelve `token`, `role` y `officeCode`. El claim `officeCode` solo se incluye si el usuario tiene oficina asignada.

## Pruebas

```bash
mvn -B -ntp -f auth-service/pom.xml test
```

## Despliegue individual con Docker

```bash
docker network inspect credit-platform >/dev/null 2>&1 || docker network create credit-platform

docker run -d --name auth-db --network credit-platform \
  -e POSTGRES_DB=credit_auth -e POSTGRES_USER=auth_user -e POSTGRES_PASSWORD=auth_pass \
  -v auth_data:/var/lib/postgresql postgres:18

docker build -f auth-service/Dockerfile -t auth-service .

docker run -d --name auth-service --network credit-platform -p 8081:8081 \
  -e AUTH_DB_URL=jdbc:postgresql://auth-db:5432/credit_auth \
  -e AUTH_DB_USER=auth_user -e AUTH_DB_PASSWORD=auth_pass \
  -e JWT_SECRET="$JWT_SECRET" -e JWT_ISSUER=auth-service \
  auth-service

curl -fsS http://localhost:8081/actuator/health
```

En produccion use una base gestionada, TLS y secretos inyectados por el orquestador. No publique el puerto de PostgreSQL ni use las credenciales de ejemplo.

## Documentacion e integracion

- [Arquitectura del sistema](../docs/architecture.md)
- [Arquitectura backend](../docs/backend-architecture.md)
- [Roadmap](../docs/roadmap.md)

El servicio acepta y devuelve `X-Correlation-Id`; si falta o no es valido, genera uno. Los
errores de login usan `{"error":"..."}`. Healthcheck: `/actuator/health`. El Dockerfile se
construye desde la raiz con `docker build -f auth-service/Dockerfile .`.
