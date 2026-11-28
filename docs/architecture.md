# Arquitectura del sistema

## Propósito y alcance

La plataforma cubre el ciclo de una solicitud de crédito: autenticación, gestión de
oficinas, clientes y empleados, definición de políticas de riesgo, evaluación automática o
manual, aprobación con reglas por monto y riesgo, rechazo y desembolso.

Es una arquitectura de microservicios con una base PostgreSQL por servicio. Cada servicio
es dueño de sus tablas y migraciones Liquibase, y no consulta la base de otro servicio. La
comunicación síncrona es HTTP; el frontend llega al sistema por el gateway.

Este documento describe el estado actual. Las propuestas de evolución están en el
[roadmap](roadmap.md).

## Contexto

```mermaid
flowchart LR
    User["Usuario de negocio"] --> Browser["Navegador"]
    Browser --> Frontend["frontend<br/>Angular + Node :8088"]
    Frontend -->|"HTTP /api"| Gateway["gateway-service<br/>Spring Cloud Gateway :8080"]
    Gateway --> Auth["auth-service :8081"]
    Gateway --> Clients["clients-service :8082"]
    Gateway --> Employees["employees-service :8083"]
    Gateway --> Policies["policies-service :8084"]
    Gateway --> Risks["risks-service :8085"]
    Gateway --> Credits["credits-service :8086"]
    Gateway --> Offices["offices-service :8087"]

    Auth --> AuthDb[("credit_auth")]
    Clients --> ClientsDb[("credit_clients")]
    Employees --> EmployeesDb[("credit_employees")]
    Policies --> PoliciesDb[("credit_policies")]
    Risks --> RisksDb[("credit_risks")]
    Credits --> CreditsDb[("credit_credits")]
    Offices --> OfficesDb[("credit_offices")]
```

El gateway valida el JWT antes de enrutar. Los servicios de dominio vuelven a validar el
token y aplican sus propias reglas de autorización; el gateway no sustituye esos controles.
`auth-service` emite el token, pero los demás servicios lo validan localmente con el secreto
compartido y no llaman a `auth-service` en cada petición.

## Inventario de servicios

| Servicio            | Puerto | Base / puerto host      | Responsabilidad                                         | Dependencias HTTP                         |
| ------------------- | ------ | ----------------------- | ------------------------------------------------------- | ----------------------------------------- |
| `gateway-service`   | `8080` | Ninguna                 | Enrutamiento `/api/**`, validación JWT, correlation-id  | Todos los servicios de dominio            |
| `auth-service`      | `8081` | `credit_auth:5438`      | Login, BCrypt, emisión y firma de JWT HS256             | Ninguna                                   |
| `clients-service`   | `8082` | `credit_clients:5433`   | Clientes y oficina asignada                             | `offices-service`                         |
| `employees-service` | `8083` | `credit_employees:5434` | Empleados y oficina asignada                            | `offices-service`                         |
| `policies-service`  | `8084` | `credit_policies:5435`  | Política activa, umbrales y reglas de aprobación        | Ninguna                                   |
| `risks-service`     | `8085` | `credit_risks:5436`     | Cálculo, clasificación e idempotencia de evaluación     | `policies-service`                        |
| `credits-service`   | `8086` | `credit_credits:5437`   | Orquestación, estados, aprobación, rechazo y desembolso | `clients`, `offices`, `policies`, `risks` |
| `offices-service`   | `8087` | `credit_offices:5439`   | Oficinas, riesgo de oficina y datos DANE                | Ninguna                                   |
| `frontend`          | `8088` | Ninguna                 | SPA Angular, CSP, proxy `/api` y modo demostración      | `gateway-service`                         |

El contenedor legado `postgres` en `5432` no es usado por los servicios actuales. Las bases
de cada servicio tienen volumen propio; `docker compose down -v` elimina la persistencia y
no debe ejecutarse sin autorización.

## Dependencias entre servicios

```mermaid
flowchart LR
    Gateway["gateway-service"] --> Auth["auth-service"]
    Gateway --> Clients["clients-service"]
    Gateway --> Employees["employees-service"]
    Gateway --> Policies["policies-service"]
    Gateway --> Risks["risks-service"]
    Gateway --> Credits["credits-service"]
    Gateway --> Offices["offices-service"]

    Clients --> Offices
    Employees --> Offices
    Risks --> Policies
    Credits --> Clients
    Credits --> Offices
    Credits --> Policies
    Credits --> Risks
```

