# Pruebas frontend

## Estrategia

| Nivel                 | Herramienta      | Objetivo                                               |
| --------------------- | ---------------- | ------------------------------------------------------ |
| Unitarias             | Vitest + jsdom   | Capacidades, sesión, interceptor, finanzas, demo y PDF |
| E2E demo              | Playwright       | Flujos completos sin backend, sobre el build con CSP   |
| E2E live              | Playwright + API | Los ocho roles contra el stack Docker y datos reales   |
| Verificación estática | build + Prettier | TypeScript, plantillas y formato                       |

No hay pruebas de contrato ni de accesibilidad automatizada. Las suites no deben
desactivarse ni debilitarse para lograr un build verde.

## Unitarias e integración

```bash
cd frontend
npm test -- --watch=false
```

Resultado verificado: **37 pruebas en 9 archivos**.

Cobertura actual:

- `capabilities.spec.ts`: aprobación por rol/oficina, override, reintento propio, políticas
  (escritura exclusiva de GERENTE_RIESGO), desembolso, capacidades genéricas, compuerta financiera, compuerta de
  cumplimiento, codeudor y dictamen.
- `auth-session.service.spec.ts`: login sin oficina y rechazo de rol desconocido.
- `auth.interceptor.spec.ts`: Bearer solo al gateway y limpieza de sesión en `401`.
- `login.spec.ts`: visibilidad de contraseña, estado accesible y conservación del valor.
- `demo-store.service.spec.ts`: evaluación, regla por oficina, override, umbrales, plan
  financiero, codeudor requerido/registrado/rechazado, consentimiento, PEP y dictamen de
  cumplimiento.
- `finance.spec.ts`: cálculo de los tres métodos, redondeo y fechas calendario.
- `format.spec.ts`: moneda, redondeo, fechas y paginación.
- `receipt.spec.ts`: contenido, condiciones, cronograma y aviso demo del comprobante.
- `app.spec.ts`: creación de la aplicación.

Para ejecutar un archivo individual (ruta relativa a `src/`):

```bash
npm test -- --watch=false --include='app/core/capabilities.spec.ts'
```

También se puede filtrar por nombre de suite o prueba con `--filter`, por ejemplo
`--filter='capabilities'`.

## E2E demo

```bash
npx playwright install chromium
npm run e2e
```

`npm run e2e`:

- Compila producción.
- Inicia `server.mjs` en `http://127.0.0.1:8088`.
- Reutiliza un servidor existente fuera de CI.
- Espera `/login`.
- Ejecuta `e2e/console.spec.ts`.
- Deja traza al fallar y captura de pantalla.
- Omite la suite live si no hay `SMOKE_DEMO_PASSWORD`.

Flujos cubiertos (9):

1. Login demo y listado sin errores CSP.
2. Edición en sitio de la política activa con `GERENTE_RIESGO`.
3. Acceso denegado de asesor a políticas.
4. Descarga de PDF de una solicitud aprobada con su plan de pagos.
5. Navegación móvil sin desbordamiento horizontal.
6. Creación de cliente y solicitud evaluada, con datos financieros, método y cronograma
   previsualizado.
7. Registro de codeudor cuando la capacidad de pago no alcanza.
8. Dictamen de cumplimiento de una solicitud con condición PEP.
9. Evaluación manual de riesgo.

Los tests escuchan errores de consola y `securitypolicyviolation`; cualquier error o
violación hace fallar el flujo.

### Puerto 8088 ocupado

`npm run e2e` reutiliza un servidor existente fuera de CI. Si otro proceso (por ejemplo el
contenedor Docker del frontend) ocupa el `8088`, Playwright ejecuta contra ese build y las
pruebas fallan con versiones desactualizadas. Para verificar el código local, levante el build
en otro puerto:

```bash
cd frontend
npm run build
PORT=8099 node server.mjs &
E2E_BASE_URL=http://127.0.0.1:8099 npm run e2e
```

## E2E live

Requisitos:

- Stack Docker levantado y saludable.
- `.env.local` con `SMOKE_DEMO_PASSWORD`.
- `frontend/node_modules` instalado.
- Chromium de Playwright instalado.
- Puerto frontend `8088` accesible.

Ejecución completa desde la raíz:

```bash
./scripts/e2e-all-users.sh
```

El script:

1. Levanta/verifica el stack con `scripts/start-stack.sh`.
2. Sincroniza la contraseña de las 8 cuentas con `scripts/set-demo-password.sh`.
3. Carga `.env.local` sin imprimir valores.
4. Ejecuta `e2e/live-users.spec.ts` con `E2E_BASE_URL` y `SMOKE_DEMO_PASSWORD`.

