# Seguridad frontend

## Modelo de confianza

El navegador y el usuario no son confiables. El frontend:

- No decide permisos definitivos.
- No envía identidad, rol, score ni aprobación como datos confiables.
- No almacena secretos de backend.
- No usa el modo demo como sustituto de autenticación real.

La autorización efectiva vive en el gateway y en cada servicio. Los guards, la matriz de
capacidades y la ocultación de botones solo evitan errores de experiencia; no son controles
de seguridad.

## Sesión y token

- El token JWT se guarda en memoria y en `sessionStorage` para restaurar la sesión al recargar
  la pestaña.
- La sesión se elimina al cerrar sesión o cuando una petición autenticada recibe `401`; cerrar
  la pestaña también elimina el almacenamiento.
- No se incluye el token en URLs, logs, mensajes de error ni plantillas.
- `authInterceptor` añade `Authorization: Bearer` solo a URLs del gateway configurado.
- Un `401` con token activo limpia la sesión y redirige a `/login?expired=1`.
- El logout limpia el estado; no invalida el token en el servidor.
- No hay refresh token; al expirar el JWT, la siguiente petición autenticada cierra la sesión.

Ventajas:

- `sessionStorage` dura solo mientras permanece abierta la pestaña, pero el token sigue siendo
  accesible a JavaScript y un XSS activo puede leerlo.
- No hay CSRF basado en cookies porque la API usa Bearer.

Límites:

- Un XSS activo puede ejecutar acciones con la sesión abierta y leer la respuesta.
- No hay revocación, rotación ni cierre remoto.
- El token puede quedar en memoria del proceso hasta que se recolecte.

## Autorización

El backend vuelve a validar rol y reglas. El cliente no puede elevar privilegios cambiando
el signal de sesión: el JWT firmado es la fuente de verdad.

Controles de interfaz:

- Guards de ruta para sesión y capacidades.
- `canApprove`, `canReject`, `canDisburse`, `canRetryRisk`, `canManageCoDebtor`,
  `canReviewCreditCompliance` y `canWritePolicies`.
- Regla de oficina y override de `GERENTE_RIESGO`.
- Campos de solo lectura cuando el backend no soporta escritura.
- La navegación y las rutas de políticas se limitan a `GERENTE_RIESGO`, `ANALISTA_RIESGOS`
  y `AUDITOR`; el listado también restringe esos roles en `policies-service`.

Solo `GERENTE_RIESGO` puede crear, activar o editar políticas. El frontend oculta esas acciones
a los demás roles; `policies-service` vuelve a validarlas. La edición de la política activa se
aplica directamente a evaluaciones nuevas, sin alterar los snapshots de créditos existentes.
El endpoint de política activa permanece disponible para usuarios autenticados porque el motor
de riesgo lo consulta propagando el JWT de quien crea la solicitud.

## Datos financieros y de cumplimiento

- El frontend no calcula ni valida ratios: solo presenta los resultados del backend
  (`financialDecision`, `paymentToIncomeRatio`, `debtToIncomeRatio` y el snapshot de umbrales).
- Los diálogos de codeudor y cumplimiento no permiten modificar resultados calculados; solo
  capturan los datos que el backend evalúa.
- El consentimiento del codeudor es un campo obligatorio del formulario, no una casilla
  interpretable por el usuario: el backend lo persiste junto al codeudor.
- PEP o residencia fiscal no implican rechazo: activan revisión interna y bloquean la
  aprobación hasta el dictamen del oficial de cumplimiento.
- Cuando el rol no tiene permiso, la acción no se ejecuta y la pantalla explica quién puede
  realizarla; la autorización real vuelve a validarse en el backend.
- Los datos del codeudor son datos personales de un tercero: no se registran en logs del
  navegador ni se imprimen en el comprobante PDF.
- Un error de API se muestra como error; nunca se sustituye por una respuesta demo exitosa.

## XSS y contenido

- Angular escapa interpolaciones por defecto.
- No se usa `bypassSecurityTrust*` ni `innerHTML` con datos del backend en el código actual.
- Los mensajes de error se muestran como texto, no como HTML.
- Las descargas PDF se generan localmente; el nombre del archivo usa el ID numérico.
- El contenido del comprobante incluye datos de negocio, pero no tokens ni contraseñas.

Riesgos residuales:

- No hay Trusted Types ni sanitización explícita adicional.
- Un fallo futuro que introduzca HTML confiado podría saltarse el escape de Angular.
- La CSP reduce el impacto de scripts inyectados, pero no sustituye la validación.

## CSP y cabeceras

