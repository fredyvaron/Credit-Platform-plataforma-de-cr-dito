# Deuda técnica y alcance del sistema de crédito

Fecha de corte: 2026-12-06. Actualizado: 2026-12-08 (endurecimiento para demo y beta).

Este documento separa lo que ya existe, lo que se puede cerrar con bajo riesgo, lo que
requiere una decisión de negocio y lo que no debe intentarse en un solo corte. El código y
las migraciones siguen siendo la fuente de verdad.

## Lectura rápida

| Clasificación | Significado |
| --- | --- |
| **Ahora** | Corrección o habilitador necesario para que el flujo actual sea confiable. |
| **Siguiente** | Alcance acotado, verificable y sin dependencia externa obligatoria. |
| **Futuro** | Requiere integración, regulación, contabilidad o definición de producto. |
| **No en un solo corte** | Depende de terceros, dinero real, datos sensibles o decisiones legales. |

## Cierre del corte beta (2026-12-06)

Implementado y validado en local:

- Ciclo de vida de usuario en `auth-service`: cambio obligatorio de contraseña, bloqueo por
  intentos fallidos, `token_version`, `office_id`/`employee_id` y alta/baja de empleados.
- `X-Internal-Service-Token` en llamadas servicio a servicio (auth, employees, policies,
  risks y credits) y remoción del header en el gateway.
- Secretos fuera del repositorio (`.env.local`), puertos de aplicación atados a `127.0.0.1` y
  contraseñas de bases exigidas por Compose.
- Alcance por oficina en clientes y créditos, con pruebas por rol.
- Timeouts y circuit breakers en gateway y clientes HTTP, con fallback `503` controlado.
- Idempotencia de creación de crédito con `Idempotency-Key`, índice único y `409` si la clave
  pertenece a otro creador; desembolso idempotente.
- Observabilidad: `/actuator/prometheus` por servicio, métricas de negocio
  `credits_requests_{created,approved,rejected,disbursed}` y `risk_evaluations{result}`,
  Prometheus, Grafana y Alertmanager.
- Pruebas de carga k6 en `ops/k6` (humo, carga, flujo de escritura y estrés).

Resultados verificados el 2026-12-06:

- Suite backend: 285 pruebas, 0 fallos (incluye regresiones de los dos defectos de esta sección).
- E2E API por gateway: login `200`, cliente `200`, crédito con evaluación de riesgo
  (`RETURNED_FOR_CORRECTION`, score 506, `risk_evaluation_id=94`); dos envíos con la misma
  `Idempotency-Key` devolvieron el mismo `id`.
- k6: humo 88/88 checks, carga 4011/4011, escritura 253/253, estrés 12033/12033; 0 % de
  errores y p95 entre 20 y 66 ms.
- Métricas tras la carga: `credits_requests_total=129` y `risk_evaluations_total=129`
  (56 `MANUAL_REVIEW`, 73 `RETURN_FOR_CORRECTION`).

Nuevos riesgos conocidos (no bloquean una beta local, sí un GA):

1. **`503` transitorio en la primera creación de crédito tras un reinicio.** El primer
   request puede exceder el presupuesto del gateway mientras el backend completa la
   operación; el crédito se crea igualmente y un reintento con la misma `Idempotency-Key`
   devuelve el mismo `id`. Mitigación aplicada: `response-timeout` del gateway ampliado a
   `15s`, pruebas de regresión del contrato `503` del fallback y del reintento idempotente.
   Para GA: precalentar el servicio tras el despliegue y reintentar en el cliente.
   2026-12-08: `start-stack.sh` precalienta las rutas del gateway y, con datos demo, hace
   lecturas autenticadas con `auditor`. No crea solicitudes, así que el camino de creación
   puede seguir frío en el primer intento.
2. **Reintento durante evaluación en curso.** Si dos requests con la misma clave llegan casi
   a la vez, el segundo puede devolver el estado intermedio `PENDING_RISK` antes de que
   termine la evaluación. La fila final queda consistente; conviene esperar/consultar por
   `id` o serializar por clave. Mitigación estructural: índice único de `idempotency_key` y
   mapeo `409` de la violación, cubiertos por pruebas de regresión.
