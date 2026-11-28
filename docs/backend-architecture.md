# Arquitectura backend

## Principios

- Un servicio por dominio, con base PostgreSQL y migraciones propias.
- Hibernate valida el esquema; Liquibase es el único que lo modifica.
- Sin claves foráneas ni consultas SQL entre bases de servicios.
- DTOs en los bordes HTTP; las entidades no se exponen directamente.
- El JWT se valida en el gateway y otra vez en cada servicio.
- La identidad y los permisos se obtienen del token, nunca del cuerpo.
- Las llamadas internas propagan JWT y `X-Correlation-Id`.
- Operaciones sensibles se validan en el backend, aunque el frontend oculte acciones.

## Tecnología

- Java 26 y Spring Boot 4.1.2.
- Spring MVC para los servicios de dominio; Spring WebFlux para el gateway.
- Spring Security OAuth2 Resource Server con JWT HS256; BCrypt en autenticación.
- Spring Data JPA, Hibernate `ddl-auto=validate` y PostgreSQL 18.
- Liquibase por servicio.
- `RestClient` para integración síncrona; no se usa OpenFeign ni WebClient en dominio.
- Actuator con `health` e `info`.
- Maven y Docker multi-stage con usuario no root.

## Capas por servicio

```mermaid
flowchart TB
    HTTP["Controller / DTO"] --> SEC["Spring Security + correlación"]
    SEC --> SVC["Service / reglas de negocio"]
    SVC --> REPO["Repository / JPA"]
    REPO --> DB[("PostgreSQL propio")]
    SVC --> CLIENT["Client RestClient"]
    CLIENT --> REMOTE["Otro microservicio"]
    SVC --> EX["Excepciones de dominio"]
    EX --> HANDLER["ApiExceptionHandler"]
```

| Capa                           | Responsabilidad                                                        |
| ------------------------------ | ---------------------------------------------------------------------- |
| `controller`                   | Rutas, validación de entrada, extracción de claims y DTO de salida     |
| `service`                      | Reglas, transacciones, resolución de reglas y control de estados       |
| `repository`                   | Acceso JPA limitado a la base del servicio                             |
| `client`                       | Integración HTTP con otros servicios, propagación de JWT y correlación |
| `entity`                       | Modelo persistente y enums del dominio                                 |
| `dto`                          | Contratos HTTP; se evita exponer entidades                             |
| `config`                       | Seguridad, clientes HTTP y correlation-id                              |
| `exception`                    | Errores remotos y traducción de fallos de integración                  |
| `controller/*ExceptionHandler` | Formato de error HTTP y mapeo de excepciones                           |

## Catálogo y responsabilidades

| Servicio            | Implementación principal                                            | Notas                                                                       |
| ------------------- | ------------------------------------------------------------------- | --------------------------------------------------------------------------- |
| `auth-service`      | `AuthController`, `JwtService`, `AppUserDetailsService`             | Único emisor de tokens; resto de rutas `denyAll`                            |
| `offices-service`   | `OfficeController`, `OfficeService`                                 | Consulta, creación y actualización; `code` único y riesgo `LOW/MEDIUM/HIGH` |
| `clients-service`   | `ClientController`, `ClientService`, `OfficeDirectoryClient`        | Valida oficina; contacto comercial; segmento controlado y auditado por riesgo |
| `employees-service` | `EmployeeController`, `EmployeeService`, `OfficeDirectoryClient`    | RR. HH. administra fichas; baja lógica; no administra cuentas de autenticación |
| `policies-service`  | `RiskPolicyController`, `RiskPolicyService`                         | Política activa única, tasas por riesgo y resolución de reglas              |
| `risks-service`     | `RiskEvaluationController`, `RiskEvaluationService`, `PolicyClient` | Evalúa, registra evaluación manual e idempotencia                           |
| `credits-service`   | `CreditRequestController`, `CreditRequestService`                   | Orquesta llamadas, calcula el cronograma y controla estados y aprobación    |
| `gateway-service`   | `SecurityConfig`, `CorrelationIdGatewayFilter`                      | Enruta `/api/**`; no contiene lógica de negocio                             |

## Contratos y autorización

