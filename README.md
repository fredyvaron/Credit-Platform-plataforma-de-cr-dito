# Credit Platform Microservices

Plataforma demostrativa para el ciclo de una solicitud de credito: autenticacion, oficinas, clientes, empleados, politicas de riesgo, evaluacion automatica, aprobacion y desembolso.

Cada servicio es dueno de su base PostgreSQL y de sus migraciones Liquibase. La comunicacion HTTP propaga el JWT y `X-Correlation-Id`; ningun servicio consulta la base de otro.

Documentacion: [indice](docs/README.md), [arquitectura](docs/architecture.md), [backend](docs/backend-architecture.md), [frontend](docs/frontend-architecture.md), [auditoria](docs/documentation-audit.md) y [roadmap](docs/roadmap.md).

## Arquitectura

```text
Cliente
   |
   v
frontend :8088
   |
   v
gateway-service :8080
   |-- auth-service       :8081 -> credit_auth
   |-- clients-service    :8082 -> credit_clients
   |-- employees-service  :8083 -> credit_employees
   |-- policies-service   :8084 -> credit_policies
   |-- risks-service      :8085 -> credit_risks
   |-- credits-service    :8086 -> credit_credits
   `-- offices-service    :8087 -> credit_offices
```

Dependencias HTTP:

- `clients-service` y `employees-service` validan la oficina en `offices-service`.
- `credits-service` consulta cliente en `clients-service`, oficina en `offices-service`, regla de aprobacion en `policies-service` y evaluacion en `risks-service`.
- `risks-service` consulta la politica activa en `policies-service`.

## Tecnologias

- Java 26
- Spring Boot 4.1.2
- Spring Cloud 2025.1.4
- Spring Security con JWT HS256
- Spring Data JPA con Hibernate en modo `validate`
- PostgreSQL 18 y Liquibase
- Angular 22, Node.js 22 y Playwright
- Maven, Docker y Docker Compose

## Roles y autorizacion

| Rol                   | Usuario demo       | Oficina demo | Capacidades principales                                                                    |
| --------------------- | ------------------ | ------------ | ------------------------------------------------------------------------------------------ |
| `GERENTE_RIESGO`      | `riesgo`           | —            | Politicas, oficinas, aprobacion con anulacion auditada y rechazo de solicitudes aprobadas. |
| `ANALISTA_RIESGOS`    | `analista`         | —            | Evaluacion manual, rechazo, reintento y aprobacion cuando la regla lo exige.               |
| `ASESOR_COMERCIAL`    | `asesor`           | `CENTRAL`    | Creacion de clientes y solicitudes; reintento de sus propias solicitudes.                  |
| `CAJERO`              | `cajero`           | `CENTRAL`    | Desembolso.                                                                                |
| `ANALISTA_CREDITO`    | `analista_credito` | —            | Rechazo y desembolso.                                                                      |
| `SUBGERENTE_SUCURSAL` | `subgerente`       | `CENTRAL`    | Rechazo y desembolso.                                                                      |
| `GERENTE_SUCURSAL`    | `gerente`          | `CENTRAL`    | Aprobacion de sucursal, rechazo de solicitudes en revision y desembolso.                   |
| `DIRECTOR_SUCURSAL`   | `director`         | `CENTRAL`    | Rechazo y desembolso.                                                                      |
| `ADMINISTRADOR_RRHH` | —                  | —            | Alta, edición y baja lógica del directorio de empleados; no crea cuentas de acceso.         |

`ASESOR_COMERCIAL` crea clientes como `STANDARD` y puede modificar solo correo/teléfono.
`GERENTE_RIESGO` asigna `STANDARD`, `PREMIUM` o `VIP` con motivo obligatorio y auditoría; `AUDITOR`
y `GERENTE_RIESGO` pueden consultar el historial. Los roles de RR. HH. y riesgo no se asignan desde
la pantalla de empleados.

## Etapas de la solicitud y roles por etapa

| Etapa          | Estado              | Quién puede crear  | Quién puede evaluar riesgo                              | Quién puede aprobar                                                  | Quién puede desembolsar         |
| -------------- | ------------------- | ------------------ | ------------------------------------------------------- | -------------------------------------------------------------------- | ------------------------------- |
| **Solicitud**  | `PENDING_RISK`      | `ASESOR_COMERCIAL` | -                                                       | -                                                                    | -                               |
| **Evaluación** | `UNDER_RISK_REVIEW` | -                  | `ANALISTA_RIESGOS`, `GERENTE_RIESGO` (via `retry-risk`) | -                                                                    | -                               |
| **Aprobación** | `APPROVED`          | -                  | -                                                       | Rol de regla (`requiredApprovalRole`) + `GERENTE_RIESGO` (anulación) | -                               |
| **Desembolso** | `DISBURSED`         | -                  | -                                                       | -                                                                    | `CAJERO`, `SUBGERENTE_SUCURSAL` |

### Detalle por rol

| Rol                   | Puede crear solicitud   | Puede evaluar riesgo (`retry-risk`) | Puede aprobar             | Puede desembolsar | Puede generar PDF           |
| --------------------- | ----------------------- | ----------------------------------- | ------------------------- | ----------------- | --------------------------- |
| `GERENTE_RIESGO`      | ✅ (oficinas/políticas) | ✅ (cualquier crédito)              | ✅ (con anulación)        | ❌                | ✅ (genera reporte)         |
| `ANALISTA_RIESGOS`    | ❌                      | ✅ (via `retry-risk`)               | ✅ (si regla lo requiere) | ❌                | ❌                          |
| `ASESOR_COMERCIAL`    | ✅ (cliente+oficina)    | ❌                                  | ❌                        | ❌                | ❌                          |
| `CAJERO`              | ❌                      | ❌                                  | ❌                        | ✅                | ✅ (solo PDF de desembolso) |
| `SUBGERENTE_SUCURSAL` | ❌                      | ❌                                  | ❌                        | ✅                | ❌                          |
| `GERENTE_SUCURSAL`    | ❌                      | ❌                                  | ✅ (aprobación sucursal)  | ❌                | ❌                          |
| `DIRECTOR_SUCURSAL`   | ❌                      | ❌                                  | ❌ (solo rechazo)         | ❌                | ❌                          |
| `ANALISTA_CREDITO`    | ❌                      | ❌                                  | ❌ (solo rechazo)         | ❌                | ❌                          |

Los ocho usuarios comparten la contrasena local definida en `SMOKE_DEMO_PASSWORD`; se
sincroniza con `./scripts/set-demo-password.sh` y el valor no se almacena ni se imprime.
Estas cuentas pertenecen al stack Docker con `LIQUIBASE_CONTEXTS=demo`. El modo
demostracion del frontend es distinto: permite elegir el rol sin autenticar usuario ni
contrasena.

La identidad, el rol y `officeCode` se leen del JWT. Nunca se aceptan desde el cuerpo como datos confiables.

## Reglas de aprobacion

Una politica activa define:

- `minScore`: score minimo para no rechazar.
- `maxAmountAutoApprove`: monto maximo para aprobacion automatica de riesgo.
- `lowRiskMinScore` (default `80`) y `mediumRiskMinScore` (default `60`): umbrales para `LOW`, `MEDIUM` y `HIGH`.
- `defaultAmortizationMethod`: `FRENCH`, `GERMAN` o `AMERICAN`.
- Tasas anuales por riesgo: `lowRiskAnnualRate` (default `12`), `mediumRiskAnnualRate` (default `18`) y `highRiskAnnualRate` (default `24`).
- Reglas de aprobacion con rango de monto, `officeCode`, riesgo de oficina, riesgo de cliente, rol requerido, alcance de oficina y prioridad.
- Una sola politica vigente a la vez, editable en sitio por `GERENTE_RIESGO`. No hay versiones ni flujo de borrador/aprobacion.
- La politica vigente debe incluir una regla general: monto minimo `0`, sin maximo, oficina ni riesgo especificos. Las reglas mas especificas pueden tener mayor prioridad.

`credits-service` envia monto, oficina y niveles de riesgo a `POST /api/policies/approval-rule`. Se elige la regla activa de mayor `priority` y, en empate, la de menor `id`. Si ninguna regla aplica, la solicitud queda en `PENDING_RISK` y la API responde `409`/`502` con instrucciones de reintento.

Aprobacion:

- El rol debe coincidir exactamente con `requiredApprovalRole`.
- Si `officeScoped=true`, el `officeCode` del JWT debe coincidir con el de la solicitud.
- `GERENTE_RIESGO` puede anular la regla solo con un motivo; se guardan usuario, motivo, fecha y `overrideApplied=true`.

## Flujo principal

1. `POST /api/auth/login` devuelve JWT con rol y `officeCode`.
2. `GERENTE_RIESGO` crea la oficina y la politica vigente con sus reglas.
3. `ASESOR_COMERCIAL` crea el cliente indicando `officeId`.
4. `ASESOR_COMERCIAL` crea la solicitud enviando un header `Idempotency-Key`. `credits-service` consulta el cliente y su oficina; con esos datos persiste la solicitud como `PENDING_RISK`. Despues evalua el riesgo y resuelve la regla de aprobacion y las condiciones financieras. Reenviar la misma clave devuelve la misma solicitud (o `409` si la clave pertenece a otro creador).
5. Si una dependencia falla despues de persistir, la solicitud permanece `PENDING_RISK`. Se reintenta con `POST /api/credits/{id}/retry-risk`; `risks-service` reutiliza la evaluacion por `evaluation_key`. Un fallo al consultar cliente u oficina antes de persistir no crea la solicitud.
6. Al resolver la regla, `credits-service` toma el metodo y la tasa anual desde la politica, calcula una previsualizacion del cronograma y la persiste.
7. El rol exigido aprueba; el cronograma se recalcula con la fecha de aprobacion y queda congelado. `GERENTE_RIESGO` puede anular con motivo auditado.
8. `CAJERO` desembolsa una solicitud aprobada.

Estados: `PENDING_RISK -> UNDER_RISK_REVIEW -> APPROVED -> DISBURSED`, con `REJECTED` como salida alternativa.

Los soportes de ingresos se cargan como PDF/JPG/JPEG/PNG (máximo 5 MiB), con verificación de
firma binaria, almacenamiento privado y descarga autenticada. En el desembolso se pueden
capturar banco, tipo y cuenta destino, referencia y monto neto; la cuenta queda cifrada y solo
se devuelve enmascarada. Los comprobantes de aprobación y desembolso son documentos distintos,
incluyen los datos de entidad disponibles y muestran una leyenda de demostración sin validez
bancaria.

## Documentacion por servicio

- [auth-service](auth-service/README.md)
- [offices-service](offices-service/README.md)
- [clients-service](clients-service/README.md)
- [employees-service](employees-service/README.md)
- [policies-service](policies-service/README.md)
- [risks-service](risks-service/README.md)
- [credits-service](credits-service/README.md)
- [gateway-service](gateway-service/README.md)
- [frontend](frontend/README.md)

Documentacion transversal:

- [Indice de documentacion](docs/README.md)
- [Arquitectura del sistema](docs/architecture.md)
- [Arquitectura backend](docs/backend-architecture.md)
- [Arquitectura frontend](docs/frontend-architecture.md)
- [Auditoria de documentacion](docs/documentation-audit.md)
- [Roadmap](docs/roadmap.md)
- [Documentacion tecnica del frontend](frontend/docs/README.md)

## Ejecucion local

Requisitos: Java 26, Maven 3.9+ y PostgreSQL local en `localhost:5432` para las bases de prueba.

```bash
./scripts/create-test-databases.sh
export JWT_SECRET="$(openssl rand -base64 48)"
```

Cada servicio en su terminal, respetando dependencias:

```bash
mvn -f offices-service/pom.xml spring-boot:run
mvn -f auth-service/pom.xml spring-boot:run
mvn -f clients-service/pom.xml spring-boot:run
mvn -f employees-service/pom.xml spring-boot:run
mvn -f policies-service/pom.xml spring-boot:run
mvn -f risks-service/pom.xml spring-boot:run
mvn -f credits-service/pom.xml spring-boot:run
mvn -f gateway-service/pom.xml spring-boot:run
```

Bases de desarrollo en Compose: `credit_auth` (`5438`), `credit_clients` (`5433`), `credit_employees` (`5434`), `credit_policies` (`5435`), `credit_risks` (`5436`), `credit_credits` (`5437`) y `credit_offices` (`5439`).

## Docker Compose

```bash
./scripts/create-local-env.sh
./scripts/start-stack.sh
docker compose ps
```

`create-local-env.sh` genera `.env.local` con `JWT_SECRET` y `SMOKE_DEMO_PASSWORD`
aleatorios, sin imprimirlos ni versionarlos. `start-stack.sh` construye las imagenes,
levanta el stack y espera la salud de todos los servicios.

Frontend: `http://localhost:8088`. Gateway: `http://localhost:8080`. Servicios: `8081` a `8087`. Bases: `5433` a `5439`. El servicio legado `postgres` de Compose permanece en `5432`.

