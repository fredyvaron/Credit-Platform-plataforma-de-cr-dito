# Plan de políticas de riesgo configurables

Estado a 2026-12-05. Cada fase requiere aprobación explícita (ver `AGENTS.md`).

## Estado por fase

| Fase | Contenido | Estado |
|------|-----------|--------|
| 0 | Endurecimiento: token interno entre servicios, alcance por oficina en créditos, analista tomado del JWT, `input_hash` en evaluaciones | Implementada y probada |
| 1 | Fecha de nacimiento del cliente, tabla de salarios mínimos, tabla de grupos de riesgo GR0–GR7, auditoría de datos de referencia | Implementada y probada |
| 2 | Puerto de buró con simulador determinista (`BUREAU_PROVIDER=simulated`, bloqueado en perfil prod) | Implementada; pruebas escritas, solo compiladas |
| 3 | Tipo de cliente (natural/jurídica), corrección de identidad por GERENTE_RIESGO con auditoría, variables y reglas de política, versionado inmutable | Implementada; pruebas escritas, solo compiladas |
| 4 | Evaluación de reglas en risks, detalle fijo de reglas incumplidas, estado `RETURNED_FOR_CORRECTION`, reenvío tras corrección; GR7 en la regla de ingreso bajo | Implementada; pruebas escritas, solo compiladas |
| 5 | Pantallas de frontend: detalle de evaluación, corrección y reenvío, editor de reglas, salarios y grupos de riesgo, corrección de identidad | Implementada; build y tipado OK, pruebas sin ejecutar |
| 6 | Endurecimiento para beta: SQL apagado, demo desactivable, contextos Liquibase, rótulo de puntaje interno | Implementada; probada en la Fase 9 |
| 7 | Alcance por oficina al crear, reintentar y reenviar; cambio de oficina del cliente (solo GERENTE_RIESGO) con auditoría | Implementada y probada |
| 8 | Sin puntaje interno: la decisión sale del grupo de riesgo del buró (nivel y decisión editables por grupo) | Implementada y probada |
| 9 | Suites completas, migraciones sobre PostgreSQL de prueba, script de alta de usuarios beta | Ejecutada; smoke y e2e pendientes (Docker apagado) |
| 10 | Catálogo editable de variables (fórmulas seguras), operadores BETWEEN y NOT_IN, grupos O, comparación entre variables, prueba de reglas | Implementada y probada |
| 11 | Reglas por etapa: análisis, aprobación (bloquear o exigir rol) y desembolso (bloquear), con historial por solicitud | Implementada y probada |

## Fase 4 – resumen técnico

- **policies**
  - Changeset `013-add-gr7-to-low-income-rule`: `GR_LOW_INCOME` pasa a `GR0,GR4,GR5,GR6,GR7`.
  - `GET /api/policies/active/rules` (solo servicio interno): devuelve las reglas con umbrales resueltos y los grupos de riesgo activos.
- **risks**
  - Changeset `004-policy-evaluation-details`: guarda política, revisión, score, grupo y edad en `risk_evaluations`, y crea `risk_evaluation_rule_results` como copia fija.
  - `RuleEvaluator`: las condiciones se combinan con AND; si falta un dato, la condición no se cumple.
  - `GET /api/risks/credit/{id}/evaluation` (solo servicio interno).
- **credits**
  - Changeset `008` (`db.changelog-risk-correction.yaml`): agrega `risk_attempt`, `risk_return_reason` y los datos de corrección.
  - Estado `RETURNED_FOR_CORRECTION`.
  - `POST /api/credits/{id}/resubmit-risk`: solo el ASESOR_COMERCIAL que creó la solicitud.
  - `GET /api/credits/{id}/risk-evaluation`: respeta el alcance por oficina.
- **frontend**
  - Etiqueta del nuevo estado.
  - Panel "Devuelta para corrección" en el detalle del crédito.

## Fase 5 – frontend

- **Detalle del crédito:**
  - Botón "Detalle de evaluación": muestra la copia fija de la evaluación, con grupo, puntaje interno, score de buró con la insignia SIMULADO y las reglas incumplidas.
  - Botón "Corregir y reenviar": solo para el asesor que creó la solicitud y cuando está devuelta. El motivo es obligatorio.
- **Clientes:**
  - Formulario "Corregir identidad" (gerente de riesgo) con su historial (gerente de riesgo y auditor).
  - En la lista, el botón "Revisar identidad pendiente" muestra las personas naturales sin fecha de nacimiento.