Las llamadas internas propagan el mismo JWT y `X-Correlation-Id`. Si una dependencia falla,
cada cliente remoto traduce el error a `RemoteServiceException`; `credits-service` conserva
la solicitud en `PENDING_RISK` cuando el fallo ocurre después de persistirla.

## Propiedad de datos

| Servicio            | Tablas principales                       | Datos propios                                                             |
| ------------------- | ---------------------------------------- | ------------------------------------------------------------------------- |
| `auth-service`      | `app_users`                              | Usuario, hash BCrypt, rol, estado y `office_code`                         |
| `offices-service`   | `offices`                                | Código, ubicación, gerente y nivel de riesgo                              |
| `clients-service`   | `clients`                                | Documento, datos de contacto, segmento y `office_id`                      |
| `employees-service` | `employees`                              | Documento, rol, sucursal y `office_id`                                    |
| `policies-service`  | `risk_policies`, `policy_approval_rules` | Umbrales, tasas por riesgo y reglas de aprobación                         |
| `risks-service`     | `risk_evaluations`                       | Score, resultado, nivel, analista y clave idempotente                     |
| `credits-service`   | `credit_requests`, `credit_installments` | Solicitud, regla, estado, auditoría y cronograma financiero               |
| `gateway-service`   | Ninguna                                  | Sin estado persistente                                                    |

Los identificadores de otra base se guardan como referencias simples (`clientId`,
`officeId`); no existen claves foráneas ni relaciones JPA entre servicios.

## Flujo principal de una solicitud

```mermaid
sequenceDiagram
    autonumber
    actor Asesor as ASESOR_COMERCIAL
    participant FE as frontend
    participant GW as gateway
    participant CR as credits-service
    participant CL as clients-service
    participant OF as offices-service
    participant RI as risks-service
    participant PO as policies-service

    Asesor->>FE: Crear solicitud
    FE->>GW: POST /api/credits
    GW->>CR: JWT + solicitud
    CR->>CL: GET /api/clients/{id}
    CL-->>CR: Cliente + officeId
    CR->>OF: GET /api/offices/{id}
    OF-->>CR: Oficina + riskLevel
    CR->>CR: Guardar PENDING_RISK
    CR->>RI: POST /api/risks/evaluate
    RI->>PO: GET /api/policies/active
    PO-->>RI: Umbrales de política
    RI->>RI: Persistir evaluación CREDIT:{id}
    RI-->>CR: Score, resultado y riskLevel
    alt Riesgo rechaza
        CR->>CR: Guardar REJECTED
    else Requiere revisión
        CR->>PO: POST /api/policies/approval-rule
        PO-->>CR: Rol, alcance, método y tasa
        CR->>CR: Calcular cronograma y guardar UNDER_RISK_REVIEW
    end
    CR-->>FE: Solicitud actualizada
    FE-->>Asesor: Detalle y acciones disponibles
```

Secuencia resumida:

1. El asesor crea la solicitud. `credits-service` consulta cliente y oficina antes de
   persistir, por lo que un fallo en esas consultas no crea una solicitud.
2. La solicitud se guarda como `PENDING_RISK`.
3. `risks-service` reutiliza una evaluación existente para `CREDIT:{creditRequestId}` o
   crea una nueva usando la política vigente.
4. Si el resultado es `REJECTED`, la solicitud pasa a `REJECTED`.
5. Si no, `credits-service` resuelve la regla de aprobación con monto, oficina y niveles de
   riesgo. Sin regla aplicable responde conflicto y la solicitud permanece pendiente.
6. La regla, el método, la tasa y una previsualización del cronograma se guardan en la
   solicitud para que la aprobación use las mismas condiciones aunque la política cambie.
7. Al aprobar, el cronograma se recalcula con la fecha de aprobación y queda congelado.
   `GET /api/credits/{id}` devuelve las condiciones y las cuotas persistidas.

## Estados de la solicitud