No ejecutar `docker compose down -v` salvo que se quiera borrar la persistencia local.

`LIQUIBASE_CONTEXTS=demo` carga oficinas y usuarios demo en `auth-service` y `offices-service`. Las contrasenas demo no se almacenan en el repositorio; se sincronizan en la base local con `set-demo-password.sh`. Para produccion usar `LIQUIBASE_CONTEXTS=default` y aprovisionar usuarios por un canal seguro.

## Smoke test

Con el stack levantado y usuarios demo disponibles:

```bash
export SMOKE_DEMO_PASSWORD="<password de los usuarios demo>"
./scripts/smoke-test.sh
```

Valida login, creacion de oficina/politica con regla, cliente asignado a oficina, evaluacion, regla de aprobacion, aprobacion y desembolso, incluyendo `X-Correlation-Id`.

## E2E con los 8 usuarios demo

```bash
cd frontend
npx playwright install chromium
cd ..
./scripts/e2e-all-users.sh
```

El script requiere Docker, Node.js 22, `curl`, `openssl` y `htpasswd`. Crea o reutiliza
`.env.local`, construye y levanta el stack, sincroniza la contrasena local de las cuentas
demo y ejecuta Playwright contra `http://127.0.0.1:8088`.
La prueba crea o actualiza la politica vigente y datos con identificadores unicos, sin borrar
volumenes ni reutilizar credenciales de produccion.