| Método y ruta                       | Autorización efectiva                                                        |
| ----------------------------------- | ---------------------------------------------------------------------------- |
| `POST /api/auth/login`              | Público                                                                      |
| `GET /api/offices`, `/{id}`         | Autenticado                                                                  |
| `POST /api/offices`, `PUT /{id}`    | `GERENTE_RIESGO`                                                             |
| `GET /api/offices/organization-profile` | Autenticado                                                               |
| `PUT /api/offices/organization-profile` | `GERENTE_RIESGO`, `GERENTE_SUCURSAL`                                      |
| `GET /api/clients`, `/{id}`         | Autenticado                                                                  |
| `POST /api/clients`                 | `ASESOR_COMERCIAL`                                                           |
| `PUT /api/clients/{id}/contact`     | `ASESOR_COMERCIAL`; solo correo y teléfono                                   |
| `PATCH /api/clients/{id}/segment`   | `GERENTE_RIESGO`; motivo obligatorio y auditoría                             |
| `GET /api/clients/{id}/segment/audit` | `GERENTE_RIESGO`, `AUDITOR`                                                |
| `GET /api/employees`                | Autenticado                                                                  |
| `POST`, `PUT /api/employees`        | `ADMINISTRADOR_RRHH`; roles de riesgo/RR. HH. se asignan por proceso separado |
| `POST /api/employees/{id}/deactivate` | `ADMINISTRADOR_RRHH`; baja lógica, no revoca cuentas/JWT                    |
| `GET /api/policies/current`, `/current/audit` | `GERENTE_RIESGO`, `ANALISTA_RIESGOS`, `AUDITOR`                     |
| `PUT /api/policies/current`         | `GERENTE_RIESGO`                                                             |
| `GET /api/policies/active`          | Interno con `X-Internal-Service-Token`                                       |
| `POST /api/policies/approval-rule`  | Interno con `X-Internal-Service-Token`                                       |
| `GET /api/risks`                    | Autenticado                                                                  |
| `POST /api/risks/evaluate`          | `ASESOR_COMERCIAL`, `ANALISTA_RIESGOS`                                       |
| `POST /api/risks`                   | `ANALISTA_RIESGOS`                                                           |
| `GET /api/credits`, `/{id}`         | Autenticado                                                                  |
| `POST /api/credits`                 | `ASESOR_COMERCIAL`                                                           |
| `POST /api/credits/{id}/approve`    | `GERENTE_SUCURSAL`, `ANALISTA_RIESGOS`, `GERENTE_RIESGO`                     |
| `POST /api/credits/{id}/retry-risk` | `ASESOR_COMERCIAL`, `GERENTE_SUCURSAL`, `ANALISTA_RIESGOS`, `GERENTE_RIESGO` |
| `POST /api/credits/{id}/reject`     | Riesgos, crédito, gerencia y dirección; crédito `APPROVED`: solo `GERENTE_RIESGO`; requiere motivo |
| `POST /api/credits/{id}/disburse`   | Cajero, crédito, subgerencia, gerencia y dirección de sucursal               |

Además del rol, `credits-service` valida la regla almacenada al aprobar:

- El rol debe coincidir exactamente con `requiredApprovalRole`.
- Si la regla tiene `officeScoped=true`, debe coincidir `officeCode` del JWT.
- `GERENTE_RIESGO` puede anular la regla con un motivo obligatorio y auditado.
- `ASESOR_COMERCIAL` solo puede reintentar solicitudes creadas por él.

El rechazo requiere un motivo y registra `rejected_by`, `rejected_at` y `rejection_reason`.
Si la solicitud ya está `APPROVED`, solo `GERENTE_RIESGO` puede rechazarla. El rechazo y el
desembolso no aplican alcance de oficina ni propiedad.

## Autenticación

- `auth-service` autentica con BCrypt y emite un JWT HS256.
- Claims: `sub`, `role`, `officeCode` opcional, `iss` y expiración (`JWT_TTL`, por defecto
  `PT1H`).
- Todos los servicios comparten `JWT_SECRET` y `JWT_ISSUER`.
- El gateway exige token salvo en `/api/auth/login` y `/actuator/health`.
- El gateway elimina `X-Internal-Service-Token` enviado por clientes externos.
- `policies-service` exige `X-Internal-Service-Token` en `/api/policies/active` y
  `/api/policies/approval-rule`; el valor se comparte con `risks-service` y `credits-service`
  mediante `INTERNAL_SERVICE_TOKEN` y no se usa como token de usuario.
- Los servicios MVC convierten el claim `role` en autoridad sin prefijo `ROLE_`.
- No hay refresh token, revocación, rotación de claves ni autenticación asimétrica.
- El token se mantiene en memoria en el frontend; no se persiste en el navegador.

