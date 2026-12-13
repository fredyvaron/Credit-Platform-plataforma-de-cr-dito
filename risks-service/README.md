# risks-service

Calcula y persiste la evaluacion de riesgo. Consulta la politica activa en `policies-service` y clasifica el score en `LOW`, `MEDIUM` o `HIGH`.

- Puerto: `8085`
- Base local/Compose: `credit_risks` en `5436`
- Base de pruebas: `credit_risks_test`
- Dependencia: `policies-service` en `POLICIES_SERVICE_URL`

## Variables

| Variable                              | Obligatoria     | Default                                         |
| ------------------------------------- | --------------- | ----------------------------------------------- |
| `JWT_SECRET`                          | si, >= 32 bytes | -                                               |
| `JWT_ISSUER`                          | no              | `auth-service`                                  |
| `RISKS_DB_URL`                        | no              | `jdbc:postgresql://localhost:5436/credit_risks` |
| `RISKS_DB_USER` / `RISKS_DB_PASSWORD` | no              | `risks_user` / `risks_pass`                     |
| `POLICIES_SERVICE_URL`                | no              | `http://localhost:8084`                         |
| `INTERNAL_SERVICE_TOKEN`              | si, >= 32 caracteres | -                                          |

## Idempotencia

`POST /api/risks/evaluate` usa la clave `CREDIT:{creditRequestId}`. Si ya existe una evaluacion para esa solicitud, devuelve la misma y no vuelve a consumir la politica ni inserta otra fila. Esto permite reintentar la creacion de un credito sin duplicar evaluaciones.

La consulta a `policies-service` envia `X-Internal-Service-Token` con el valor de
`INTERNAL_SERVICE_TOKEN`; no propaga el bearer del usuario.

- `GET /api/risks`: autenticado.
- `POST /api/risks`: `ANALISTA_RIESGOS` (registro manual: `creditRequestId`, `result` y `reason` obligatorio de 10 a 500 caracteres; sin puntaje).
- `POST /api/risks/evaluate`: `ASESOR_COMERCIAL`, `ANALISTA_RIESGOS`.

El resultado automatico incluye `score`, `result` (`APPROVED`, `MANUAL_REVIEW`, `REJECTED`) y `riskLevel`.

## Ejecucion local

```bash
export JWT_SECRET="$(openssl rand -base64 48)"
export POLICIES_SERVICE_URL=http://localhost:8084
export INTERNAL_SERVICE_TOKEN="$(openssl rand -hex 32)"
mvn -f risks-service/pom.xml spring-boot:run
```

## Pruebas

```bash
mvn -B -ntp -f risks-service/pom.xml test
```

## Despliegue individual con Docker

```bash
docker network inspect credit-platform >/dev/null 2>&1 || docker network create credit-platform

docker run -d --name risks-db --network credit-platform \
  -e POSTGRES_DB=credit_risks -e POSTGRES_USER=risks_user -e POSTGRES_PASSWORD=risks_pass \
  -v risks_data:/var/lib/postgresql postgres:18

docker build -f risks-service/Dockerfile -t risks-service .

docker run -d --name risks-service --network credit-platform -p 8085:8085 \
  -e RISKS_DB_URL=jdbc:postgresql://risks-db:5432/credit_risks \
  -e RISKS_DB_USER=risks_user -e RISKS_DB_PASSWORD=risks_pass \
  -e POLICIES_SERVICE_URL=http://policies-service:8084 \
  -e JWT_SECRET="$JWT_SECRET" -e JWT_ISSUER=auth-service \
  -e INTERNAL_SERVICE_TOKEN="$INTERNAL_SERVICE_TOKEN" \
  risks-service

curl -fsS http://localhost:8085/actuator/health
```

## Documentacion e integracion

- [Arquitectura del sistema](../docs/architecture.md)
- [Arquitectura backend](../docs/backend-architecture.md)
- [Roadmap](../docs/roadmap.md)

El servicio acepta y devuelve `X-Correlation-Id`. Los errores usan `{"error":"..."}`; las
validaciones incluyen `fields`. Sin politica activa responde `503`; una dependencia no
disponible, `502`. Healthcheck: `/actuator/health`. El Dockerfile se construye desde la raiz
con `docker build -f risks-service/Dockerfile .`.