- **Políticas:**
  - `/policies/rules`: consulta y edición de reglas. Guardar crea una revisión nueva.
  - `/policies/reference`: salarios mínimos por año y grupos de riesgo, con historial.
- **Modo demo:** las funciones nuevas responden "no disponible en modo demostración".

## Ajustes a los riesgos revisados

1. **Personas jurídicas existentes:**
   - `GET /api/clients/identity/review-candidates` (gerente de riesgo y auditor) lista las personas naturales sin fecha de nacimiento.
   - La corrección es manual y auditada; no hay migración de datos.
2. **Instalación limpia:**
   - La primera política creada sin reglas recibe `DefaultPolicyRules`: `AGE_MIN_18` y `GR_LOW_INCOME` con GR0, GR4, GR5, GR6 y GR7.
   - El changeset `014-audit-rules-seeded-by-migration` registra el evento `RULES_SEEDED` sobre la versión que modificaron 012 y 013.
3. **Error 409 heredado:** si la evaluación existente tiene hash pero no tiene `policy_revision` (es anterior a la Fase 4), risks la devuelve tal cual en vez de responder 409.
   - Una evaluación sin hash, anterior a la Fase 0, sigue rechazándose, como se decidió en esa fase.

## Fase 6 – beta

| Variable | Valor local por defecto | Valor para beta |
|----------|-------------------------|-----------------|
| `JPA_SHOW_SQL` | `false` (antes estaba en `true`) | `false` |
| `DEMO_AVAILABLE` (frontend) | `true` | `false`: `config.json` devuelve `demoAvailable: false` |
| `LIQUIBASE_CONTEXTS` (auth y offices) | `demo` | `default`: no carga usuarios ni oficinas demo |
| `BUREAU_PROVIDER` (risks) | `simulated` | `simulated` mientras no exista un buró real |

- El arranque falla si se usa el simulador con el perfil `prod`/`production`.
- Las evaluaciones automáticas ya no tienen puntaje interno (Fase 8); se muestra el score de buró con la insignia SIMULADO.

## Fases 7 a 11 – resumen técnico

- **Variables (policies, changeset 016):** origen `REQUEST` (lo envía credits), `PROVIDER` (lo calcula risks: edad, grupo, score de buró) o `DERIVED` (fórmula). Solo se crean fórmulas desde la interfaz.
  - `ArithmeticExpression`: números, códigos de variable, + − × ÷, paréntesis, MIN y MAX; máximo 1000 caracteres, 100 nodos y profundidad 20. Se eligió un analizador propio en lugar de CEL para no agregar dependencias.
  - No se admiten consultas SQL definidas por el usuario.
  - Una variable que usa la política vigente no cambia su fórmula, no pierde etapas, no se desactiva y no se elimina (409).
  - Si una versión antigua la usó, "eliminar" la desactiva.
  - Endpoints `POST/PUT/DELETE /api/policies/variables[/{code}]` (GERENTE_RIESGO) y `GET /variables/{code}/audit`.
- **Reglas (policies, changeset 017):**
  - campos `stage`, `required_role`, `group_index` y `compare_variable_code`;
  - acciones por etapa:
    - análisis: `RETURN_FOR_CORRECTION`, `MANUAL_REVIEW`;
    - aprobación: `BLOCK`, `REQUIRE_ROLE`;
    - desembolso: `BLOCK`.
- **Grupos de riesgo (changeset 015):**
  - nivel y decisión por grupo: GR1 y GR2 bajo, GR3 medio, todos con flujo estándar; GR0 y GR4 a GR7 alto, con revisión manual;
  - el flujo estándar respeta el tope de aprobación automática.
- **risks:**
  - motor con grupos O, BETWEEN, NOT_IN, comparación entre variables y variables derivadas;
  - precedencia en análisis: corrección > grupo REJECT > regla de revisión manual > decisión del grupo;
  - `POST /api/risks/stage-evaluation` y `GET /api/risks/credit/{id}/stage-evaluations` (internos; changeset 006);
  - `POST /api/risks/rules/test` (gerente y analista de riesgos).
- **credits:**
  - aprobar evalúa la etapa APPROVAL:
    - `BLOCK` → 409;
    - `REQUIRE_ROLE` escala la aprobación a los roles indicados en lugar del rol de la regla de aprobación;
    - GERENTE_RIESGO puede anular la escalación, con motivo obligatorio y auditado.
  - desembolsar evalúa DISBURSEMENT: `BLOCK` → 409.
  - Los soportes de ingreso se cuentan con los documentos `INCOME_PROOF` cargados.
  - `GET /api/credits/{id}/stage-evaluations` respeta el alcance por oficina.
