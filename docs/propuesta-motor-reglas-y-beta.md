# Propuesta: motor de reglas editable, etapas, oficina del cliente y estado para beta

Fecha: 2026-12-05. Es un análisis y una propuesta: no hay nada implementado. Cada fase requiere aprobación (`AGENTS.md`).

## 1. Quitar el puntaje interno

**Hoy:**
- `RiskScoreCalculator` (risks) calcula un puntaje de 0 a 100 con segmento, monto y plazo. Ese puntaje decide tres cosas:
  - el resultado: aprobación, revisión manual o rechazo, según `minScore` de la política;
  - el nivel de riesgo (LOW, MEDIUM o HIGH), según `lowRiskMinScore` y `mediumRiskMinScore`;
  - indirectamente, la tasa de interés y el rol aprobador (`clientRiskLevel` en las reglas de aprobación).
- El score de buró (0 a 999) y el grupo GR0–GR7 hoy solo alimentan las reglas de devolución.

**Propuesta:** la decisión sale solo del score de buró y del grupo de riesgo.
- **Grupos de riesgo:** `risk_groups` gana dos columnas, con un changeset nuevo:
  - `risk_level`: LOW, MEDIUM o HIGH. Mantiene las tasas y las reglas de aprobación actuales.
  - `decision`: aprobación por flujo normal, revisión manual o rechazo.
- **Evaluación:** risks deja de usar `RiskScoreCalculator`. El resultado y el nivel salen del grupo vigente.
- **Política:** los campos `minScore`, `lowRiskMinScore` y `mediumRiskMinScore` dejan de usarse. No se borran columnas, porque sería una migración destructiva; se ocultan en la interfaz y se marcan como obsoletos.
- **Interfaz:**
  - Desaparece "puntaje interno".
  - Se muestran el score de buró, el grupo y la fuente: "Buró simulado".
  - El simulador es propio: no son datos de TransUnion. Se puede describir como "formato tipo TransUnion", pero no presentarlo como TransUnion.
- **Historial:** las evaluaciones pasadas conservan su puntaje para auditoría.

**Decisión pendiente:** qué grupo lleva a qué resultado. Sugerencia:

| Grupo | Nivel | Decisión |
|-------|-------|----------|
| GR1, GR2 | LOW | Flujo normal |
| GR3 | MEDIUM | Flujo normal |
| GR4, GR5 | HIGH | Revisión manual |
| GR6, GR7 | HIGH | Rechazo o revisión manual (definir) |
| GR0 (sin historial) | HIGH | Revisión manual |

## 2. Reglas y variables editables, y de dónde sale cada variable

### 2.1 Lo que pediste
- Un panel para crear, editar y eliminar variables.
- Que cada variable diga de dónde sale su valor: una consulta SQL que el sistema ejecute, o una clase de Spring Boot.

### 2.2 SQL escrito desde la interfaz: no recomendado

Ejecutar SQL definido en pantalla trae estos problemas:
- **Rompe las reglas del proyecto:** cada servicio es dueño de su base, y las consultas entre bases están prohibidas. Las variables viven en datos de clients, credits y risks, en bases distintas.
- **Seguridad:** quien edite una variable podría leer cualquier dato (cédulas, ingresos, otros clientes) o degradar la base. Ni siquiera un usuario de solo lectura evita la fuga de información.
- **Auditoría:** el resultado de una regla dependería de datos que cambian. Hoy la evaluación guarda una copia fija; con SQL libre no se puede reconstruir por qué se decidió algo.
- **Operación:** consultas lentas o con errores bloquearían la evaluación en línea.

### 2.3 Alternativa recomendada: catálogo de variables con tres tipos de fuente

| Tipo de fuente | Quién la crea | Ejemplo | Cómo se obtiene el valor |
|----------------|---------------|---------|--------------------------|
| **Dato de la solicitud** | Desarrollo (lista cerrada) | Monto, plazo, ingreso, tipo de cliente, edad | Viene en la solicitud que credits envía a risks |
| **Proveedor** (clase Spring) | Desarrollo, con revisión y despliegue | Score de buró, grupo de riesgo, número de créditos activos del cliente | Un bean `VariableProvider` registrado. Si necesita datos de otro servicio, los pide por su API, nunca con SQL directo |
| **Derivada** (expresión) | Gerente de riesgo, desde el panel | `RATIO_DEUDA = (OBLIGACIONES + CUOTA) / INGRESO` | Expresión segura sobre otras variables. Sin acceso a base ni a clases |

**Panel de variables** (solo gerente de riesgo, con auditoría):
- **Crear:** código, nombre, tipo (número, texto o lista), fuente y, si es derivada, su expresión. La expresión se valida y se prueba con datos de ejemplo antes de guardar.
- **Editar:** crea una nueva versión de la política, igual que las reglas. Las evaluaciones antiguas conservan su copia.
- **Eliminar:** solo si ninguna regla vigente la usa. Si alguna versión pasada la usó, se desactiva en lugar de borrarse.
- **Proveedores:** se ven en el catálogo, pero agregar uno nuevo requiere desarrollo. Es el punto de control para cualquier acceso a datos.