3. **Changeset demo `103-demo-office-ids` fija `office_id=1`.** En bases donde la oficina
   `CENTRAL` no tiene `id=1`, los usuarios demo quedan sin oficina y reciben `403`. Debe
   resolverse por `office_code` en un changeset nuevo (no editar el aplicado).
4. **Puertos de bases no atados a `127.0.0.1`.** ✅ Resuelto el 2026-12-08: `5433`–`5439`
   se publican solo en `127.0.0.1`. En producción deben quedar en la red interna, sin
   publicar.

## Estado financiero actual

El backend y la consola ya resuelven:

- Tasa anual por nivel de riesgo en la política activa: `LOW`, `MEDIUM`, `HIGH`.
- Método por defecto en la política y override por solicitud: `FRENCH`, `GERMAN`, `AMERICAN`.
- Cronograma persistido por solicitud, con cuota, fecha, saldo inicial, capital, interés,
  total y saldo final.
- Totales de interés y pagadero, primera y última fecha de pago.
- Previsualización al crear la solicitud y recálculo congelado al aprobar.
- Rechazo de tasa enviada por el cliente: la tasa solo se toma de la política.
- Selector de método al crear, detalle con condiciones, totales y tabla de cuotas.
- PDF con el plan de pagos y leyenda de previsualización o plan congelado.
- Cobertura unitaria de los tres métodos y E2E live de creación y aprobación.

Todavía falta para cerrar el producto financiero:

- Backfill de cronogramas para solicitudes creadas antes de este corte.
- Definición de días festivos, fecha de desembolso y mora.
- Evidencias E2E versionadas con HTML, capturas y video.

## Deuda técnica priorizada

### Ahora

1. **Rol inexistente `GERENTE_SUSCURSAL`.** ✅ Resuelto: el rol ya no aparece en el código.

2. **Contrato de error inestable.** ✅ Resuelto parcialmente (2026-12-08).
   - Cada servicio tiene un manejador de último recurso: `500` con mensaje fijo y
     `correlationId`, sin stack trace. Los 4xx de Spring conservan su estado y las
     excepciones de seguridad siguen en Spring Security.
   - Pendiente: códigos de error por caso (`code`) en todos los servicios.

3. **Idempotencia de creación.** ✅ Resuelto.
   - `POST /api/credits` acepta `Idempotency-Key`; índice único y `409` si la clave
     pertenece a otro creador. El desembolso también es idempotente.

4. **Alcance de oficina en rechazo/desembolso.** ✅ Resuelto: rechazar y desembolsar
   validan el alcance por oficina (`validateOfficeScope`). Sigue abierta la decisión de
   negocio sobre restringir por creador.

5. **Backfill de planes financieros.**
   - Las solicitudes anteriores a este corte no tienen cronograma. La aprobación tiene un
     fallback que consulta la política actual, pero no congela un plan histórico.
   - Criterio: comando/migración idempotente, auditoría y prueba con datos previos.

6. **Cálculo financiero sin calendario bancario.**
   - Se suman meses calendario; no se ajustan fines de semana ni festivos.
   - Criterio: decisión de días hábiles, zona horaria y convención de fecha de pago.

7. **Tasa de usura y topes regulatorios.**
   - No se valida contra la tasa de usura vigente ni hay historial de tasas.
   - Criterio: fuente autorizada, vigencia, auditoría y bloqueo de políticas fuera de rango.

### Siguiente

8. **Endpoints de detalle usados por el frontend.**
   - Créditos ya usa `GET /api/credits/{id}`; políticas y empleados siguen resolviéndose
     desde el listado.
   - Criterio: dejar de descargar todos los registros para abrir un detalle.

9. **Timeouts y reintentos controlados.** ✅ Resuelto parcialmente.
    - Gateway con `connect-timeout`/`response-timeout` y circuit breakers por ruta.
    - Queda configurar presupuestos explícitos en todos los `RestClient` de servicios.

10. **OpenAPI y pruebas de contrato.**
    - Los DTO se comparten por HTTP sin contrato versionado.
    - Criterio: esquema publicado y validación en CI.