- **frontend:**
  - `/policies/variables`;
  - editor de reglas por etapa, con grupos O, operadores nuevos, comparación contra otra variable y "Probar regla";
  - botón "Reglas de aprobación y desembolso" en el detalle del crédito;
  - la evaluación muestra la acción de cada regla.

## Fase 9 – resultados

Comandos: `mvn -o clean test` en cada servicio y `npx ng test --watch=false` en el frontend. Las pruebas de persistencia usan las bases `_test` creadas con `scripts/create-test-databases.sh`.

| Componente | Pruebas | Resultado |
|------------|---------|-----------|
| policies | 59 | OK (incluye migraciones 015–017 sobre PostgreSQL) |
| risks | 47 | OK (incluye changeset 006) |
| credits | 96 | OK |
| clients | 29 | OK |
| auth / offices / employees / gateway | 6 / 16 / 11 / 6 | OK |
| frontend | 75 (16 archivos) | OK; `ng build` y `tsc` de specs OK |

- Dos pruebas de persistencia escritas en fases anteriores fallaban al ejecutarse por primera vez:
  - policies leía una colección lazy fuera de transacción;
  - credits aprobaba sin simular clients ni risks.

  Se corrigieron las pruebas; el código de producción no tenía el defecto.
- No se ejecutaron `smoke-test.sh` ni `e2e-all-users.sh`: Docker no estaba en ejecución.

## Temas abiertos

1. **Smoke y e2e.** Ejecutar con el stack levantado antes de abrir la beta.
2. **Evaluación manual.** ✅ Resuelto el 2026-12-08: el analista registra decisión y motivo obligatorio (10–500 caracteres), sin puntaje (changeset risks `007-manual-evaluation-reason`). Las evaluaciones antiguas conservan su puntaje y se muestran como "anterior".
3. **Menú Solicitudes.** ✅ Resuelto el 2026-12-08: `ADMINISTRADOR_RRHH` no lee solicitudes ni clientes (403 en el backend; menú y rutas ocultos) y entra a Empleados.
4. **Subsidio de transporte 2026 y rangos GR4–GR7.** El valor 2.000.000 debe confirmarse contra el decreto oficial, y los rangos GR4–GR7 los debe validar el área de riesgo: no salen de datos históricos.
5. **Cambio de contexto en una base existente.** Pasar a `LIQUIBASE_CONTEXTS=default` no borra los usuarios demo ya cargados; la beta debe usar bases nuevas.
6. **Buró real.** Falta integrar un proveedor real (adaptador de `BureauClient`).
7. **Modo demo.** El demo-store no simula devoluciones por reglas ni datos de referencia.

## Cómo levantar el proyecto completo

Requisitos: Docker Desktop en ejecución.

```bash
./scripts/start-stack.sh
```

El script:

- crea `.env.local` con `scripts/create-local-env.sh` si no existe;
- valida que `JWT_SECRET` e `INTERNAL_SERVICE_TOKEN` tengan al menos 32 caracteres;
- ejecuta `docker compose up --build -d`;
- espera a que respondan el frontend, el gateway y los servicios.

Al arrancar, cada servicio aplica sus migraciones Liquibase. Las nuevas (policies 010–017, risks 004–006, credits 008–009, clients 004–006) se aplican solas.

| Componente | URL |
|------------|-----|
| Frontend | http://localhost:8088 |
| Gateway | http://localhost:8080 |
| Servicios | puertos 8081–8087 |

- `BUREAU_PROVIDER` usa `simulated` por defecto; no hay que configurar nada.
- Para verificar, usar `scripts/smoke-test.sh` y `scripts/e2e-all-users.sh`.
- Para fijar una contraseña demo, usar `scripts/set-demo-password.sh`.
- No borres volúmenes de Docker para resolver errores de migración sin revisarlo antes.

Para una beta, sobre bases nuevas:

```bash
LIQUIBASE_CONTEXTS=default DEMO_AVAILABLE=false ./scripts/start-stack.sh
```

- Las variables de la terminal se respetan, porque `.env.local` solo define secretos.
- Con `default` no se crean usuarios demo. Cree cada usuario con `./scripts/create-user.sh <usuario> <ROL> [OFICINA]`. La contraseña se pide sin eco, tiene mínimo 12 caracteres y nunca se registra.