Ejecución manual:

```bash
cd frontend
set -a
source ../.env.local
set +a
E2E_BASE_URL=http://127.0.0.1:8088 npm run e2e:live
```

### Preparación de datos

La suite es serial y crea datos únicos con un `stamp`. Antes de los tests:

- Inicia sesión por API con `riesgo`, `asesor`, `analista` y `gerente`.
- Busca la oficina demo `CENTRAL`.
- Guarda la configuración de la política vigente actual.
- Actualiza esa misma política temporalmente mediante `PUT /api/policies/current`:

| Campo                       | Valor                                                                                      |
| --------------------------- | ------------------------------------------------------------------------------------------ |
| `minScore`                  | `0`                                                                                        |
| `maxAmountAutoApprove`      | `100`                                                                                      |
| `lowRiskMinScore`           | `80`                                                                                       |
| `mediumRiskMinScore`        | `60`                                                                                       |
| `defaultAmortizationMethod` | `FRENCH`                                                                                   |
| Tasas `LOW`/`MEDIUM`/`HIGH` | `10`/`20`/`30`                                                                             |
| Regla general               | Sin máximo, oficina ni riesgo específicos, `GERENTE_RIESGO`, prioridad 0                   |
| Regla 0–5000                | `CENTRAL`, oficina `MEDIUM`, cliente `HIGH`, `ANALISTA_RIESGOS`, sin alcance, prioridad 20 |
| Regla 5000.01–10000         | `CENTRAL`, oficina `MEDIUM`, cliente `HIGH`, `GERENTE_SUCURSAL`, con alcance, prioridad 10 |

- Crea un cliente `STANDARD` en `CENTRAL`.
- Crea ocho solicitudes y prepara estados previos por API.

Con esa configuración, las solicitudes de `1000` exigen `ANALISTA_RIESGOS` y las de `6000`
exigen `GERENTE_SUCURSAL` con alcance de oficina. El riesgo resulta `HIGH` y
`MANUAL_REVIEW`.

### Cobertura por usuario (8)

1. `GERENTE_RIESGO`: inicia sin oficina, confirma acceso a la edición de políticas y aprueba
   una solicitud con anulación auditada.
2. `ASESOR_COMERCIAL`: crea un cliente y una solicitud desde la consola; verifica por API.
3. `ANALISTA_RIESGOS`: registra una evaluación manual y aprueba su regla.
4. `GERENTE_SUCURSAL`: aprueba la solicitud de su regla.
5. `CAJERO`: desembolsa una solicitud previamente aprobada.
6. `ANALISTA_CREDITO`: rechaza una solicitud en revisión.
7. `SUBGERENTE_SUCURSAL`: desembolsa una solicitud previamente aprobada.
8. `DIRECTOR_SUCURSAL`: rechaza una solicitud en revisión.

Cada flujo valida UI, estado final y, cuando aplica, el resultado por API. La creación
selecciona `Alemán`, comprueba la tasa de riesgo `30%`, las 12 cuotas y el aviso de
previsualización; la aprobación valida que el plan quede congelado. También se comprueban
errores de consola y CSP.

### Datos y aislamiento

- La suite no elimina el cliente ni las solicitudes creadas.
- Al terminar, restaura la configuración original en el mismo registro de política. Se conserva
  el evento de auditoría de la edición temporal.
- No reinicia volúmenes ni bases.
- No se debe ejecutar contra producción.
- Los tests usan cuentas demo y `.env.local`; no usan datos reales.
- Si falla un paso de preparación, se detiene toda la suite serial.

## Diagnóstico

Artefactos:

```text
frontend/test-results/
```

Playwright guarda traza y captura al fallar. El reporter configurado es `list`; no se genera
un reporte HTML salvo que se añada ese reporter. Para reintentar un flujo:

```bash
cd frontend
npx playwright test e2e/live-users.spec.ts -g 'CAJERO'
```

Si Playwright indica que falta Chromium:

```bash
npx playwright install chromium
```

Si el puerto `8088` está ocupado, detener el contenedor frontend o usar
`E2E_BASE_URL` contra otra instancia. `E2E_BASE_URL` no inicia un servidor local.

## Limitaciones

- No hay pruebas de contrato ni contra todos los estados/roles posibles del backend.
- La suite live no elimina los datos temporales; deja la política E2E inactiva.
- No hay pruebas de carga, accesibilidad, Safari, Firefox ni WebKit.
- No hay integración CI documentada.
- `npm audit` reporta vulnerabilidades de desarrollo en Vite; no se fuerza una corrección
  que degrade Angular.

## Referencias

- [Desarrollo](development.md)
- [Seguridad](security.md)
- [README frontend](../README.md)
