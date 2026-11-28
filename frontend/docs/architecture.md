# Arquitectura de la consola

## Estilo

La aplicación es una SPA Angular 22 standalone con estas decisiones:

- Sin `NgModule`; cada componente declara sus imports.
- Change detection zoneless (`provideZonelessChangeDetection`).
- Estado local con `signal`, `computed` y `toSignal`.
- Rutas lazy con `loadComponent`.
- `HttpClient` con interceptor funcional.
- Material para layout, formularios, diálogos y feedback.
- Vitest/jsdom para unitarias y Playwright para E2E.

La aplicación no tiene SSR ni un store global de entidades. `DemoStore` es la única fuente
global y solo se usa en modo demostración.

## Arranque

```mermaid
sequenceDiagram
    participant Main as main.ts
    participant Config as AppConfigService
    participant Router as Router
    participant Shell as Shell
    participant API as Servicios API

    Main->>Config: provideAppInitializer(load)
    Config->>Config: fetch config.json
    Config-->>Main: apiBaseUrl + demoAvailable
    Main->>Router: bootstrap con rutas
    Router->>Shell: cargar layout autenticado
    Shell->>API: consultar dominio
    API-->>Shell: datos o error
```

`app.config.ts` registra:

1. Listeners globales de errores del navegador.
2. Detección de cambios zoneless.
3. `HttpClient` con `authInterceptor`.
4. Inicializador de `AppConfigService`.
5. Router con `withComponentInputBinding()`.

`config.json` se sirve desde `public/` y se consulta sin caché. Si falta o es inválido, se
usa `/api`, se muestra el error de carga y el modo demo continúa disponible.

## Capas

```text
main.ts
  app.config.ts
    core/
      models/          contratos TypeScript
      auth/            sesión, guards, interceptor
      config/          config runtime y URL de API
      demo/            datos y repositorio simulados
      ui/              diálogos reutilizables
      capabilities.ts  permisos y reglas contextuales
      api-error.ts     normalización de errores
      format.ts        moneda, fecha y utilidades de presentación
    layout/shell       navegación autenticada
    features/
      login
      credits
      clients
      risks
      policies
      employees
      forbidden
      receipt
```

Cada `features/<dominio>/<dominio>-api.service.ts` es un adaptador. No hay capa de
repositorio adicional ni mapeo de entidades: los DTO del backend se representan con
interfaces TypeScript.

## Navegación

- `/login` usa `guestGuard`.
- El layout padre usa `authGuard`.
- Crear crédito, crear riesgo y editar políticas usan guards de capacidad.
- Los detalles de crédito, cliente, política y empleado se cargan por ruta.
- `**` redirige a `/credits`.
- El shell usa un drawer Material que se cierra en móvil al navegar.

Los guards devuelven `UrlTree`; no hacen peticiones adicionales. La comprobación contextual
de aprobar, rechazar, desembolsar y reintentar se ejecuta en la pantalla con
`capabilities.ts`.

## Sesión

`AuthSession` es un servicio root con un signal privado y una vista de solo lectura:

```ts
interface Session {
  username: string;
  role: Role;
  officeCode: string | null;
  token: string | null;
  demo: boolean;
}
```

- Login real: `POST /api/auth/login`, valida token y rol, guarda en memoria.
- Login demo: crea una sesión con `token: null`, `officeCode: 'BOG-01'` y `demo: true`.
- Logout: limpia el signal.
- `requireSession()` falla si no hay sesión.

`authInterceptor` añade `Authorization` solo cuando `isGatewayRequest(url)` es verdadero.
Un `401` con token limpia la sesión y redirige a `/login?expired=1`.

No se usan cookies ni almacenamiento web. La recarga cierra la sesión.

## Adaptadores API

Patrón común:

```ts
list(): Observable<Credit[]> {
  if (this.session.isDemo()) {
    return demoResponse(() => this.demo.credits());
  }
  return this.http.get<Credit[]>(this.config.apiUrl('/credits'));
}
```

Consecuencias:

- El modo demo no toca la red.
- `demoResponse` convierte el resultado síncrono en Observable y los errores en
  `Observable.throwError`.
- Los componentes no conocen si el origen es HTTP o demo.
- No hay cancelación explícita adicional; `HttpClient` cancela al desuscribirse.
- No hay reintentos ni caché.