## Persistencia y migraciones

| Servicio            | Cambios Liquibase                                                                  |
| ------------------- | ---------------------------------------------------------------------------------- |
| `auth-service`      | `db.changelog-users.yaml`, `db.changelog-demo.yaml`                                |
| `offices-service`   | `db.changelog-master.yaml`, `db.changelog-demo.yaml`                               |
| `clients-service`   | `db.changelog-master.yaml`                                                         |
| `employees-service` | `db.changelog-master.yaml`                                                         |
| `policies-service`  | `db.changelog-master.yaml`, `db.changelog-rules.yaml`, `db.changelog-single-active.yaml`, `db.changelog-pricing.yaml`, `db.changelog-current-policy.yaml` |
| `risks-service`     | `db.changelog-master.yaml`                                                         |
| `credits-service`   | `db.changelog-master.yaml`, `db.changelog-risk.yaml`, `db.changelog-approval.yaml`, `db.changelog-payment-plan.yaml` |
| `gateway-service`   | Sin base de datos                                                                  |

Reglas de evolución:

- No editar un changeset ya aplicado; agregar uno nuevo.
- Probar migraciones contra PostgreSQL real.
- Los contextos `demo` solo cargan usuarios y oficinas demo en `auth` y `offices`.
- Las restricciones `CHECK` y únicas refuerzan las validaciones de aplicación.

### Modelo de datos resumido

- `app_users`: usuario único, hash BCrypt, rol, `enabled`, `office_code`.
- `offices`: `code` único, ubicación, DANE de cinco dígitos, gerente y riesgo.
- `clients`: documento único, contacto, segmento y `office_id`.
- `employees`: documento único, rol, sucursal y `office_id`.
- `risk_policies`: umbrales, monto máximo de aprobación automática, método y tasas anuales
  por riesgo (`12/18/24` por defecto).
- `policy_approval_rules`: rango, oficina, riesgos, rol, alcance y prioridad.
- `risk_evaluations`: score 0–100, resultado, nivel, analista y `evaluation_key` único.
- `credit_requests`: solicitud, evaluación, regla, estado, aprobador, motivo, override y
  condiciones financieras congeladas.
- `credit_installments`: cuota, fecha, saldo inicial, capital, interés, total y saldo final;
  pertenece a una solicitud y se reemplaza al recalcular antes de aprobar.

## Evaluación de riesgo

El score automático parte del segmento:

| Segmento   | Score base |
| ---------- | ---------- |
| `VIP`      | 90         |
| `PREMIUM`  | 80         |
| `STANDARD` | 70         |
| Otro       | 60         |

Ajustes:

- Monto mayor a dos veces `maxAmountAutoApprove`: −25.
- Monto mayor a `maxAmountAutoApprove`: −15.
- Monto mayor al 75% de `maxAmountAutoApprove`: −5.
- Plazo mayor a 60 meses: −15.
- Plazo mayor a 36 meses: −5.
- El resultado se limita a `[0, 100]`.

Resultado y nivel:

- `REJECTED` si `score < minScore`.
- `APPROVED` si el monto es menor o igual a `maxAmountAutoApprove`.
- `MANUAL_REVIEW` en los demás casos.
- `LOW` desde `lowRiskMinScore` (default 80).
- `MEDIUM` desde `mediumRiskMinScore` (default 60).
- `HIGH` por debajo del umbral medio.

La evaluación automática es idempotente por `CREDIT:{creditRequestId}`. La evaluación
manual registra score y resultado, pero no actualiza por sí sola el estado del crédito ni
genera una clave idempotente.

## Condiciones financieras y cronograma

La política activa define `defaultAmortizationMethod` y una tasa anual por nivel de riesgo
(`lowRiskAnnualRate`, `mediumRiskAnnualRate`, `highRiskAnnualRate`). La resolución de la
regla devuelve el método y la tasa aplicables; la tasa nunca se acepta desde la solicitud.

`credits-service` calcula el plan con interés mensual equivalente (`tasa anual / 12`) y
redondeo monetario a dos decimales, ajustando la última cuota para que el capital sume
exactamente el monto solicitado:

- `FRENCH`: cuota total constante.
- `GERMAN`: capital constante y cuota decreciente.
- `AMERICAN`: interés periódico y capital al vencimiento.

