# Capacidad de pago, codeudor y cumplimiento

Documenta la segunda fase del módulo de créditos: evaluación obligatoria de capacidad de pago,
codeudor, revisión de cumplimiento por condición PEP/fiscal y compuertas de aprobación.

## Qué evalúa el backend

El cálculo no vive en el navegador. `credits-service` lo ejecuta en
`CreditRequestService.evaluateFinancialCapacity()` con la información persistida en la
solicitud y el snapshot de umbrales que llega de `policies-service`:

| Dato                   | Origen                                      | Uso                                  |
| ---------------------- | ------------------------------------------- | ------------------------------------ |
| Cuota evaluada         | Plan de pagos (cuota máxima del cronograma) | Numerador de RCI y DTI               |
| Ingreso mensual        | Solicitante (+ codeudor si existe)          | Denominador de RCI y DTI             |
| Obligaciones mensuales | Solicitante (+ codeudor si existe)          | Sumando de DTI                       |
| Ingreso mínimo         | `policyMinimumMonthlyIncome`                | Exige codeudor por debajo del mínimo |
| RCI máximo             | `policyMaxPaymentToIncomeRatio`             | Rechaza o pide codeudor              |
| DTI máximo             | `policyMaxDebtToIncomeRatio`                | Rechaza o pide codeudor              |

Fórmulas (porcentajes con dos decimales, `HALF_UP`):

```text
RCI = cuota máxima / ingreso total × 100
DTI = (cuota máxima + obligaciones totales) / ingreso total × 100
```

Resultados posibles:

| Condición                                      | Decisión             | Estado                    |
| ---------------------------------------------- | -------------------- | ------------------------- |
| Capacidad suficiente, sin condición PEP/fiscal | `PASS`               | `UNDER_RISK_REVIEW`       |
| Capacidad suficiente, con condición PEP/fiscal | `PASS`               | `UNDER_COMPLIANCE_REVIEW` |
| Insuficiente sin codeudor                      | `CO_DEBTOR_REQUIRED` | `PENDING_CO_DEBTOR`       |
| Insuficiente con codeudor                      | `FAILED`             | `REJECTED`                |

El estado `REJECTED` por score de riesgo es anterior: si el riesgo rechaza, la capacidad ni se
evalúa.

## Compuertas de aprobación

- Aprobar exige `financialDecision === 'PASS'`.
- Si `complianceRequired` es verdadero, además exige `complianceStatus === 'APPROVED'`.
- Estar marcado como PEP o residente fiscal **no rechaza** la solicitud: activa la revisión del
  oficial de cumplimiento y bloquea la aprobación hasta el dictamen.
- El frontend replica estas condiciones en `capabilities.ts` (`canApprove`,
  `canManageCoDebtor`, `canReviewCreditCompliance`) para evitar pantallas inútiles; la decisión
  final siempre es del backend.

## Qué ve el usuario

- **Alta de solicitud**: ingreso mensual, otras obligaciones, referencia de soporte, marcas PEP
  y residencia fiscal del solicitante, y sección opcional de codeudor.
- **Detalle de solicitud**: panel “Capacidad de pago y cumplimiento” con dictamen, ingresos,
  obligaciones, soporte, cuota evaluada, RCI, DTI, umbrales aplicados, datos del codeudor y
  estado del dictamen de cumplimiento.
- **Diálogos**: `core/ui/co-debtor-dialog.ts` y `core/ui/compliance-review-dialog.ts`. Ambos usan
  Reactive Forms, no permiten editar resultados calculados y no convierten errores de API en
  respuestas demo.

Datos ausentes se muestran como “No registrado” o “No calculado”; un valor cero real se muestra
como cero. Los umbrales se presentan como “snapshot de la política” y no como valores legales
vigentes.

## API real frente a modo demo

| Aspecto               | API real                                             | Modo demo                                                      |
| --------------------- | ---------------------------------------------------- | -------------------------------------------------------------- |
| Evaluación financiera | `credits-service` con umbrales de `policies-service` | `DemoStore.applyFinancialEvaluation()` replica la misma lógica |
| Score de riesgo       | `risks-service` (`RiskScoreCalculator`)              | `DemoStore.evaluate()` con la misma fórmula y `demo-data.ts`   |
| Codeudor              | `POST /api/credits/{id}/co-debtor`                   | `DemoStore.addCoDebtor()`                                      |
| Cumplimiento          | `POST /api/credits/{id}/compliance-review`           | `DemoStore.reviewCompliance()`                                 |
| Errores               | HTTP 4xx/5xx visibles en la consola                  | Error local equivalente; nunca se simula éxito ante fallo      |
| Persistencia          | PostgreSQL por servicio                              | Solo memoria; se pierde al recargar                            |
| Soporte de ingresos   | Referencia de texto                                  | Referencia de texto                                            |

En demo el score **no** proviene del backend: se calcula en el frontend con
`demo-data.ts` (segmento base, penalizaciones por monto y plazo). Por eso el mismo crédito puede
diferir entre demo y stack real.

## Dónde ajustar el score y los umbrales