11. **Observabilidad mínima.** ✅ Métricas y alertas base.
    - `/actuator/prometheus` por servicio, métricas de negocio, Prometheus, Grafana y
      Alertmanager. Faltan trazas distribuidas.

12. **Automatización de calidad.**
    - CI base en `.github/workflows/ci.yml` (2026-12-08): pruebas por servicio con PostgreSQL
      y pruebas y build del frontend. Faltan Testcontainers, escaneo de dependencias, e2e
      con el stack levantado y evidencias versionadas.
    - Criterio: pipeline reproducible y artefactos por ejecución.

### Futuro

13. **Contabilidad y desembolso real.**
    - Asientos, caja, conciliación bancaria, comprobantes y reversos.
    - Requiere plan de cuentas, integración bancaria y control financiero.

14. **Cobranza y servicing.**
    - Registro de pagos, aplicación a capital/interés/mora, pagos parciales, prepago,
      refinanciación, castigo y acuerdos.
    - Requiere motor de mora, calendario, reglas contables y conciliación.

15. **Cargos adicionales.**
    - Seguros, comisiones, impuestos, gastos de estudio y subsidios.
    - Requiere decisión tributaria y de producto; impacta la fórmula y el PDF.

16. **Periodos de gracia y reestructuración.**
    - Gracia a capital/interés, cambios de plazo y novaciones.
    - Requiere versionado del plan y trazabilidad de cada cambio.

17. **Originación completa.**
    - KYC, listas restrictivas, consentimiento, documentos, firma electrónica, expediente.
    - Requiere proveedores, retención documental y cumplimiento normativo.

18. **Bureaus y modelos de riesgo.**
    - Consulta a centrales, score externo, versionado de modelo, equidad y explicabilidad.
    - Requiere contratos, datos personales y gobierno de modelos.

19. **Portal del cliente y notificaciones.**
    - Estado de cuenta, pagos, descargas, correo/SMS y preferencias.
    - Requiere autenticación de clientes, plantillas y canales.

20. **Cumplimiento y reportería.**
    - SARLAFT/AML, habeas data, reportes regulatorios, retención y auditoría inmutable.
    - Requiere asesoría legal y controles organizacionales.

21. **Seguridad de producción.**
    - MFA, refresh/revocación, rate limiting, cifrado de PII, rotación de secretos, WAF.
    - Requiere infraestructura y operación, no solo código.

## Lo que no se puede implementar de una vez

No es realista cerrar en un único cambio:

- Un libro contable o integración bancaria sin reglas contables y conciliación.
- Cobranza, mora y prepago sin decidir cómo se asignan los pagos y cómo se reversan.
- Impuestos, seguros y comisiones sin validación tributaria y contractual.
- KYC, bureaus, firma digital y reportes regulatorios sin proveedores y aprobación legal.
- Multi-sucursal con permisos finos sin un modelo de delegación y auditoría.
- Eventos/outbox/Kafka sin consumidores reales y acuerdos de consistencia.
- Un motor de reglas genérico si las reglas actuales siguen siendo configurables y acotadas.
- Multi-moneda, tasa variable o índice de referencia sin fuente oficial y reglas de negocio.

## Qué se puede hacer más fácil

- Eliminar el rol inválido y estandarizar errores.
- Añadir timeouts a los clientes HTTP.
- Configurar evidencias Playwright (`html`, `video`, `screenshot`) sin tocar la lógica.
- Añadir pruebas de contrato y datos semilla con Testcontainers.
- Incorporar un calendario de festivos como configuración, no como código disperso.

## Orden recomendado

1. Resolver rol inválido, errores, idempotencia y timeouts.
2. Definir calendario de pagos, mora y cargos antes de contabilidad.
3. Implementar pagos/cobranza con conciliación y auditoría.
4. Abordar originación, cumplimiento y seguridad de producción con proveedores y legales.

## Referencias

- [Roadmap](roadmap.md)
- [Arquitectura del sistema](architecture.md)
- [Arquitectura backend](backend-architecture.md)
- [Arquitectura frontend](frontend-architecture.md)