```mermaid
stateDiagram-v2
    [*] --> PENDING_RISK: Crear
    PENDING_RISK --> UNDER_RISK_REVIEW: Riesgo no rechaza + regla resuelta
    PENDING_RISK --> REJECTED: Riesgo rechaza
    PENDING_RISK --> UNDER_RISK_REVIEW: Retry exitoso
    UNDER_RISK_REVIEW --> APPROVED: Rol requerido u override de riesgo
    UNDER_RISK_REVIEW --> REJECTED: Rechazo autorizado
    APPROVED --> DISBURSED: Desembolso autorizado
    APPROVED --> REJECTED: Rechazo permitido
    PENDING_RISK --> REJECTED: Rechazo permitido
    DISBURSED --> [*]
    REJECTED --> [*]
```

`CREATED` existe en el enum `CreditStatus`, pero el flujo actual no lo utiliza.

Reglas de aprobación:

- El rol debe coincidir con `requiredApprovalRole`.
- Si `officeScoped=true`, `officeCode` del JWT debe coincidir con el de la solicitud.
- `GERENTE_RIESGO` puede aprobar con anulación de la regla solo si envía un motivo. Se
  guardan `approvedBy`, `approvalReason`, `overrideApplied` y `approvedAt`.
- El rechazo y el desembolso validan el estado y el rol, pero no aplican alcance de oficina
  ni propiedad del asesor. Es una decisión actual documentada para futura revisión.

## Idempotencia y consistencia

- La evaluación automática es idempotente por `evaluation_key = CREDIT:{creditRequestId}`.
- La creación de una solicitud no es idempotente: un reintento del cliente HTTP puede crear
  otra solicitud. No hay `Idempotency-Key` ni clave única de negocio.
- No hay transacciones distribuidas, sagas ni patrón outbox.
- La persistencia previa y el estado `PENDING_RISK` permiten reintentar la evaluación, pero
  no compensan automáticamente una solicitud creada por duplicado.
- No hay reintentos automáticos, timeouts explícitos ni circuit breakers en los
  `RestClient`. Un proveedor lento puede consumir hilos del servicio llamador.

## Seguridad

- Autenticación con JWT firmado en HS256. Claims relevantes: `sub` (usuario), `role`,
  `officeCode`, `iss` y expiración.
- `JWT_SECRET` debe tener al menos 32 bytes y es compartido por todos los servicios.
- El gateway valida firma, issuer y expiración; cada servicio de dominio vuelve a validar y
  aplica autorización por rol.
- `policies-service` exige `X-Internal-Service-Token` en las rutas internas
  `/api/policies/active` y `/api/policies/approval-rule`; el gateway elimina ese header si
  llega desde el exterior. `risks-service` y `credits-service` lo envían con el valor de
  `INTERNAL_SERVICE_TOKEN`.
- La identidad, el rol y la oficina nunca se toman como datos confiables del cuerpo.
- Las contraseñas se almacenan con BCrypt. El usuario demo se carga con contexto Liquibase
  `demo`; la contraseña local se sincroniza fuera del repositorio.
- No hay refresh token, revocación, rotación de claves, MFA ni recuperación de contraseña.
- El frontend mantiene el token solo en memoria y no lo persiste en almacenamiento web.
- La CSP y las cabeceras de seguridad las aplica `frontend/server.mjs`; el gateway no añade
  cabeceras de navegador.

## Observabilidad y operación

- Todos los servicios exponen `/actuator/health` e `/actuator/info`.
- Los servicios MVC y el gateway generan o propagan `X-Correlation-Id`; los servicios MVC
  lo incluyen en el patrón de log mediante MDC.
- No hay métricas Prometheus, trazas distribuidas, logs centralizados ni alertas.
- El stack local se levanta con Docker Compose; los servicios tienen healthcheck y ejecutan
  como usuario no root.
- El frontend incluye un servidor Node de referencia con CSP por nonce y proxy `/api`.
- En producción faltan TLS, gestión de secretos, backups, alta disponibilidad, límites de
  tasa, WAF y un proxy inverso endurecido.

## Despliegue local

```bash
./scripts/create-local-env.sh
./scripts/start-stack.sh
```

Servicios: `8080` a `8087`, frontend `8088`, bases `5433` a `5439` y `5438`. El detalle de
comandos, variables y pruebas está en el [README raíz](../README.md).

## Documentos relacionados

- [Arquitectura backend](backend-architecture.md)
- [Arquitectura frontend](frontend-architecture.md)
- [Auditoría de documentación](documentation-audit.md)
- [Roadmap](roadmap.md)
