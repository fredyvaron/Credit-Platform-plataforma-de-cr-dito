# Guion de video (5 minutos) – Proyecto Final

> Versión ajustada. La anterior quedó en `guion-video-v1.md`.
> Presentación de apoyo (7 diapositivas, con notas del orador):
> https://claude.ai/artifact/KrbZaFjqzHEjE4yJUtizjn

## Qué cambió respecto a la versión anterior

1. **Recorre la rúbrica de forma explícita.** El evaluador califica por criterios; ahora cada
   criterio se nombra y se muestra en pantalla.
2. **Justifica las dos desviaciones** (JWT en vez de Basic Auth, PostgreSQL en vez de H2) antes
   de que el evaluador las note.
3. **Los errores se muestran en vivo**: 400 (validación), 401 (credenciales), 403 (rol sin
   permiso). Antes eran opcionales y cubren el criterio “flujos de excepción y códigos”.
4. **Ya no se muestra `evidencias/health-and-openapi.txt`**: en esa captura `auth-service`
   (8081) aparece caído y hay un error de Python. Se muestra `/actuator/health` en vivo.
5. **Corrección de cifra**: son **7 microservicios + API Gateway** (8 en total), no “8 + gateway”.
6. Se quitó el frontend para no exceder los 5 minutos (es apoyo, no parte de la rúbrica).

---

## Guion minuto a minuto

### 0:00 – 0:20 | Portada (diapositiva 1)
> “Hola, soy Fredy Alberto Varon Guzman. Presento **Credit Platform**, mi proyecto final del bootcamp de Backend
> con Java y Spring de Código Facilito. Elegí la opción de proyecto libre: una plataforma de
> microservicios que gestiona solicitudes de crédito de punta a punta.”

### 0:20 – 0:50 | Qué resuelve (diapositiva 2)
> “Una entidad necesita registrar clientes, evaluar el riesgo, aprobar según reglas y
> desembolsar, controlando quién puede hacer cada cosa. Por eso los roles se validan en el
> backend de cada servicio, no solo en el gateway.”

### 0:50 – 1:20 | Arquitectura (diapositiva 3)
> “Son siete microservicios de negocio detrás de un API Gateway. Cada uno tiene su propia base
> PostgreSQL y sus migraciones con Liquibase; Hibernate solo valida el esquema. Se comunican por
> REST, propagando el JWT y un correlation id para trazabilidad.”

### 1:20 – 1:50 | Criterios de evaluación (diapositiva 4)
Recorrer la tabla sin leer cada fila.
> “Así mapea el proyecto a la rúbrica: endpoints REST con DTOs, base de datos, pruebas,
> capas Controller–Service–Repository, seguridad, manejo de errores, OpenAPI y Actuator.”

### 1:50 – 2:20 | Decisiones técnicas (diapositiva 5)
> “La rúbrica pide Basic Auth y H2. Como es un proyecto de microservicios, usé **JWT con Spring
> Security**: la contraseña solo viaja en el login y cada servicio valida la firma y el rol del
> token. Y en lugar de H2 uso **PostgreSQL real**, una base por servicio, que es uno de los
> puntos extra, igual que la validación de inputs.”

### 2:20 | Transición (diapositiva 6)
> “Ahora lo muestro funcionando.” → cambiar al navegador.

### 2:20 – 2:50 | Login y 401 — Swagger Auth (`:8081`)
1. `POST /api/auth/login` con usuario `asesor` → **200** y token.
   > “El login devuelve un JWT firmado con el rol del usuario.”
2. Repetir con contraseña errada → **401**.
   > “Credenciales inválidas devuelven 401, sin detalles que ayuden a un atacante.”

> Tapar o recortar la contraseña en la edición. No mostrar `.env.local`.

### 2:50 – 3:30 | Validación y CRUD — Swagger Clients (`:8082`)
1. **Authorize** → pegar el token del asesor.
2. `POST /api/clients` con `fullName` vacío y `email` inválido → **400** con el detalle.
   > “Las entradas se validan con Jakarta Validation y el manejador global responde 400.”
3. `POST /api/clients` válido (nuevo `documentNumber`) → **201**.
4. `GET /api/clients` → **200** y aparece el cliente.
   > “Swagger documenta cada endpoint con su esquema y ejemplos de request.”

Cuerpo válido de ejemplo (cambiar `documentNumber` cada vez que grabes):
```json
{ "documentNumber": "900000123", "fullName": "Ana Perez", "email": "ana.perez@example.com",
  "phone": "+573001234567", "officeId": 1, "birthDate": "1990-05-10", "clientType": "PERSONA_NATURAL" }
```
> Verificar antes de grabar que `officeId: 1` existe en tu base local.

### 3:30 – 3:50 | Autorización en backend — Swagger Policies (`:8084`)
1. Authorize con el token del **asesor**.
2. `PUT /api/policies/current` → **403**.
   > “Solo el gerente de riesgo puede cambiar políticas. Aunque alguien salte el gateway, el
   > servicio rechaza la operación por rol.”

### 3:50 – 4:15 | Flujo completo (terminal)
```bash
set -a && source .env.local && set +a
./scripts/smoke-test.sh
```
> “Esta prueba de humo recorre el flujo real: login, oficina, política, cliente, crédito,
> evaluación de riesgo, aprobación con el rol exigido y desembolso.”

Si tarda mucho en vivo, ejecutarlo antes y mostrar `evidencias/smoke-test.txt` (7/7 pasos,
`EXIT:0`).

### 4:15 – 4:30 | Monitoreo y pruebas
1. Navegador: `http://localhost:8080/actuator/health` → `"status":"UP"`.
   > “Todos los servicios exponen Actuator: health, info y métricas para Prometheus.”
2. IDE: mostrar `src/test` de un servicio (por ejemplo `clients-service`) y la salida de
   `mvn test` que ejecutaste antes de grabar.
   > “Cada servicio tiene pruebas de servicio, de autorización por endpoint y de persistencia
   > contra PostgreSQL.”

### 4:30 – 5:00 | Cierre (diapositiva 7)
> “En resumen, Credit Platform cumple los criterios del proyecto: APIs REST, seguridad con roles
> validados en el backend, PostgreSQL con Liquibase, validación, manejo de errores,
> documentación OpenAPI, monitoreo con Actuator y pruebas. El código y la documentación están en
> el repositorio. Muchas gracias.”

---

## Checklist antes de grabar
- [ ] Stack arriba y **auth-service (8081) respondiendo** (`curl -s localhost:8081/actuator/health`).
- [ ] Contraseña demo sincronizada (`./scripts/set-demo-password.sh`).
- [ ] Pestañas abiertas: presentación, Swagger 8081, 8082, 8084, `localhost:8080/actuator/health`.
- [ ] `mvn -f clients-service/pom.xml test` ejecutado y salida en una terminal visible.
- [ ] Smoke test probado una vez (deja datos y calienta rutas; si da 503 al primer intento, reintentar).
- [ ] Nombre y enlaces reales en las diapositivas 1 y 7.
- [ ] Notificaciones apagadas, micrófono probado. Ensayar con cronómetro: 4:40–5:00.

## URLs
- Swagger Auth: `http://localhost:8081/swagger-ui/index.html`
- Swagger Clients: `http://localhost:8082/swagger-ui/index.html`
- Swagger Policies: `http://localhost:8084/swagger-ui/index.html`
- Health (gateway): `http://localhost:8080/actuator/health`
