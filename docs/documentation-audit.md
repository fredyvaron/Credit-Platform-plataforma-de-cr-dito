# Auditoría de documentación

Fecha de revisión: 2026-10-25.

## Alcance y método

Se revisaron los README de los ocho servicios, controladores, configuración de seguridad,
clientes HTTP, migraciones, `docker-compose.yml` y scripts. La comprobación fue estática; no
se ejecutaron pruebas de runtime para esta auditoría documental.

El objetivo es medir qué puede entender y operar una persona nueva usando solo la
documentación existente, y separar esa deuda de los defectos de código.

## Cobertura

Estado inicial encontrado antes de esta actualización. Los ocho servicios tenían README,
variables, comandos de ejecución, pruebas y Docker individual. Ninguno enlazaba la
arquitectura transversal ni documentaba el contrato de errores y la correlación. Esos
enlaces y notas se añadieron después de la auditoría.

| Servicio            | README | API y roles | Variables | Persistencia | Dependencias | Correlación / errores | Health / Docker | Pruebas | Arquitectura |
| ------------------- | ------ | ----------- | --------- | ------------ | ------------ | --------------------- | --------------- | ------- | ------------ |
| `auth-service`      | Sí     | Parcial     | Sí        | Parcial      | Sí           | No                    | Sí              | Sí      | No           |
| `offices-service`   | Sí     | Sí          | Sí        | Parcial      | No aplica    | No                    | Sí              | Sí      | No           |
| `clients-service`   | Sí     | Sí          | Sí        | Parcial      | Sí           | No                    | Sí              | Sí      | No           |
| `employees-service` | Sí     | Sí          | Sí        | Parcial      | Sí           | No                    | Sí              | Sí      | No           |
| `policies-service`  | Sí     | Parcial     | Sí        | Parcial      | No aplica    | No                    | Sí              | Sí      | No           |
| `risks-service`     | Sí     | Sí          | Sí        | Parcial      | Sí           | No                    | Sí              | Sí      | No           |
| `credits-service`   | Sí     | Sí          | Sí        | Parcial      | Sí           | Parcial               | Sí              | Sí      | No           |
| `gateway-service`   | Sí     | Parcial     | Sí        | No aplica    | Sí           | No                    | Sí              | Sí      | No           |

Criterios:

- **API y roles**: rutas y autorización suficientes para probar el servicio.
- **Persistencia**: base, tablas, migraciones, contextos y restricciones.
- **Correlación / errores**: `X-Correlation-Id`, formato de error y códigos.
- **Arquitectura**: enlace a contexto, dependencias y flujos transversales.

## Hallazgos

### Alta prioridad documental

1. `credits-service/README.md` afirmaba que la solicitud se guarda antes de llamar a
   servicios externos. En el código se consultan cliente y oficina antes de persistir. Solo
   los fallos posteriores al guardado dejan la solicitud en `PENDING_RISK`. El README fue
   corregido.
2. No hay un contrato HTTP central: faltan cuerpos de request/response, errores y códigos por
   endpoint. Los ejemplos de `auth` y `policies` son incompletos.
3. `docs/roadmap.md` estaba obsoleto: describía Flyway y fases ya completadas.
4. No se documentaba la propagación de `X-Correlation-Id`, su validación ni su presencia en
   logs y respuestas.

### Prioridad media

5. Los README no enlazan la arquitectura global ni explican que Docker Compose se construye
   desde la raíz.
6. No hay modelo de datos transversal con propietario, tablas y migraciones por servicio.
7. La autorización de `gateway-service` se describe de forma general; falta distinguir la
   validación del gateway de la autorización de cada servicio.
8. Los listados no tienen paginación ni filtros, y varios recursos no tienen `GET /{id}`.
   Esto afecta al consumo del frontend y debe quedar explícito.
9. El flujo de estados `CREATED`, la evaluación manual y su falta de sincronización con el
   crédito no están documentados de forma completa.
10. No hay runbook de fallos: dependencia caída, política ausente, regla sin coincidencia,
    reintento y recuperación.

### Prioridad baja

11. Faltan enlaces entre documentos y una convención de actualización.
12. No hay diagramas de secuencia, dependencias ni estados fuera de este esfuerzo.
13. No se describen las limitaciones de seguridad de producción: TLS, rotación de secretos,
    revocación, rate limiting, backups y observabilidad.
14. No hay documentación de las suites E2E live/demo ni de sus requisitos.

## Defectos de código detectados durante la revisión

Estos puntos no se corrigieron porque el alcance era documental:

- `credits-service/src/main/java/com/fredy/credits_service/config/SecurityConfig.java:75`
  incluye `GERENTE_SUSCURSAL`, rol inexistente. No habilita permisos reales porque ningún
  usuario tiene ese valor, pero debe eliminarse.
- Los `RestClient` no configuran timeouts, reintentos ni circuit breakers.
- La evaluación manual de riesgo no actualiza el estado del crédito ni genera clave
  idempotente.
- El rechazo y el desembolso no aplican alcance de oficina ni propiedad del asesor.

## Resultado

La documentación por servicio sirve para ejecutar y probar cada componente, pero no basta
para entender el sistema completo ni para operar fallos. Los nuevos documentos cubren
arquitectura, backend, frontend y roadmap; los README ya se enlazan entre sí y se corrigió
la imprecisión del flujo de crédito.

La deuda restante principal es contractual: OpenAPI, códigos de error estables, pruebas de
contrato y runbooks. Está priorizada en el [roadmap](roadmap.md).