Cobertura real: `riesgo` (login sin oficina y anulacion auditada), `asesor` (cliente y
solicitud por UI), `analista` (evaluacion manual y aprobacion), `gerente` (aprobacion),
`cajero` y `subgerente` (desembolso), `analista_credito` y `director` (rechazo).

## Pruebas

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 26)
export PATH="$JAVA_HOME/bin:$PATH"

for module in auth-service offices-service clients-service employees-service \
  policies-service risks-service credits-service gateway-service; do
  mvn -B -ntp -f "${module}/pom.xml" test
done
```

Las pruebas de persistencia requieren las bases `credit_*_test` y los usuarios de `scripts/create-test-databases.sh`.

Frontend:

```bash
cd frontend
npm test -- --watch=false
npm run build
npm run format:check
```

## Observabilidad y resiliencia

- Cada servicio expone `/actuator/health` y `/actuator/prometheus`.
- Métricas de negocio: `credits_requests_{created,approved,rejected,disbursed}` en
  `credits-service` y `risk_evaluations{result}` en `risks-service`.
- Prometheus, Grafana y Alertmanager se definen en `ops/`; consulte
  [docs/architecture.md](docs/architecture.md).
- El gateway aplica `connect-timeout`, `response-timeout` y un circuit breaker por ruta con
  fallback `503` controlado.
- Las llamadas servicio a servicio requieren `X-Internal-Service-Token`; el gateway elimina
  ese header de las peticiones entrantes. `INTERNAL_SERVICE_TOKEN` debe estar definido en
  `.env.local` (lo genera `scripts/create-local-env.sh`).

## Pruebas de carga con k6

Requiere [k6](https://k6.io/) y el stack levantado.

```bash
export K6_USERNAME='asesor'
export K6_PASSWORD='<SMOKE_DEMO_PASSWORD>'

