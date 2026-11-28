# clients-service

Gestiona clientes y su oficina (`officeId`). Valida que la oficina exista consultando `offices-service`.

- Puerto: `8082`
- Base local/Compose: `credit_clients` en `5433`
- Base de pruebas: `credit_clients_test`
- Dependencia: `offices-service` en `OFFICES_SERVICE_URL`

## Variables

| Variable                                  | Obligatoria     | Default                                           |
| ----------------------------------------- | --------------- | ------------------------------------------------- |
| `JWT_SECRET`                              | si, >= 32 bytes | -                                                 |
| `JWT_ISSUER`                              | no              | `auth-service`                                    |
| `CLIENTS_DB_URL`                          | no              | `jdbc:postgresql://localhost:5433/credit_clients` |
| `CLIENTS_DB_USER` / `CLIENTS_DB_PASSWORD` | no              | `clients_user` / `clients_pass`                   |
| `OFFICES_SERVICE_URL`                     | no              | `http://localhost:8087`                           |

## API

- `GET /api/clients`, `GET /api/clients/{id}`: autenticado.
- `POST /api/clients`: `ASESOR_COMERCIAL`; requiere `officeId` existente y asigna `STANDARD`.
- `PUT /api/clients/{id}/contact`: `ASESOR_COMERCIAL`; solo actualiza correo y teléfono.
- `PATCH /api/clients/{id}/segment`: `GERENTE_RIESGO`; acepta `STANDARD`, `PREMIUM` o `VIP`
  y requiere motivo. El actor, segmento previo/nuevo, fecha y motivo quedan registrados en
  auditoría.
- `GET /api/clients/{id}/segment/audit`: `GERENTE_RIESGO` o `AUDITOR`.

El cliente no puede enviar un segmento al crearse ni modificarlo al editar sus datos de contacto.
El directorio no permite editar documento, nombre ni oficina mediante el endpoint de contacto.
La migración conserva segmentos históricos distintos de las opciones nuevas para no alterar su
score sin revisión; el gerente de riesgo puede reclasificarlos mediante el endpoint auditado.

## Ejecucion local

```bash
export JWT_SECRET="$(openssl rand -base64 48)"
export OFFICES_SERVICE_URL=http://localhost:8087
mvn -f clients-service/pom.xml spring-boot:run
```

## Pruebas

```bash
mvn -B -ntp -f clients-service/pom.xml test
```

## Despliegue individual con Docker

```bash
docker network inspect credit-platform >/dev/null 2>&1 || docker network create credit-platform

docker run -d --name clients-db --network credit-platform \
  -e POSTGRES_DB=credit_clients -e POSTGRES_USER=clients_user -e POSTGRES_PASSWORD=clients_pass \
  -v clients_data:/var/lib/postgresql postgres:18

docker build -f clients-service/Dockerfile -t clients-service .

docker run -d --name clients-service --network credit-platform -p 8082:8082 \
  -e CLIENTS_DB_URL=jdbc:postgresql://clients-db:5432/credit_clients \
  -e CLIENTS_DB_USER=clients_user -e CLIENTS_DB_PASSWORD=clients_pass \
  -e OFFICES_SERVICE_URL=http://offices-service:8087 \
  -e JWT_SECRET="$JWT_SECRET" -e JWT_ISSUER=auth-service \
  clients-service

curl -fsS http://localhost:8082/actuator/health
```

`offices-service` debe ser resoluble desde la red del contenedor.

## Documentacion e integracion

- [Arquitectura del sistema](../docs/architecture.md)
- [Arquitectura backend](../docs/backend-architecture.md)
- [Roadmap](../docs/roadmap.md)

El servicio acepta y devuelve `X-Correlation-Id`. Los errores usan `{"error":"..."}`; las
validaciones incluyen `fields`. Una oficina inexistente responde `400` y una dependencia no
disponible, `502`. Healthcheck: `/actuator/health`. El Dockerfile se construye desde la raiz
con `docker build -f clients-service/Dockerfile .`.
