# Consola de créditos

Aplicación Angular para operar clientes, solicitudes de crédito, evaluaciones de
riesgo, políticas y empleados sobre los servicios existentes de la plataforma.

## Alcance

- Interfaz responsive para escritorio y móvil.
- Sesión JWT mantenida únicamente en memoria.
- Navegación y acciones visibles según rol; el backend conserva la autorización real.
- Modo demostración explícito, con datos simulados en memoria y sin llamadas al backend.
- Comprobante PDF generado en el navegador con jsPDF, cargado bajo demanda.
- Creación de solicitudes con método Francés, Alemán o Americano y previsualización del
  cronograma; el detalle muestra condiciones, totales y cuotas, y el PDF incluye el plan.

La política activa se puede editar en sitio por `GERENTE_RIESGO`; los cambios aplican a nuevas
evaluaciones y cada solicitud conserva su snapshot. Créditos usa `GET /api/credits/{id}` para el
detalle con cuotas; políticas y empleados se resuelven desde los listados porque esos servicios
no ofrecen `GET /{id}`.

## Documentación

- [Índice técnico del frontend](docs/README.md)
- [Arquitectura de la consola](docs/architecture.md)
- [Desarrollo](docs/development.md)
- [Pruebas](docs/testing.md)
- [Seguridad](docs/security.md)
- [Arquitectura frontend global](../docs/frontend-architecture.md)
- [Arquitectura del sistema](../docs/architecture.md)
- [Roadmap](../docs/roadmap.md)

## Requisitos

- Node.js 22.22.3 o superior. Probado con 22.23.4.
- npm 10.9.9 o compatible.
- Backend y gateway en ejecución solo para autenticación y datos reales.

Instalación reproducible:

```bash
npm ci
```

## Desarrollo

```bash
npm start
```

La aplicación queda en `http://localhost:4200`. El proxy de desarrollo envía `/api` a
`http://localhost:8080`, por lo que no se requiere CORS en el gateway.

El modo demostración no necesita backend. No se activa de forma automática cuando una
llamada falla; los errores de la API se muestran como tales.

## Build y servidor de producción de ejemplo

```bash
npm run start:prod
```

El comando compila y levanta `server.mjs` en `http://localhost:8088`. Variables:

| Variable     | Valor predeterminado          | Uso                         |
| ------------ | ----------------------------- | --------------------------- |
| `PORT`       | `8088`                        | Puerto HTTP                 |
| `API_TARGET` | `http://localhost:8080`       | Gateway destino para `/api` |
| `DIST_DIR`   | `dist/credit-console/browser` | Salida compilada            |

`server.mjs` sirve la SPA, aplica un nonce CSP nuevo por respuesta, sustituye el
placeholder `__CSP_NONCE__` y proxifica `/api` conservando el mismo origen. El build usa
`inlineCritical: false`; Angular propaga el nonce con `ngCspNonce`.

La política CSP permite únicamente recursos propios, datos en imágenes y conexiones al
mismo origen. Cualquier CDN, fuente externa o API en otro origen requiere revisar
`securityHeaders()` y `connect-src`. No use `ng serve` para validar CSP: el servidor de
desarrollo no aplica esta cabecera. En un despliegue real, el proxy inverso debe replicar
el nonce y la CSP, además de TLS, autenticación y controles de infraestructura.

### Imagen Docker

El `Dockerfile` compila la aplicación con Node.js 22 y sirve únicamente los archivos
estáticos y `server.mjs`, sin ejecutar como root. Desde la raíz del repositorio:

```bash
./scripts/start-stack.sh
```

El frontend queda en `http://localhost:8088` y `API_TARGET` apunta a `gateway-service`
dentro de la red de Compose. El contenedor incluye healthcheck y depende de que el gateway
esté saludable.

La configuración pública se encuentra en `public/config.json`:

```json
{
  "apiBaseUrl": "/api",
  "demoAvailable": true
}
```

