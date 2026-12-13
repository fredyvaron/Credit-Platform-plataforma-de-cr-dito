# Documentación del Proyecto – Credit Platform

> **Base para PDF de entrega.** Puedes exportar este archivo a PDF (VS Code, Google Docs, Markdown to PDF) y agregar capturas desde `../evidencias/`.

## 1. Información general

- **Título:** Credit Platform – Plataforma de solicitudes de crédito con microservicios
- **Autor:** Fredy Alberto Varon Guzman
- **Repositorio:** https://github.com/fredyvaron/Credit-Platform-plataforma-de-cr-dito
- **Material de entrega:** https://github.com/fredyvaron/Credit-Platform-plataforma-de-cr-dito/tree/main/entrega
- **Evidencias:** https://github.com/fredyvaron/Credit-Platform-plataforma-de-cr-dito/tree/main/evidencias
- **Correo:** f.varon@uniandes.edu.co
- **Curso:** Bootcamp Backend con Java y Spring – Código Facilito
- **Tipo:** Proyecto libre (backend)

## 2. Descripción

Credit Platform es una plataforma backend para gestionar el ciclo de vida de una solicitud de crédito. Permite autenticar usuarios por rol, gestionar oficinas y clientes, configurar políticas de riesgo, evaluar solicitudes, aprobar/rechazar y desembolsar créditos.

El objetivo del proyecto es demostrar el uso de Spring Boot en una arquitectura de microservicios con buenas prácticas: APIs REST, seguridad, persistencia, validación, manejo de errores, documentación OpenAPI y observabilidad.

## 3. Alcance funcional

### Flujo principal (E2E)
1. El usuario inicia sesión y obtiene un JWT.
2. Un rol autorizado gestiona oficinas/políticas.
3. Un asesor comercial crea clientes y solicitudes de crédito.
4. El sistema evalúa riesgo y aplica reglas de aprobación.
5. Un rol autorizado aprueba o rechaza la solicitud.
6. Un rol autorizado desembolsa la solicitud aprobada.

### Roles (ejemplo)
- `GERENTE_RIESGO`: políticas/oficinas y anulaciones autorizadas.
- `ANALISTA_RIESGOS`: evaluación/aprobación según regla.
- `ASESOR_COMERCIAL`: creación de clientes y solicitudes.
- `CAJERO`: desembolso.
- Otros roles de negocio: analista de crédito, subgerente, gerente, director, auditor, cumplimiento.

## 4. Arquitectura

### Estilo
Arquitectura de **microservicios** con **API Gateway**.

### Servicios
- `gateway-service` (8080): entrada única, enrutamiento, seguridad perimetral.
- `auth-service` (8081): autenticación JWT y usuarios.
- `clients-service` (8082): clientes.
- `employees-service` (8083): empleados.
- `policies-service` (8084): políticas/reglas de riesgo.
- `risks-service` (8085): evaluación de riesgo.
- `credits-service` (8086): solicitudes de crédito.
- `offices-service` (8087): oficinas.
- `frontend` (8088): interfaz web (apoyo para demo).

### Diagrama (resumen)

```text
Cliente/Frontend
      |
      v
 Gateway (8080)
   ├─ Auth (8081)      -> credit_auth
   ├─ Clients (8082)   -> credit_clients
   ├─ Employees (8083) -> credit_employees
   ├─ Policies (8084)  -> credit_policies
   ├─ Risks (8085)     -> credit_risks
   ├─ Credits (8086)   -> credit_credits
   └─ Offices (8087)   -> credit_offices
```

### Comunicación
- HTTP/REST entre servicios.
- Propagación de JWT y `X-Correlation-Id`.
- Token interno para llamadas de servicio a servicio (`X-Internal-Service-Token`).
- Cada servicio es dueño de su base de datos (no hay acceso cruzado a BD).

## 5. Tecnologías

- Java 26
- Spring Boot 4.1.2
- Spring Web / Spring Validation
- Spring Security (JWT / OAuth2 Resource Server)
- Spring Data JPA (Hibernate `validate`)
- PostgreSQL
- Liquibase
- Spring Cloud Gateway
- Spring Boot Actuator + Micrometer Prometheus
- Docker / Docker Compose
- OpenAPI/Swagger (springdoc)
- Playwright / k6 (pruebas E2E/carga)

## 6. Modelo de datos (resumen)

Cada microservicio maneja su propio modelo. Ejemplos:

- **Auth:** usuarios, credenciales hash, roles.
- **Offices:** oficinas, perfil de organización.
- **Clients:** clientes, segmento, auditoría de cambios.
- **Employees:** empleados, estado (activo/inactivo).
- **Policies:** política vigente, reglas de aprobación.
- **Risks:** evaluaciones de riesgo.
- **Credits:** solicitudes de crédito, estado, aprobaciones, desembolso, soporte documental.