Al crear la solicitud se persiste una previsualización con fechas desde la creación. Al
aprobar se recalcula con la fecha de aprobación y el plan queda congelado; la aprobación
usa las condiciones guardadas en la regla, no la política vigente del momento. Las
solicitudes anteriores a este corte no tienen cronograma y no se rellenan retroactivamente.

## Resolución de reglas de aprobación

Solo puede existir una política vigente. `PUT /api/policies/current` la crea si no existe o la
edita en sitio, incrementa `revision` y registra auditoría; no hay versiones ni transiciones.
Un índice único parcial respalda la invariante. La política vigente debe incluir una regla
general (monto desde `0`, sin máximo, oficina ni riesgos específicos).

Una regla aplica si:

- Está activa.
- El monto está dentro de `[minAmount, maxAmount]`.
- Coincide `officeCode` cuando la regla lo define.
- Coincide el riesgo de oficina cuando la regla lo define.
- Coincide el riesgo de cliente cuando la regla lo define.

Se elige la mayor `priority`; en empate, la regla con menor `id`. La regla general garantiza
un candidato para cualquier solicitud; si aun así no hay coincidencia se responde `409` y
`credits-service` deja la solicitud pendiente.

## Errores e integración

Formato habitual:

```json
{ "error": "Mensaje" }
```

Errores de validación con detalle por campo:

```json
{
  "error": "Datos de entrada inválidos",
  "fields": {
    "requestedAmount": "debe ser mayor o igual a 0.01"
  }
}
```

Mapeo relevante:

- Validación de request: `400`.
- Reglas de negocio con `IllegalStateException`: `409` en los servicios que lo manejan.
- Recurso remoto no encontrado: traducido a `400`, `404` o `503` según el cliente.
- Dependencia no disponible o respuesta inválida: `502`.
- Conflicto de regla de aprobación: `409`.
- Violación de unicidad o restricción: `409` en los servicios que la manejan.

El contrato no es completamente uniforme: algunos `ResponseStatusException` conservan el
formato por defecto de Spring. La estandarización con RFC 9457/OpenAPI está en el roadmap.

### Propagación

Los clientes `RestClient` añaden:

- `Authorization: Bearer <token>` desde el `SecurityContext`.
- `X-Correlation-Id` desde MDC.

El gateway genera un ID válido si no llega o si no cumple
`[A-Za-z0-9._-]{1,128}`; cada servicio MVC aplica la misma validación y devuelve el header
en la respuesta.

## Pruebas backend

Cada servicio tiene pruebas de contexto/autorización, y los servicios con persistencia
prueban que Liquibase crea el esquema y los datos sobreviven al reinicio. Los servicios con
integración prueban propagación de token, mapeo de errores y reglas de negocio.

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 26)
export PATH="$JAVA_HOME/bin:$PATH"

for module in auth-service offices-service clients-service employees-service \
  policies-service risks-service credits-service gateway-service; do
  mvn -B -ntp -f "${module}/pom.xml" test
done
```

Las pruebas de persistencia usan bases `credit_*_test` creadas por
`scripts/create-test-databases.sh`. No usan Testcontainers; esa es una mejora pendiente.

## Operación

- Healthcheck: `/actuator/health`; información: `/actuator/info`.
- Logs con correlation-id en el patrón de consola.
- Sin métricas, trazas ni logs centralizados.
- Sin timeouts, reintentos automáticos ni circuit breakers en `RestClient`.
- Los servicios son stateless; el estado vive en PostgreSQL.
- Docker Compose levanta el conjunto, pero no representa un despliegue productivo.

## Limitaciones conocidas

- No hay contratos OpenAPI ni pruebas de contrato.
- No hay idempotencia para crear solicitudes.
- No hay paginación ni filtros en los listados.
- Créditos expone `GET /{id}` con condiciones y cuotas; empleados y políticas no tienen
  detalle y el frontend los resuelve desde el listado.
- No hay auditoría inmutable separada de `credit_requests`.
- La aprobación, el rechazo y el desembolso no están cubiertos por pruebas E2E de todas las
  combinaciones de rol y oficina.
- No hay soporte para actualizar o borrar clientes, empleados o créditos.

## Documentos relacionados

- [Arquitectura del sistema](architecture.md)
- [Arquitectura frontend](frontend-architecture.md)
- [Auditoría de documentación](documentation-audit.md)
- [Roadmap](roadmap.md)