`server.mjs` genera un nonce de 16 bytes por respuesta y lo inyecta en `index.html` mediante
el placeholder `__CSP_NONCE__`. `index.html` lo propaga con `ngCspNonce`.

Directivas:

```text
default-src 'self'
script-src 'self' 'nonce-{nonce}'
style-src 'self' 'nonce-{nonce}'
img-src 'self' data:
font-src 'self'
connect-src 'self'
manifest-src 'self'
worker-src 'self'
object-src 'none'
base-uri 'self'
form-action 'self'
frame-ancestors 'none'
```

Cabeceras adicionales:

- `Cross-Origin-Opener-Policy: same-origin`
- `Cross-Origin-Resource-Policy: same-origin`
- `Permissions-Policy` sin cámara, micrófono, geolocalización ni pagos
- `Referrer-Policy: no-referrer`
- `X-Content-Type-Options: nosniff`
- `X-Frame-Options: DENY`

Consecuencias:

- No se permiten CDNs, fuentes externas ni APIs de otro origen.
- Cualquier recurso nuevo debe revisar `securityHeaders()`.
- `config.json` con `apiBaseUrl` externo será bloqueado por `connect-src`.
- El servidor de desarrollo no aplica CSP; validar con `start:prod` o Docker.

## Servidor Node

`server.mjs` implementa:

- Servido de estáticos con lista de MIME permitidos.
- Rechazo de rutas con `..`, `%00` o resolución fuera de `DIST_DIR`.
- `index.html` para rutas SPA sin extensión.
- `405` para métodos distintos de `GET`/`HEAD` fuera de `/api`.
- Proxy `/api` con timeout de 30 segundos.
- Eliminación de headers hop-by-hop y `content-length`/`content-encoding` del upstream.
- `no-store` para `index.html` y `config.json`.
- Cache inmutable para assets con hash.
- `502` con mensaje genérico si el gateway falla.

No implementa:

- TLS.
- Rate limiting.
- Autenticación de borde.
- Compresión.
- WAF.
- Registro de auditoría.
- Protección DDoS.
- Validación de `Origin` para el proxy.

En producción debe ir detrás de un proxy inverso endurecido que replique CSP y cabeceras.

## Secretos y credenciales

- `JWT_SECRET` pertenece al backend; nunca se incluye en el bundle.
- `SMOKE_DEMO_PASSWORD` vive en `.env.local` con permisos `600`.
- No se imprimen credenciales en scripts ni logs.
- El formulario de login no persiste la contraseña.
- No se deben usar datos reales en demo, pruebas o capturas.
- No se deben agregar tokens a reportes de error.

## Modo demo

El modo demo es una herramienta local y de demostración:

- No llama al backend.
- No usa el JWT real.
- Mantiene datos falsos en memoria.
- Marca los comprobantes como sin validez bancaria.
- Se puede ocultar con `demoAvailable: false`, pero eso no es un control de seguridad.

Un usuario puede activar el modo demo desde el login si está habilitado. No debe tratarse
como un entorno con datos sensibles.

## Dependencias y cadena de suministro

- `npm ci` usa el lockfile.
- `jspdf` se carga bajo demanda.
- Angular, Material, RxJS, Playwright, Vitest y Prettier están declarados en `package.json`
  y resueltos en `package-lock.json`.
- `npm audit` debe revisarse antes de desplegar.
- No ejecutar `npm audit fix --force` sin evaluar la degradación de Angular.
- No se ha configurado SRI porque todos los scripts se sirven localmente.

## Checklist de despliegue

- Servir únicamente por HTTPS.
- Replicar CSP y cabeceras en el proxy inverso.
- Definir `API_TARGET` interno y no exponer el gateway sin control.
- Mantener `demoAvailable` según el entorno.
- Añadir rate limiting en login y API.
- Configurar logs sin tokens ni contraseñas.
- Revisar `npm audit` y el lockfile.
- Probar rutas profundas, CSP, expiración de sesión y errores 401/403.
- No reutilizar `.env.local` ni credenciales demo.

## Riesgos conocidos

- Sin refresh/revocación de sesión.
- Sin rate limiting en el servidor incluido.
- Sin Trusted Types.
- Sin pruebas de seguridad automatizadas.
- Sin autenticación de borde.
- Sin cifrado en tránsito dentro del servidor Node.
- El modo demo sigue disponible si `demoAvailable` es verdadero.
- La CSP puede requerir ajustes si se añaden fuentes, CDNs o APIs externas.

## Referencias

- [Arquitectura frontend global](../../docs/frontend-architecture.md)
- [Desarrollo](development.md)
- [Pruebas](testing.md)
- [Seguridad backend](../../docs/backend-architecture.md)
