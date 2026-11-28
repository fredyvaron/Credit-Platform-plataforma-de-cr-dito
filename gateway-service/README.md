# gateway-service

Punto de entrada HTTP. Enruta `/api/**` a los servicios internos y valida el JWT. No tiene base de datos.

- Puerto: `8080`
- Dependencias: todos los servicios de dominio, segun las rutas usadas

## Rutas

| Prefijo             | Servicio                 |
| ------------------- | ------------------------ |
| `/api/auth/**`      | `auth-service:8081`      |
| `/api/clients/**`   | `clients-service:8082`   |
| `/api/employees/**` | `employees-service:8083` |
| `/api/policies/**`  | `policies-service:8084`  |
| `/api/risks/**`     | `risks-service:8085`     |
| `/api/credits/**`   | `credits-service:8086`   |
| `/api/offices/**`   | `offices-service:8087`   |

## Variables

| Variable                | Obligatoria     | Default                 |
| ----------------------- | --------------- | ----------------------- |
| `JWT_SECRET`            | si, >= 32 bytes | -                       |
| `JWT_ISSUER`            | no              | `auth-service`          |
| `AUTH_SERVICE_URI`      | no              | `http://localhost:8081` |
| `CLIENTS_SERVICE_URI`   | no              | `http://localhost:8082` |
| `EMPLOYEES_SERVICE_URI` | no              | `http://localhost:8083` |
| `POLICIES_SERVICE_URI`  | no              | `http://localhost:8084` |
| `RISKS_SERVICE_URI`     | no              | `http://localhost:8085` |
| `CREDITS_SERVICE_URI`   | no              | `http://localhost:8086` |
| `OFFICES_SERVICE_URI`   | no              | `http://localhost:8087` |

El gateway no reemplaza la autorizacion de los servicios. Cada backend valida roles y reglas de negocio.

## Ejecucion local

```bash
export JWT_SECRET="$(openssl rand -base64 48)"
mvn -f gateway-service/pom.xml spring-boot:run
```

## Pruebas

```bash
mvn -B -ntp -f gateway-service/pom.xml test
```

## Despliegue individual con Docker

```bash
docker network inspect credit-platform >/dev/null 2>&1 || docker network create credit-platform

docker build -f gateway-service/Dockerfile -t gateway-service .

docker run -d --name gateway-service --network credit-platform -p 8080:8080 \
  -e AUTH_SERVICE_URI=http://auth-service:8081 \
  -e CLIENTS_SERVICE_URI=http://clients-service:8082 \
  -e EMPLOYEES_SERVICE_URI=http://employees-service:8083 \
  -e POLICIES_SERVICE_URI=http://policies-service:8084 \
  -e RISKS_SERVICE_URI=http://risks-service:8085 \
  -e CREDITS_SERVICE_URI=http://credits-service:8086 \
  -e OFFICES_SERVICE_URI=http://offices-service:8087 \
  -e JWT_SECRET="$JWT_SECRET" -e JWT_ISSUER=auth-service \
  gateway-service

curl -fsS http://localhost:8080/actuator/health
```

## Documentacion e integracion

- [Arquitectura del sistema](../docs/architecture.md)
- [Arquitectura backend](../docs/backend-architecture.md)
- [Roadmap](../docs/roadmap.md)

El gateway valida el JWT, genera o propaga `X-Correlation-Id` y lo devuelve en la respuesta.
Los errores de negocio y su formato provienen del servicio destino. Healthcheck:
`/actuator/health`. El Dockerfile se construye desde la raiz con
`docker build -f gateway-service/Dockerfile .`.
