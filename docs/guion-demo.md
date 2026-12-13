# Guion de demostración

Recorrido guiado de unos 20 minutos por la consola de créditos con el stack real (no el modo
demostración del navegador). Pensado para mostrar el producto a una entidad, a un equipo de
riesgo o a un público técnico.

## Antes de la demo

1. Levantar el stack con usuarios demo sobre bases locales:

   ```bash
   LIQUIBASE_CONTEXTS=demo ./scripts/start-stack.sh
   ```

   El script espera a los servicios y precalienta las rutas. Si `SMOKE_DEMO_PASSWORD` está en
   `.env.local`, también hace lecturas autenticadas con el usuario `auditor`.
2. Ejecutar `./scripts/smoke-test.sh` una vez: valida el flujo y deja datos de ejemplo.
3. Preparar en el navegador, con el usuario `asesor`, los clientes del cuadro siguiente.
4. Hacer una primera solicitud de prueba. El camino de creación no se precalienta; si el primer
   intento devuelve 503, reintentar: la `Idempotency-Key` evita duplicados.

Usuarios y contraseña: ver [usuarios-demo.md](usuarios-demo.md). La contraseña no se muestra en
pantalla ni se comparte.

### Documentos de ejemplo con el buró simulado

El simulador es determinista: el mismo documento da siempre el mismo score. Con los grupos de
riesgo por defecto (editables por GERENTE_RIESGO) estos documentos caen en:

| Documento | Score | Grupo | Qué muestra |
| --- | --- | --- | --- |
| 1000000003 | 963 | GR1 | Flujo estándar, riesgo bajo |
| 1000000004 | 772 | GR2 | Flujo estándar, riesgo bajo |
| 1000000000 | 684 | GR3 | Flujo estándar, riesgo medio |
| 1000000012 | 503 | GR4 | Revisión manual; con ingreso menor a 1 SMLV, devolución para corrección |
| 1000000001 | 155 | GR7 | Riesgo crítico, revisión manual |
| 1000000080 | 0 | GR0 | Sin historial crediticio |

Si se editan los grupos de riesgo antes de la demo, el grupo resultante cambia.

## Recorrido

1. **Asesor comercial (`asesor`).** Crear un cliente persona natural con fecha de nacimiento y
   una solicitud. Mostrar la previsualización del plan de pagos (francés, alemán o americano)
   y que la tasa sale de la política, no del formulario.
2. **Devolución para corrección.** Con el documento GR4 e ingreso bajo, la solicitud queda
   "Devuelta para corrección" con la regla incumplida. Corregir el ingreso y reenviar.
3. **Analista de riesgos (`analista`).** Abrir "Detalle de evaluación": score de buró con la
   insignia SIMULADO, grupo y reglas evaluadas. Registrar una evaluación manual: decisión y
   motivo obligatorio.
4. **Aprobación (`gerente` o `analista`).** Aprobar: se congela el plan de pagos. Mostrar
   "Reglas de aprobación y desembolso".
5. **Desembolso (`cajero`).** Desembolsar y descargar el PDF con el plan de pagos.
6. **Gerente de riesgo (`riesgo`).** Mostrar una política ya editada: reglas por etapa,
   versionado inmutable con historial, salarios mínimos y grupos de riesgo. Usar "Probar regla"
   en lugar de editar en vivo.
7. **Auditor (`auditor`).** Historiales de políticas e identidad, solo lectura.
8. **Permisos.** Mostrar que cada rol ve solo su menú y que el backend rechaza lo no
   autorizado: por ejemplo, el asesor no puede abrir Políticas, y Recursos Humanos no ve
   solicitudes ni clientes (los usuarios demo no incluyen RRHH; se crea con
   `scripts/create-user.sh`).

## Qué decir sobre lo que falta

Decirlo de forma explícita evita expectativas falsas:

- **El buró es simulado.** Las decisiones no reflejan el riesgo real de una persona.
- **Los rangos GR4–GR7 y el subsidio de transporte 2026** están pendientes de validación por
  el negocio.
- **No hay control de tasa de usura** ni historial de tasas regulatorias.
- **El producto termina en el desembolso:** no hay pagos, cobranza, mora ni estado de cuenta.
- **Es una consola interna:** no hay portal para el solicitante.
- **El despliegue es local:** no hay HTTPS, despliegue gestionado ni backups.

## Qué no hacer en vivo

- No editar políticas reales sin una prueba previa: crea una revisión nueva e inmutable.
- No borrar volúmenes de Docker para "limpiar" la demo.
- No mostrar `.env.local` ni tokens en pantalla.
