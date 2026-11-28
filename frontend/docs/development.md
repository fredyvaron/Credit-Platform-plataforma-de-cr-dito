# Desarrollo frontend

## Requisitos

- Node.js 22.22.3 o superior; probado con 22.23.4.
- npm 10.9.9 o compatible.
- Gateway en `http://localhost:8080` para datos reales.
- Docker solo si se usa el stack completo o la suite live.

Instalación reproducible desde `frontend/`:

```bash
npm ci
```

No se versiona `node_modules`. No se debe usar `npm audit fix --force`: puede degradar
Angular y sus dependencias.

## Comandos

```bash
cd frontend

npm start                 # ng serve en :4200 con proxy /api
npm run build             # build de producción
npm run start:prod        # build + server.mjs en :8088
npm test -- --watch=false # unitarias/integración
npm run e2e               # Playwright demo contra el build
npm run e2e:live          # Playwright contra el stack Docker
npm run format            # Prettier
npm run format:check      # verificación de formato
```

No hay script de lint dedicado. El build valida TypeScript y plantillas; Prettier cubre el
formato. No se debe afirmar que existe lint si no está configurado.

## Servidor de desarrollo

`npm start` levanta Angular en `http://localhost:4200`. `proxy.conf.json` reenvía `/api` a
`http://localhost:8080`, por lo que el navegador sigue usando un solo origen y no se necesita
CORS.

El servidor de desarrollo no aplica la CSP de producción. Si se modifica HTML, estilos o
scripts inline, la validación real debe hacerse con `npm run start:prod` o con Docker.

## Configuración runtime

`public/config.json` se copia al build y se sirve sin caché:

```json
{
  "apiBaseUrl": "/api",
  "demoAvailable": true
}
```

- `apiBaseUrl` debe ser una ruta relativa o una URL permitida por `connect-src`.
- `demoAvailable: false` oculta el login demo.
- Si el archivo falla, la app usa `/api`, informa el problema y conserva el modo demo.

Para cambiar el gateway sin recompilar, reemplace `config.json` en el contenedor o en el
directorio `DIST_DIR`. En Docker, `API_TARGET` controla el proxy del servidor Node, no la
URL del navegador.

## Backend local

Desde la raíz:

```bash
./scripts/create-local-env.sh
./scripts/start-stack.sh
```

El script crea `.env.local` con permisos `600`, levanta Docker Compose, espera healthchecks
y no imprime credenciales. Para ejecutar el frontend fuera de Docker con ese backend:

```bash
cd frontend
npm start
```

El frontend en `:4200` usa el proxy local hacia `:8080`.

### Cuentas demo

Usuarios: `riesgo`, `analista`, `asesor`, `cajero`, `analista_credito`, `subgerente`,
`gerente`, `director`. La contraseña común está en `.env.local` como
`SMOKE_DEMO_PASSWORD`; no debe copiarse a documentación, logs ni commits.

Si se modificó el hash de las cuentas:

```bash
./scripts/set-demo-password.sh
```

El script genera BCrypt con `htpasswd` y envía la contraseña por stdin.

## Docker

Desde la raíz, con el entorno local y el stack levantados:

```bash
./scripts/create-local-env.sh
./scripts/start-stack.sh
```

El frontend queda en `http://localhost:8088` y `API_TARGET` apunta a
`http://gateway-service:8080`. El contenedor:

- Compila con Node 22.
- Ejecuta como usuario `node`.
- Sirve estáticos y `server.mjs`.
- Tiene healthcheck.
- No publica la API directamente; todo entra por `/api`.

Para desarrollo, `npm start` es más rápido. Para validar CSP, proxy, rutas profundas y
assets, usar el contenedor o `npm run start:prod`.

## Estructura y convenciones

```text
src/app/core/        infraestructura transversal
src/app/features/    dominio y pantallas
src/app/layout/      shell autenticado
src/app/features/receipt/  PDF
e2e/                 Playwright
public/              config y assets estáticos
server.mjs           servidor de referencia
```

Convenciones:

- Componentes standalone; no crear `NgModule`.
- Signals para estado; evitar `BehaviorSubject` salvo interoperabilidad con RxJS.
- Servicios API por dominio, con rama demo explícita.
- No exponer tokens en plantillas, logs o URLs.
- Mantener la autorización de backend como fuente de verdad.
- Los formularios usan Reactive Forms y mensajes en español.
- Añadir pruebas para reglas de capacidades, sesión, demo y formato.

### Añadir una pantalla

1. Crear el componente lazy en `features/<dominio>`.
2. Añadir la ruta en `app.routes.ts` con guard si corresponde.
3. Crear o ampliar el adaptador `*-api.service.ts` con rama demo.
4. Añadir la capacidad a `capabilities.ts` solo si es una acción nueva.
5. Añadir el enlace al shell si debe ser navegable.
6. Cubrir la lógica con Vitest y, si es un flujo crítico, con Playwright.

## Formato y calidad

```bash
npm run format
npm run format:check
npm run build
npm test -- --watch=false
```

Antes de cerrar un cambio frontend se espera: build correcto, unitarias correctas y formato
correcto. Si se tocó CSP, proxy o rutas, ejecutar también E2E demo. Si se tocó integración
real, ejecutar E2E live.

## Problemas frecuentes

| Síntoma                                       | Revisión                                                   |
| --------------------------------------------- | ---------------------------------------------------------- |
| `npm start` responde 502 en `/api`            | Gateway no está en `localhost:8080` o falla el proxy       |
| El login real falla con 401                   | Usuario/contraseña locales o hash demo desactualizado      |
| El login real falla con 502                   | `auth-service` o base no disponible                        |
| `npm run e2e` dice que el puerto está ocupado | Liberar `8088` o detener el contenedor frontend            |
| E2E live se omite                             | Falta `SMOKE_DEMO_PASSWORD` en el entorno                  |
| CSP bloquea un recurso                        | Ajustar `securityHeaders()` y validar con el servidor real |
| Los cambios demo desaparecen                  | Es el comportamiento esperado: el store vive en memoria    |

## Seguridad de desarrollo

- No leer ni imprimir `.env.local`.
- No versionar secretos.
- No desactivar CSP para “hacer funcionar” un recurso.
- No añadir `eval`, scripts inline sin nonce ni CDNs sin revisar la política.
- No usar datos reales de clientes en el modo demo ni en pruebas.
- No ejecutar `docker compose down -v` sin autorización: borra la persistencia.