`demoAvailable: false` oculta el acceso demo. Si `config.json` falla, la aplicación usa
`/api`, informa el problema y mantiene disponible el modo demo.

## Roles y permisos de interfaz

| Rol                   | Capacidades principales                                                                |
| --------------------- | -------------------------------------------------------------------------------------- |
| `CAJERO`              | Consulta y desembolso                                                                  |
| `ASESOR_COMERCIAL`    | Consulta, creación de clientes y solicitudes, reintento de riesgo propio               |
| `ANALISTA_CREDITO`    | Consulta, rechazo y desembolso                                                         |
| `ANALISTA_RIESGOS`    | Consulta, evaluación manual, aprobación, rechazo y reintento                           |
| `SUBGERENTE_SUCURSAL` | Consulta, rechazo y desembolso                                                         |
| `GERENTE_SUCURSAL`    | Consulta, aprobación, rechazo, desembolso y reintento                                  |
| `DIRECTOR_SUCURSAL`   | Consulta, rechazo y desembolso                                                         |
| `GERENTE_RIESGO`      | Consulta, aprobación con anulación auditada, rechazo, reintento y edición de políticas |

Estas reglas son controles de experiencia y prevención de errores. La autorización
efectiva, incluida la regla por monto, oficina y riesgo, se valida en el backend.

## Pruebas

Unitarias e integración de servicios Angular con Vitest:

```bash
npm test -- --watch=false
```

E2E con Playwright y Chromium:

```bash
npx playwright install chromium
npm run e2e
```

`npm run e2e` compila, inicia `server.mjs` y prueba el build real con CSP. Requiere el
puerto `8088` libre. Cubre login demo, listado, creación de cliente y solicitud, evaluación
manual, edición en sitio de la política activa, acceso denegado, descarga PDF, navegación
móvil, ausencia de desbordamiento y errores de consola/CSP. La suite real se omite si no se define
`SMOKE_DEMO_PASSWORD`.

Contra el stack Docker ya levantado:

```bash
cd ..
./scripts/set-demo-password.sh
set -a
source .env.local
set +a
cd frontend
E2E_BASE_URL=http://127.0.0.1:8088 npm run e2e:live
```

`e2e:live` usa Playwright contra el contenedor, sin iniciar otro servidor. La prueba guarda,
actualiza temporalmente y restaura la misma política activa; también crea datos únicos y
recorre los 8 usuarios con operaciones reales y verificación adicional por API. Ejecútela
solo en un entorno de pruebas, nunca contra producción. También se puede ejecutar todo desde la raíz con
`./scripts/e2e-all-users.sh`.

Resultados verificados en esta implementación:

- `npm run build`: correcto.
- `npm test -- --watch=false`: 26 pruebas en 9 archivos, todas correctas.
- `npm run e2e` con demo: 7 pruebas correctas y 8 reales omitidas sin contraseña.
- `e2e:live`: 8 usuarios correctos contra el stack Docker.
- `npm audit --omit=dev`: 0 vulnerabilidades.
- `npm audit`: reporta una vulnerabilidad alta y otra baja en Vite, dependencia de
  desarrollo de `@angular/build`; no se aplicó `npm audit fix --force` porque degrada
  Angular. Debe reevaluarse al publicar una versión corregida.

## Estructura

```text
src/app/core/        modelos, sesión, permisos, configuración, cálculo financiero, formato y demo
src/app/features/    pantallas y clientes HTTP por dominio
src/app/layout/      shell autenticado y navegación
e2e/                 pruebas Playwright
server.mjs           servidor de ejemplo con CSP y proxy
```

## Limitaciones

- No hay refresh token ni persistencia de sesión.
- El modo demo pierde los cambios al recargar.
- Las pruebas reales requieren `.env.local`, el stack Docker y las cuentas demo locales.
- El servidor incluido es una referencia de integración, no un reemplazo de un proxy
  inverso endurecido ni una declaración de preparación para producción.