Sin tocar código:

| Objetivo                          | Dónde                                                                                                                           | Quién                         |
| --------------------------------- | ------------------------------------------------------------------------------------------------------------------------------- | ----------------------------- |
| Score de una solicitud concreta   | Evaluación manual en `/risks/new`                                                                                               | `ANALISTA_RIESGOS`            |
| Corte de score y autoaprobación   | Política activa: `minScore`, `maxAmountAutoApprove`                                                                             | `GERENTE_RIESGO` (aprobación) |
| Ingreso mínimo, RCI y DTI máximos | Política activa: `minimumMonthlyIncome`, `maxPaymentToIncomeRatio`, `maxDebtToIncomeRatio`, `requireCodebtorBelowMinimumIncome` | `GERENTE_RIESGO` (aprobación) |
| Comportamiento en demo            | `src/app/core/demo/demo-data.ts` y `demo-store.service.ts`                                                                      | Frontend                      |

Notas:

- El snapshot aplicado queda en cada solicitud, de modo que editar la política activa no
  reescribe decisiones ya tomadas.
- Solo `GERENTE_RIESGO` puede crear o cambiar políticas; las ediciones de la política activa
  se aplican directamente a evaluaciones nuevas.

## Comparación con prácticas del mercado

Análisis técnico de brecha (no asesoría legal). “Mercado” refiere practices habituales en
plataformas de originación de crédito y bureaus.

| Práctica habitual                                           | Estado actual                                                             | Brecha                                                                     | Riesgo                                                         |
| ----------------------------------------------------------- | ------------------------------------------------------------------------- | -------------------------------------------------------------------------- | -------------------------------------------------------------- |
| Obligaciones deduidas de central de riesgo/bureau           | Obligaciones autodeclaradas por el cliente                                | No hay integración con bureau ni reporte de obligaciones reales            | El DTI puede subestimarse y la capacidad parecer suficiente    |
| Estrés de tasa y escenarios (plazo, tasa, nivel de ingreso) | Un solo escenario con la tasa de la política                              | No hay recálculo de cuota con tasa estresada ni análisis de sensibilidad   | Aprobaciones sensibles a un cambio de tasa                     |
| Concentración de ingresos y fuentes secundarias             | Un único ingreso agregado del solicitante y codeudor                      | No se valida origen ni diversificación del ingreso                         | Ingresos informales o no verificables pueden sostener la cuota |
| Verificación de identidad del codeudor (KYC)                | Datos declarados y consentimiento marcado                                 | No hay validación de documento, ni biometría, ni verificación en central   | Codeudor no verificado puede inflar la capacidad               |
| Screening de PEP/UBO contra listas y sanciones              | Marca autodeclarada que activa revisión interna                           | No hay consulta de listas, screening periódico ni gestión de casos         | Riesgo de exposición elevada y de no detectar coincidencias    |
| Expediente documental con firma y trazabilidad              | Referencia de soporte en texto libre                                      | No hay carga de documentos, hash, firma digital ni biometría               | Soporte no verificable o no recuperable                        |
| Bitácora de auditoría inmutable de decisiones               | Snapshot de política y razón en la solicitud; auditoría solo de políticas | No hay bitácora de eventos por solicitud (quién consultó, editó o intentó) | Menor trazabilidad forense y de revisión del supervisor        |
| Gestión de excepciones con matriz y vencimiento             | Override de `GERENTE_RIESGO` con motivo en aprobaciones                   | Sin expediente de excepción, sin vencimiento, sin segundo aprobador        | Excepciones sin control posterior                              |
| Referencias de tablas regulatorias con fecha y fuente       | Umbral sin fuente ni fecha visible en la consola                          | No se muestra el sustento ni la fecha del mínimo de ingreso                | Riesgo de usar valores desactualizados sin visibilidad         |
| Información de costo al cliente (APR, total)                | Tasa anual, intereses y total pagadero                                    | No hay APR, costo total ni desglose de seguros/comisiones                  | Riesgo de información incompleta en la oferta                  |
| Notificación y timescales de decisión                       | No hay notificaciones ni SLA visibles                                     | El usuario no conoce plazos ni estado de la revisión                       | Solicitudes sin seguimiento                                    |

Prioridades sugeridas (fuera del alcance de esta fase):

1. Integración de bureau o central de riesgo para obligaciones verificadas.
2. Verificación de identidad del codeudor y expediente documental con hash.
3. Screening de listas PEP/UBO y sanciones con periodicidad y gestión de casos.
4. Bitácora de auditoría por solicitud con eventos y actor.
5. Referencia de origen y fecha de los umbrales aplicados en la consola.

## Límites conocidos

- El soporte de ingresos es una referencia de texto; la carga de documentos no está implementada.
- El detalle no muestra la referencia legal del umbral porque el contrato no la provee.
- No hay versionado visible de la política usada más allá del snapshot numérico.
- La suite live (`e2e/live-users.spec.ts`) requiere el stack Docker y `SMOKE_DEMO_PASSWORD`; no
  se ejecuta en este entorno.
