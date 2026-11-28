# employees-service

Gestiona empleados y su oficina (`officeId`). Valida la oficina contra `offices-service`.

- Puerto: `8083`
- Base local/Compose: `credit_employees` en `5434`
- Base de pruebas: `credit_employees_test`
- Dependencia: `offices-service` en `OFFICES_SERVICE_URL`

## Variables

| Variable                                      | Obligatoria     | Default                                             |
| --------------------------------------------- | --------------- | --------------------------------------------------- |
| `JWT_SECRET`                                  | si, >= 32 bytes | -                                                   |
| `JWT_ISSUER`                                  | no              | `auth-service`                                      |
| `EMPLOYEES_DB_URL`                            | no              | `jdbc:postgresql://localhost:5434/credit_employees` |
| `EMPLOYEES_DB_USER` / `EMPLOYEES_DB_PASSWORD` | no              | `employees_user` / `employees_pass`                 |
| `OFFICES_SERVICE_URL`                         | no              | `http://localhost:8087`                             |

## API

- `GET /api/employees`: autenticado.
- `POST /api/employees`: `ADMINISTRADOR_RRHH`; requiere `officeId` existente.
- `PUT /api/employees/{id}`: `ADMINISTRADOR_RRHH`; actualiza la ficha.
- `POST /api/employees/{id}/deactivate`: `ADMINISTRADOR_RRHH`; baja lógica, conserva la ficha y
  registra actor y fecha.

La administración de empleados no crea cuentas ni contraseñas de inicio de sesión. El rol
`ADMINISTRADOR_RRHH` debe estar provisionado por el proceso de autenticación vigente. Desde esta
API no se pueden asignar `ADMINISTRADOR_RRHH` ni `GERENTE_RIESGO`; esos roles requieren un proceso
privilegiado separado. La baja de la ficha no revoca cuentas de autenticación ni JWT existentes.

## Ejecucion local

```bash
export JWT_SECRET="$(openssl rand -base64 48)"
export OFFICES_SERVICE_URL=http://localhost:8087
mvn -f employees-service/pom.xml spring-boot:run
```

## Pruebas

```bash
mvn -B -ntp -f employees-service/pom.xml test
```

## Despliegue individual con Docker

```bash
docker network inspect credit-platform >/dev/null 2>&1 || docker network create credit-platform

docker run -d --name employees-db --network credit-platform \
  -e POSTGRES_DB=credit_employees -e POSTGRES_USER=employees_user -e POSTGRES_PASSWORD=employees_pass \
  -v employees_data:/var/lib/postgresql postgres:18

docker build -f employees-service/Dockerfile -t employees-service .

docker run -d --name employees-service --network credit-platform -p 8083:8083 \
  -e EMPLOYEES_DB_URL=jdbc:postgresql://employees-db:5432/credit_employees \
  -e EMPLOYEES_DB_USER=employees_user -e EMPLOYEES_DB_PASSWORD=employees_pass \
  -e OFFICES_SERVICE_URL=http://offices-service:8087 \
  -e JWT_SECRET="$JWT_SECRET" -e JWT_ISSUER=auth-service \
  employees-service

curl -fsS http://localhost:8083/actuator/health
```

## Documentacion e integracion

- [Arquitectura del sistema](../docs/architecture.md)
- [Arquitectura backend](../docs/backend-architecture.md)
- [Roadmap](../docs/roadmap.md)

El servicio acepta y devuelve `X-Correlation-Id`. Los errores usan `{"error":"..."}`; las
validaciones incluyen `fields`. Una oficina inexistente responde `400` y una dependencia no
disponible, `502`. Healthcheck: `/actuator/health`. El Dockerfile se construye desde la raiz
con `docker build -f employees-service/Dockerfile .`.