**Motor de expresiones para las variables derivadas:**
- **CEL** (Common Expression Language, librería `dev.cel` de Google): no tiene efectos laterales ni acceso a clases, permite limitar el costo de evaluación y está pensado para reglas configurables por usuarios. Es la recomendación.
- **SpEL con `SimpleEvaluationContext`:** ya viene en Spring, pero es más fácil configurarlo mal y abrir acceso a clases.

Si de verdad se necesita una consulta, la debe escribir desarrollo dentro del servicio dueño de los datos, como un proveedor más: versionada, con parámetros enlazados, con usuario de solo lectura y con tiempo límite. Nunca debe definirse desde la interfaz.

### 2.4 Reglas más expresivas
- **Hoy:** cada regla es un conjunto de condiciones unidas por Y, y su única acción es devolver para corrección.
- **Propuesta:**
  - grupos de condiciones con O dentro de cada regla;
  - operadores "entre" y "no está en";
  - comparar una variable contra otra, no solo contra un valor fijo o el salario mínimo;
  - acciones distintas según la etapa (sección 3);
  - un botón "probar regla" con datos de ejemplo antes de guardar.

### 2.5 Motores de políticas existentes

| Motor | Tipo | Ventajas | Desventajas para este proyecto |
|-------|------|----------|-------------------------------|
| **Motor propio actual** (+ CEL) | Embebido | Ya existe; editor propio en Angular; copia fija auditada; sin dependencias pesadas | Hay que construir cada capacidad nueva (O, tablas de decisión) |
| **Drools / Apache KIE** (10.2, abril 2026) | Open source (Apache) | Muy potente; DMN 1.5 con lenguaje FEEL; tablas de decisión estándar | Pesado; la versión 10.2 retiró los editores clásicos de BPMN y DMN, así que el editor web igual habría que construirlo o integrarlo aparte; curva de aprendizaje alta |
| **DMN de Operaton** (continuación de Camunda 7) | Open source | Motor DMN liviano y embebible, con starter de Spring Boot; tablas de decisión fáciles de auditar | Camunda 7 Community terminó en octubre de 2025, así que el proyecto depende de la comunidad de Operaton; también requiere un editor DMN |
| **Easy Rules** | Open source | Simple | En mantenimiento desde 2020, solo corrige errores: descartado |
| **FICO Blaze Advisor, Experian PowerCurve, Provenir, Taktile** | Comercial | Decisionamiento de crédito completo; editores para negocio; conectores con burós | Licencias costosas, implementación larga y dependencia del proveedor; tiene sentido cuando haya volumen y buró real |

**Recomendación:**
- **Para beta:** mantener el motor propio y agregarle CEL, condiciones con O y etapas. Es lo que menos cambia y conserva el editor y la auditoría que ya existen.
- **Más adelante:** si la política crece hacia tablas de decisión grandes, evaluar DMN (Operaton o KIE) como formato del motor, detrás de la misma interfaz de reglas.
- **Para producción con buró real:** evaluar un proveedor comercial, porque suele traer el conector al buró.

## 3. Políticas por etapa

**Etapas propuestas** (cada regla pertenece a una):

| Etapa | Cuándo se evalúa | Acciones posibles | Ejemplo |
|-------|------------------|-------------------|---------|
| **Análisis** | Al crear o reenviar la solicitud | Devolver para corrección, revisión manual | Edad mínima, ingreso bajo por grupo |
| **Aprobación** | Al aprobar | Bloquear, exigir un rol superior | Monto alto con grupo HIGH: exige gerente de riesgo |
| **Desembolso** | Al desembolsar | Bloquear con motivo | Cuenta no verificada, documentos faltantes |

- La matriz de aprobación actual (monto, nivel de riesgo y rol) pasa a la etapa de aprobación.
- Cada variable indica en qué etapas está disponible. Por ejemplo, "cuenta verificada" solo existe en desembolso.
- **Interfaz:**
  - el editor de reglas se organiza en pestañas: Análisis, Aprobación y Desembolso;
  - el detalle del crédito muestra qué reglas se evaluaron en cada etapa.
- **Implementación:**
  - credits consulta policies o risks en las acciones de aprobar y desembolsar;
  - el resultado se guarda con la misma copia fija que ya existe para el análisis.

## 4. Cambiar la oficina de un cliente

**Hoy:** no hay forma. La oficina se fija al crear el cliente y ni la API ni la interfaz permiten cambiarla.