> Para el PDF, incluir capturas de entidades/tablas o diagramas desde los docs del repositorio.

## 7. Endpoints principales (ejemplos)

| Método | Endpoint | Descripción | Acceso |
|---|---|---|---|
| POST | `/api/auth/login` | Login y generación de JWT | Público |
| GET | `/api/clients` | Listar clientes | Autenticado |
| POST | `/api/clients` | Crear cliente | `ASESOR_COMERCIAL` |
| GET | `/api/policies/current` | Ver política vigente | Roles autorizados |
| POST | `/api/risks/evaluate` | Evaluar riesgo | Según rol/ruta |
| POST | `/api/credits` | Crear solicitud de crédito | `ASESOR_COMERCIAL` |
| POST | `/api/credits/{id}/approve` | Aprobar solicitud | Rol exigido por regla |
| POST | `/api/credits/{id}/disburse` | Desembolsar | Rol autorizado |
| GET | `/actuator/health` | Salud del servicio | Público |
| GET | `/v3/api-docs` | OpenAPI JSON | Público (demo) |
| GET | `/swagger-ui/index.html` | Swagger UI | Público (demo) |

## 8. Seguridad

- Autenticación con **JWT**.
- Autorización por **roles** en backend.
- Validación de identidad/rol desde el token (no confiar en datos sensibles enviados por el cliente).
- Endpoints protegidos por servicio con reglas específicas.
- Manejo de sesiones stateless.
- Token interno para comunicación entre servicios.

## 9. Validación y manejo de errores

- Validación de DTOs con `jakarta.validation` (`@NotBlank`, `@NotNull`, `@Email`, etc.).
- Manejo global de excepciones con `ApiExceptionHandler` / `AuthExceptionHandler`.
- Respuestas HTTP coherentes (400, 401, 403, 404, 409, 503 según caso).
- Correlation ID para trazabilidad.

## 10. Documentación OpenAPI

Se agregó Swagger/OpenAPI con `springdoc-openapi`.

- Swagger UI por servicio: `http://localhost:8081/swagger-ui/index.html` (auth), `8082` clients, `8083` employees, `8084` policies, `8085` risks, `8086` credits, `8087` offices, `8080` gateway.
- OpenAPI JSON: `/v3/api-docs`.
- En Swagger se configuró esquema `bearerAuth` (JWT) para probar endpoints protegidos.

**Evidencias:** `evidencias/swagger-*.png`, `evidencias/openapi-*.json`.

## 11. Monitoreo

- Actuator: `/actuator/health`, `/actuator/prometheus`.
- Métricas habilitadas para Prometheus.
- Stack incluye Prometheus/Grafana/Alertmanager en Docker Compose.

**Evidencia:** `evidencias/health-and-openapi.txt`.

## 12. Pruebas

### Pruebas automatizadas (ejecutadas en esta entrega)
- `auth-service`: `mvn -B -ntp -f auth-service/pom.xml test` → **BUILD SUCCESS** (10 tests, 0 fallos).
- `clients-service`: `mvn -B -ntp -f clients-service/pom.xml test` → **BUILD SUCCESS** (40 tests, 0 fallos).
- Compilación: `mvn -DskipTests compile` en los 8 módulos → **BUILD SUCCESS**.

### Prueba E2E (smoke)
Se ejecutó `./scripts/smoke-test.sh` con stack Docker levantado.
- Resultado final: **EXIT:0** (exitoso).
- Flujo validado: login, oficina, política con reglas, cliente, creación de crédito, evaluación de riesgo, aprobación y desembolso.

**Evidencia:** `evidencias/smoke-test.txt`.

## 13. Ejecución del proyecto

### Requisitos
- Docker / Docker Desktop
- Java 26 + Maven (para ejecución local/pruebas)
- Node.js 22 (para frontend/E2E UI)

### Levantar con Docker
```bash
./scripts/create-local-env.sh
./scripts/start-stack.sh
```

### URLs
- Frontend: http://localhost:8088
- Gateway: http://localhost:8080
- Swagger (auth): http://localhost:8081/swagger-ui/index.html

## 14. Limitaciones y mejoras futuras

- Agregar perfil H2/demo para cumplir literalmente la rúbrica si el evaluador lo exige.
- Evaluar agregar Basic Auth en perfil de demo (actualmente JWT).
- Aumentar cobertura de tests por endpoint.
- Agregar HATEOAS (punto extra).
- Ajustar recursos Docker para evitar OOM en equipos con poca RAM.

## 15. Conclusión

El proyecto demuestra una solución backend completa con Spring Boot, aplicando arquitectura de microservicios, seguridad, persistencia, validación, manejo de errores, documentación OpenAPI y monitoreo, con evidencia de ejecución end-to-end.