k6 run -e BASE_URL=http://127.0.0.1:8080 ops/k6/smoke.js
k6 run -e BASE_URL=http://127.0.0.1:8080 -e K6_USERNAME=riesgo ops/k6/load.js
k6 run -e BASE_URL=http://127.0.0.1:8080 -e OFFICE_ID=2 ops/k6/write-flow.js
k6 run -e BASE_URL=http://127.0.0.1:8080 ops/k6/stress.js
```

`load.js` conviene ejecutarlo con un rol de lectura amplia (`riesgo`/`analista`);
`write-flow.js` requiere `ASESOR_COMERCIAL` y `OFFICE_ID`. Ver
[ops/k6/README.md](ops/k6/README.md).

Resultado de referencia (local, 2026-12-06): humo 88/88 checks, carga 4011/4011, escritura
253/253 y estrés 12033/12033, con 0 % de errores y p95 entre 20 y 66 ms.

## Endpoints principales

| Metodo | Ruta                                      | Acceso                                                                                      |
| ------ | ----------------------------------------- | ------------------------------------------------------------------------------------------- |
| POST   | `/api/auth/login`                         | Publico                                                                                     |
| GET    | `/actuator/health`                        | Publico                                                                                     |
| GET    | `/api/offices`, `/api/offices/{id}`       | Autenticado                                                                                 |
| POST   | `/api/offices`                            | `GERENTE_RIESGO`                                                                            |
| PUT    | `/api/offices/{id}`                       | `GERENTE_RIESGO`                                                                            |
| GET    | `/api/offices/organization-profile`       | Autenticado                                                                                 |
| PUT    | `/api/offices/organization-profile`       | `GERENTE_RIESGO`, `GERENTE_SUCURSAL`                                                        |
| GET    | `/api/clients`, `/api/clients/{id}`       | Autenticado                                                                                 |
| POST   | `/api/clients`                            | `ASESOR_COMERCIAL`                                                                          |
| PUT    | `/api/clients/{id}/contact`                | `ASESOR_COMERCIAL`                                                                          |
| PATCH  | `/api/clients/{id}/segment`                | `GERENTE_RIESGO`; segmento controlado y motivo obligatorio                                  |
| GET    | `/api/clients/{id}/segment/audit`           | `GERENTE_RIESGO`, `AUDITOR`                                                                 |
| GET    | `/api/employees`                          | Autenticado                                                                                 |
| POST   | `/api/employees`                          | `ADMINISTRADOR_RRHH`                                                                        |
| PUT    | `/api/employees/{id}`                     | `ADMINISTRADOR_RRHH`                                                                        |
| POST   | `/api/employees/{id}/deactivate`           | `ADMINISTRADOR_RRHH`; baja lógica                                                           |
| GET    | `/api/policies/current`, `/current/audit` | `GERENTE_RIESGO`, `ANALISTA_RIESGOS`, `AUDITOR`                                             |
| PUT    | `/api/policies/current`                   | `GERENTE_RIESGO`                                                                            |
| GET    | `/api/policies/active`                    | Interno (`X-Internal-Service-Token`)                                                        |
| POST   | `/api/policies/approval-rule`             | Interno (`X-Internal-Service-Token`)                                                        |
| GET    | `/api/risks`                              | Autenticado                                                                                 |
| POST   | `/api/risks`, `/api/risks/evaluate`       | Riesgos / asesor segun ruta                                                                 |
| GET    | `/api/credits`, `/api/credits/{id}`       | Autenticado                                                                                 |
| POST   | `/api/credits`                            | `ASESOR_COMERCIAL`; header `Idempotency-Key` recomendado                                     |
| POST   | `/api/credits/{id}/retry-risk`            | Creador, riesgos o gerencia                                                                 |
| POST   | `/api/credits/{id}/approve`               | Rol exigido por la regla                                                                    |
| POST   | `/api/credits/{id}/reject`                | Riesgos, credito y sucursal; solicitudes aprobadas solo `GERENTE_RIESGO`; requiere `reason` |
| POST   | `/api/credits/{id}/disburse`              | `CAJERO`, credito y sucursal                                                                |

## Notas de seguridad

- `JWT_SECRET` es obligatorio y debe tener al menos 32 bytes.
- La autorizacion se aplica en cada servicio, no solo en el gateway.
- Hibernate valida el esquema; Liquibase es el unico que lo modifica.
- No se editan changesets aplicados: se agregan cambios nuevos.
- No se registran tokens, contrasenas ni secretos.
- La evaluacion de riesgo es idempotente por `CREDIT:{creditRequestId}` y no se acepta score del cliente.

Este proyecto es una base funcional para portafolio, no una plataforma bancaria lista para produccion.
