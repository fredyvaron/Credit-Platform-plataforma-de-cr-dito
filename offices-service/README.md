# offices-service

Mantiene las oficinas: codigo, nombre, direccion, telefono, municipio, departamento, codigo DANE, gerente y nivel de riesgo (`LOW`, `MEDIUM`, `HIGH`).

- Puerto: `8087`
- Base local/Compose: `credit_offices` en `5439`
- Base de pruebas: `credit_offices_test`
- Dependencias externas: ninguna

## Variables

| Variable                                  | Obligatoria     | Default                                           |
| ----------------------------------------- | --------------- | ------------------------------------------------- |
| `JWT_SECRET`                              | si, >= 32 bytes | -                                                 |
| `JWT_ISSUER`                              | no              | `auth-service`                                    |
| `OFFICES_DB_URL`                          | no              | `jdbc:postgresql://localhost:5439/credit_offices` |
| `OFFICES_DB_USER` / `OFFICES_DB_PASSWORD` | no              | `offices_user` / `offices_pass`                   |
| `LIQUIBASE_CONTEXTS`                      | no              | `default`; usar `demo` para `CENTRAL` y `NORTE`   |

## API

- `GET /api/offices`, `GET /api/offices/{id}`: autenticado.
- `POST /api/offices`, `PUT /api/offices/{id}`: `GERENTE_RIESGO`.

El `code` es unico. Clientes y empleados referencian el `id`; el JWT usa `code` como `officeCode`.

## Ejecucion local

```bash
export JWT_SECRET="$(openssl rand -base64 48)"
mvn -f offices-service/pom.xml spring-boot:run
```

## Pruebas

```bash
mvn -B -ntp -f offices-service/pom.xml test
```

## Despliegue individual con Docker

```bash
docker network inspect credit-platform >/dev/null 2>&1 || docker network create credit-platform

docker run -d --name offices-db --network credit-platform \
  -e POSTGRES_DB=credit_offices -e POSTGRES_USER=offices_user -e POSTGRES_PASSWORD=offices_pass \
  -v offices_data:/var/lib/postgresql postgres:18

docker build -f offices-service/Dockerfile -t offices-service .

docker run -d --name offices-service --network credit-platform -p 8087:8087 \
  -e OFFICES_DB_URL=jdbc:postgresql://offices-db:5432/credit_offices \
  -e OFFICES_DB_USER=offices_user -e OFFICES_DB_PASSWORD=offices_pass \
  -e JWT_SECRET="$JWT_SECRET" -e JWT_ISSUER=auth-service \
  offices-service

curl -fsS http://localhost:8087/actuator/health
```

Escalar varias instancias es posible porque el estado vive en PostgreSQL y los JWT son stateless.

## Documentacion e integracion

- [Arquitectura del sistema](../docs/architecture.md)
- [Arquitectura backend](../docs/backend-architecture.md)
- [Roadmap](../docs/roadmap.md)

El servicio acepta y devuelve `X-Correlation-Id`. Los errores usan `{"error":"..."}`; las
validaciones incluyen `fields`. Un `code` duplicado responde `409`. Healthcheck:
`/actuator/health`. El Dockerfile se construye desde la raiz con
`docker build -f offices-service/Dockerfile .`.
