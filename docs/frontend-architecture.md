# Arquitectura frontend

## Resumen

La consola es una SPA Angular 22 para operar clientes, solicitudes, riesgos, políticas y
empleados. Consume el gateway bajo `/api`, mantiene la sesión solo en memoria y ofrece un
modo demostración con datos simulados.

Decisiones principales:

- Componentes standalone, sin `NgModule`.
- Change detection zoneless y estado con signals.
- Rutas lazy por funcionalidad.
- Sesión y capacidades derivadas del rol.
- Interceptor que añade el JWT solo a peticiones del gateway.
- Adaptadores por dominio con dos implementaciones: HTTP real y `DemoStore`.
- Servidor Node de referencia con CSP por nonce y proxy `/api` del mismo origen.
- Cálculo financiero en centavos para previsualizar el cronograma y mostrar totales.
- Comprobante PDF generado en el navegador con jsPDF cargado bajo demanda, incluido el plan
  de pagos.

## Contexto

```mermaid
flowchart LR
    Browser["Navegador"] --> App["Angular SPA"]
    App -->|"fetch config.json"| Static["Estáticos"]
    App -->|"HTTP /api + JWT"| Node["server.mjs / proxy"]
    Node --> Gateway["gateway-service"]
    App --> Demo["DemoStore en memoria"]
    App --> PDF["jsPDF bajo demanda"]
```

En desarrollo, el proxy de Angular (`proxy.conf.json`) envía `/api` a
`http://localhost:8080`. En el contenedor, `server.mjs` hace el proxy a `API_TARGET`, que
por defecto es `http://gateway-service:8080`. En ambos casos el navegador ve un solo origen.

## Estructura

```text
frontend/
  public/config.json        configuración en runtime
  src/app/core/             modelos, sesión, permisos, API común, demo, UI y formato
  src/app/features/         pantallas y clientes HTTP por dominio
  src/app/layout/           shell autenticado, navegación y logout
  e2e/                      Playwright demo y live
  server.mjs                estáticos, CSP, proxy y compresión no aplicada
  Dockerfile                build y runtime Node 22 no root
  proxy.conf.json           proxy de ng serve
```

| Ruta                          | Responsabilidad                                                         |
| ----------------------------- | ----------------------------------------------------------------------- |
| `core/models`                 | Contratos TypeScript; no se generan desde OpenAPI                       |
| `core/auth`                   | Sesión, guards e interceptor                                            |
| `core/capabilities.ts`        | Matriz de permisos de interfaz y reglas contextuales                    |
| `core/config`                 | Carga de `config.json`, URL de API y detección de peticiones al gateway |
| `core/demo`                   | Datos, repositorio y respuestas simuladas                               |
| `core/finance.ts`             | Cálculo y contrato del cronograma en centavos                            |
| `core/format.ts`, `labels.ts` | Formato monetario/fechas y etiquetas de dominio                         |
| `features/*/*-api.service.ts` | Adaptador HTTP/demo por dominio                                         |
| `features/receipt`            | Construcción y descarga del comprobante PDF                             |
| `layout/shell`                | Menú responsive, rol y cierre de sesión                                 |

## Arranque

1. `main.ts` llama a `bootstrapApplication` con `appConfig`.
2. `provideAppInitializer` ejecuta `AppConfigService.load()` antes de activar la aplicación.
3. Se registran zoneless change detection, router con `withComponentInputBinding()` y el
   interceptor HTTP.
4. `App` monta `RouterOutlet`; las rutas cargan cada pantalla de forma diferida.

`config.json` se busca con `cache: 'no-store'`. Si falla o no contiene `apiBaseUrl`, se usa
`/api`, se informa el error y el modo demo sigue disponible.

## Rutas y navegación

| Ruta                                  | Acceso                       |
| ------------------------------------- | ---------------------------- |
| `/login`                              | Solo invitados               |
| `/credits`                            | Autenticado                  |
| `/credits/new`                        | `credits:create`             |
| `/credits/:id`                        | Autenticado                  |
| `/clients`, `/clients/:id`            | Autenticado                  |
| `/risks`                              | Autenticado                  |
| `/risks/new`                          | `risks:create`               |
| `/policies`                           | Autenticado                  |
| `/policies/:id`                       | Autenticado                  |
| `/policies/new`, `/policies/:id/edit` | `policies:write` y modo demo |
| `/employees`, `/employees/:id`        | Autenticado                  |
| `/forbidden`                          | Autenticado                  |
| `**`                                  | Redirección a `/credits`     |

`authGuard` exige sesión. `guestGuard` redirige al usuario autenticado. Los guards de
creación y políticas redirigen a `/forbidden`.

Los guards y la ocultación de botones son controles de experiencia. La autorización
definitiva se valida en el backend.

## Sesión y autenticación

`AuthSession` mantiene un `signal<Session | null>` con:

- `username`
- `role`
- `officeCode`, que puede ser `null`
- `token`, `null` en modo demo
- `demo`

Flujo real:

1. `POST /api/auth/login`.
2. Se valida que el rol pertenezca a `ROLES` y que exista token.
3. Se guarda la sesión en memoria.
4. `authInterceptor` añade `Authorization: Bearer` solo si la URL pertenece al gateway.
5. Un `401` con token limpia la sesión y navega a `/login?expired=1`.

No se usa `localStorage`, `sessionStorage` ni cookies. Recargar la página cierra la sesión.
No hay refresh ni renovación silenciosa.

## Matriz de capacidades

