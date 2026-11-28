# Deuda técnica y alcance del sistema de crédito

Fecha de corte: 2026-10-25.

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

1. **Rol inexistente `GERENTE_SUSCURSAL`.**
   - Archivo: `credits-service/src/main/java/com/fredy/credits_service/config/SecurityConfig.java`.
   - Impacto: autorización confusa y divergencia con los roles reales.
   - Criterio: eliminarlo y mantener pruebas de rechazo y desembolso.

2. **Contrato de error inestable.**
   - Hoy conviven mapas ad hoc, `500` por excepciones no controladas y mensajes variables.
   - Criterio: formato único, códigos por caso, `404` real y pruebas de controlador.

3. **Idempotencia de creación.**
   - Dos envíos iguales pueden crear dos solicitudes.
   - Criterio: `Idempotency-Key` o clave única de negocio con respuesta persistida.

4. **Alcance de oficina y propiedad en rechazo/desembolso.**
   - Aprobar valida la regla; rechazar y desembolsar validan rol y estado, no oficina ni
     creador.
   - Criterio: decisión de negocio, validación backend y pruebas por rol.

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

9. **Timeouts y reintentos controlados.**
    - Los `RestClient` no tienen presupuesto de tiempo ni circuit breaker.
    - Criterio: fallo acotado, `502/503` y pruebas de dependencia lenta.

10. **OpenAPI y pruebas de contrato.**
    - Los DTO se comparten por HTTP sin contrato versionado.
    - Criterio: esquema publicado y validación en CI.

11. **Observabilidad mínima.**
    - Hay correlation-id, pero faltan métricas, trazas y alertas.
    - Criterio: seguir una solicitud completa y alertar fallos de evaluación/aprobación.

12. **Automatización de calidad.**
    - Faltan CI, Testcontainers, escaneo de dependencias y evidencias E2E versionadas.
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