**Propuesta:**
- **Endpoint:** `PATCH /api/clients/{id}/office` con la oficina nueva y un motivo obligatorio. Queda auditado en una tabla nueva `client_office_audit`.
- **Quién lo hace:** pendiente de decidir. Sugerencia: gerente de riesgo, o el gerente de la sucursal de origen.
- **Solicitudes existentes:** conservan su oficina original, porque es lo que se usó para aprobar y auditar. Las solicitudes nuevas usan la oficina nueva.
  - Alternativa: mover también las que estén abiertas (sin aprobar). Hay que decidirlo.
- **Defecto de alcance por oficina:** junto con esto se corrige el defecto que produjo el error en la solicitud #86. Un asesor solo podrá crear, reintentar o reenviar solicitudes de clientes de su oficina, y en la creación verá solo esos clientes.

## 5. ¿Está lista para beta?

**No todavía.** Bloqueantes:

1. **Pruebas sin ejecutar:** las suites de las fases 2 a 6 no se han corrido, incluidas las migraciones con PostgreSQL de pruebas, el smoke test y el e2e.
2. **Defecto de oficina:** un asesor puede crear una solicitud para un cliente de otra oficina y luego no puede verla (caso #86).
3. **Puntaje interno:** el modelo de decisión todavía usa el puntaje interno, que según tu decisión no debe contar (sección 1).
4. **Provisión de usuarios:** sin el contexto `demo` no se crea ningún usuario. Hace falta un procedimiento seguro para crear el primer administrador y los usuarios de la beta.
5. **Autenticación:** no hay refresh token, revocación de sesiones, MFA ni recuperación de contraseña (`docs/architecture.md`). Para una beta cerrada puede aceptarse con sesiones cortas, pero debe ser una decisión explícita.
6. **Datos de referencia:** el subsidio de transporte de 2026 no está confirmado, y las migraciones 012 a 014 cambiaron la política activa sin crear una versión nueva.

No bloqueantes, pero pendientes:
- Recursos Humanos ve el menú "Solicitudes".
- `spring.jpa.open-in-view` está activo por defecto.
- El modo demo no refleja las funciones nuevas.

## 6. Plan por fases

| Fase | Contenido | Prioridad |
|------|-----------|-----------|
| 7 | Alcance de oficina en crear, reintentar y reenviar; cambio de oficina del cliente con auditoría | Bloqueante beta |
| 8 | Quitar el puntaje interno: decisión y nivel por grupo de riesgo | Bloqueante beta |
| 9 | Ejecutar las suites, las migraciones con PostgreSQL de pruebas, el smoke y el e2e; provisión de usuarios beta | Bloqueante beta |
| 10 | Catálogo de variables editable (datos de la solicitud, proveedores, derivadas con CEL) y reglas con O | Mejora |
| 11 | Políticas por etapa (análisis, aprobación, desembolso) | Mejora |
| 12 | Evaluación de DMN o de un motor comercial cuando haya buró real | Futuro |

## 7. Decisiones que necesito

1. La tabla de grupo → nivel → decisión de la sección 1, en especial GR6, GR7 y GR0.
2. ¿Aceptas reemplazar el SQL desde la interfaz por proveedores en código más variables derivadas con CEL?
3. ¿Quién puede cambiar la oficina de un cliente, y las solicitudes abiertas se mueven o se quedan?
4. ¿Qué acciones quieres en las etapas de aprobación y desembolso: bloquear, exigir un rol superior u otra?
5. ¿Confirmas el orden de fases 7 → 8 → 9 antes de la beta, y 10 y 11 después?

## Fuentes consultadas

- Apache KIE (Drools) 10.2: [kie.apache.org blog](https://kie.apache.org/blog), [anuncio 10.2.0](https://kie.incubator.apache.org/blog/kie_10_2_0_release), [Drools en Wikipedia](https://en.wikipedia.org/wiki/Drools)
- Fin de Camunda 7 y Operaton: [docs.camunda.org](https://docs.camunda.org/manual/7.24/reference), [Operaton en GitHub](https://github.com/operaton/operaton), [comparativa de forks](https://wz-it.com/en/blog/camunda-7-end-of-life-operaton-cibseven-fluxnova-compared/)
- Easy Rules en mantenimiento: [SourceForge](https://sourceforge.net/projects/easy-rules.mirror/), [fork comunitario](https://awesome.ecosyste.ms/projects/github.com%2Fdvgaba%2Feasy-rules)
- Motores comerciales (fuentes de proveedor y agregadores, evidencia débil): [Experian PowerCurve](https://www.experian.com/business/products/powercurve), [Provenir vs FICO](https://www.rfp.wiki/vendors/provenir/fico), [Taktile vs FICO](https://www.rfp.wiki/vendors/taktile/fico), [PowerCurve vs Blaze Advisor](https://www.trustradius.com/compare-products/experian-powercurve-vs-fico-blaze-advisor)