Los detalles se resuelven según el contrato disponible:

- `CreditsApi.get(id)` usa `GET /api/credits/{id}` y obtiene condiciones y cuotas.
- `PoliciesApi.get(id)` busca en `list()`.
- Empleados y clientes usan el listado para la vista de detalle.

## Estado y renderizado

Los componentes usan:

- Signals para estado de carga, error, filtros y datos.
- `computed` para derivar etiquetas, totales y acciones disponibles.
- `toSignal` en el shell para el breakpoint de Material CDK.
- Formularios reactivos con validadores síncronos.
- `MatSnackBar` para confirmaciones y `MatDialog` para acciones críticas.

No hay un store de entidades compartido. Al volver a una lista se consulta de nuevo el
dominio. Esto simplifica el código, pero no hay actualización optimista ni caché offline.

## Errores

`apiErrorMessage(error)` devuelve mensajes en español:

- `status: 0`: gateway no disponible.
- `401`: credenciales o sesión inválidas.
- `403`: sin permisos.
- `message`, `detail` o `error` del cuerpo si es texto.
- Estado HTTP como último recurso.
- `Error.message` para errores de demo o programación.

Los formularios muestran el error en pantalla; las operaciones de detalle usan snackbar o
diálogo. No se registran tokens ni contraseñas en consola.

## Modo demo

`DemoStore` contiene:

- Tres oficinas.
- Seis clientes.
- Cinco empleados.
- Dos políticas, una activa.
- Solicitudes y evaluaciones iniciales.

Operaciones disponibles: crear cliente, crear solicitud, reintentar riesgo, aprobar,
rechazar, desembolsar, registrar riesgo manual, registrar codeudor, emitir dictamen de
cumplimiento y guardar políticas. Los IDs se incrementan en memoria. El estado se pierde al
recargar.

El modo demo replica el cálculo de riesgo, la resolución de reglas y la evaluación de
capacidad de pago (RCI/DTI, codeudor y condición de cumplimiento), pero no sustituye las
pruebas del backend. La política activa se edita en sitio desde la API real; el modo demo
replica la restricción de escritura exclusiva para GERENTE_RIESGO.

Detalle de la fase de capacidad de pago en
[capacidad-pago.md](capacidad-pago.md).

## Diálogos

`core/ui/` contiene los diálogos reutilizables:

- `confirm-dialog.ts`: confirmación simple con acción irreversible opcional.
- `override-dialog.ts`: motivo obligatorio para anular la regla de aprobación.
- `co-debtor-dialog.ts`: datos del codeudor con consentimiento obligatorio.
- `compliance-review-dialog.ts`: decisión de cumplimiento y observaciones obligatorias al
  rechazar.

Todos usan Reactive Forms, devuelven datos tipados por `MatDialogRef` y no ejecutan llamadas
HTTP: el componente que los abre decide qué operación realizar y muestra el error si falla.

## Shell y presentación

- Toolbar con nombre de usuario, rol y oficina.
- Drawer con Solicitudes, Clientes, Riesgos, Políticas y Empleados.
- Modo móvil con cierre automático.
- Etiquetas de rol/estado centralizadas.
- Formato monetario y de fechas centralizado.
- Estados vacíos y de error visibles.
- Sin tema oscuro ni i18n.

## Comprobante PDF

`ReceiptService`:

1. Construye filas con estado, cliente, monto, plazo, oficina, riesgo y aprobación.
2. Importa `jspdf` dinámicamente para no cargarlo en el bundle inicial.
3. Añade una advertencia si la sesión es demo.
4. Descarga `comprobante-solicitud-{id}.pdf`.

El documento es informativo: no tiene firma digital, sello de tiempo ni validez bancaria.

## Límites de diseño

- Sin paginación; se descargan listados completos.
- Sin normalización de entidades ni caché.
- Sin cliente OpenAPI ni tipos generados.
- Sin refresh token ni restauración de sesión.
- Sin SSR/PWA.
- Sin pruebas de contrato con el backend.
- El servidor Node es una referencia y no reemplaza un proxy inverso productivo.

## Referencias

- [Arquitectura frontend global](../../docs/frontend-architecture.md)
- [Desarrollo](development.md)
- [Pruebas](testing.md)
- [Seguridad](security.md)