| Rol                   | Crear cliente | Crear crédito | Reintentar | Aprobar  | Rechazar | Desembolsar | Riesgo manual | Políticas |
| --------------------- | ------------- | ------------- | ---------- | -------- | -------- | ----------- | ------------- | --------- |
| `CAJERO`              | No            | No            | No         | No       | No       | Sí          | No            | No        |
| `ASESOR_COMERCIAL`    | Sí            | Sí            | Propio     | No       | No       | No          | No            | No        |
| `ANALISTA_CREDITO`    | No            | No            | No         | No       | Sí       | Sí          | No            | No        |
| `ANALISTA_RIESGOS`    | No            | No            | Sí         | Sí       | Sí       | No          | Sí            | No        |
| `SUBGERENTE_SUCURSAL` | No            | No            | No         | No       | Sí       | Sí          | No            | No        |
| `GERENTE_SUCURSAL`    | No            | No            | Sí         | Sí       | Sí       | Sí          | No            | No        |
| `DIRECTOR_SUCURSAL`   | No            | No            | No         | No       | Sí       | Sí          | No            | No        |
| `GERENTE_RIESGO`      | No            | No            | Sí         | Override | Sí       | No          | No            | Demo      |

Reglas contextuales:

- `canRetryRisk` exige estado `PENDING_RISK`; el asesor solo puede reintentar sus propias
  solicitudes.
- `canApprove` exige `UNDER_RISK_REVIEW`, rol aprobador y regla resuelta. Si la regla es de
  oficina, el `officeCode` de la sesión debe coincidir.
- `GERENTE_RIESGO` puede aprobar fuera de la regla; la UI exige un motivo.
- `canReject` bloquea solicitudes desembolsadas o ya rechazadas.
- `canDisburse` exige estado `APPROVED`.
- La edición de políticas solo está disponible en demo porque el backend no expone
  actualización de políticas.

## API y estado

No hay cliente generado ni store global de entidades. Cada dominio tiene un servicio
`*-api.service.ts` que:

- Devuelve `Observable`.
- Si `session.isDemo()` es verdadero, usa `demoResponse()` y `DemoStore`.
- En caso contrario, llama a `HttpClient` con `config.apiUrl(...)`.

Los componentes usan signals locales, `computed` y `toSignal` cuando consumen Observables.
Los errores se normalizan con `apiErrorMessage`, que entiende `message`, `detail` o `error`
del backend y distingue `401`, `403` y fallo de conexión.

No hay caché compartida ni normalización de entidades. Créditos usa
`GET /api/credits/{id}` para obtener el detalle con cuotas; políticas y empleados aún
resuelven el recurso desde el listado porque no ofrecen `GET /{id}`.

El cálculo financiero de la consola replica el backend en `core/finance.ts`: trabaja en
centavos, suma meses calendario y usa la misma convención de redondeo. Al crear se muestra
una previsualización; al aprobar, el plan persistido se marca como congelado.

## Modo demostración

El modo demo:

- Se elige desde el login entre los ocho roles.
- Usa `DemoStore` en memoria con oficinas, clientes, empleados, políticas, solicitudes y
  riesgos.
- No llama al backend.
- Pierde los cambios al recargar.
- Marca los comprobantes como documentos sin validez bancaria.
- Permite crear y editar políticas; contra la API real esa escritura no existe.

`demoAvailable: false` en `config.json` oculta el acceso demo sin eliminar el código. El
modo demo no se activa automáticamente cuando falla una llamada real.

## Seguridad del navegador

`server.mjs` genera un nonce por respuesta y lo inyecta en `index.html`, que contiene
`ngCspNonce="__CSP_NONCE__"`. La CSP resultante:

- `default-src 'self'`
- `script-src` y `style-src` con nonce
- `img-src 'self' data:`
- `connect-src 'self'`
- `object-src 'none'`, `frame-ancestors 'none'`, `base-uri 'self'`

Además envía `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`,
`Permissions-Policy`, COOP y CORP. El proxy tiene timeout de 30 segundos, filtra headers
hop-by-hop y sirve respuestas `no-store` para `index.html` y `config.json`.

El servidor no aplica compresión, TLS, rate limiting ni autenticación propia. En producción
debe ir detrás de un proxy inverso endurecido.

## Formato y accesibilidad

- Interfaz responsive con Material y breakpoint de `900px` para el drawer.
- Formularios reactivos con validaciones y mensajes en español.
- Etiquetas de rol y estado centralizadas.
- Montos y fechas centralizados en `format.ts`.
- Diálogos de confirmación y anulación con foco y acciones explícitas.
- La suite E2E comprueba navegación móvil, ausencia de desbordamiento, consola y CSP.

## Pruebas

- Unitarias/integración con Vitest y jsdom.
- E2E demo con Playwright contra el build real servido por `server.mjs`.
- E2E live contra el stack Docker con los ocho usuarios demo.

Detalle y comandos en [frontend/docs/testing.md](../frontend/docs/testing.md).

## Limitaciones

- No hay SSR, PWA, i18n ni tema oscuro.
- No hay estado compartido persistente ni recuperación de formularios.
- No hay cliente OpenAPI ni pruebas de contrato.
- La sesión se pierde al recargar.
- Algunos recursos se resuelven desde listados completos, sin paginación.
- El PDF es informativo, incluye el cronograma y no incorpora firma digital.
- El servidor Node es una referencia, no un componente listo para producción.

## Documentos relacionados

- [Arquitectura del sistema](architecture.md)
- [Arquitectura backend](backend-architecture.md)
- [Desarrollo frontend](../frontend/docs/development.md)
- [Pruebas frontend](../frontend/docs/testing.md)
- [Seguridad frontend](../frontend/docs/security.md)
