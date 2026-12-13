# Propuesta: usuarios, perfiles, roles y accesos

Estado: propuesta pendiente de aprobación (2026-12-05). No hay nada implementado.

## Situación actual

- **Usuarios.** `auth-service` guarda `app_users` con estos campos: usuario, hash BCrypt, un rol, activo y oficina.
  - No hay API ni pantalla para administrarlos.
  - Hoy se crean con migraciones demo o con `scripts/create-user.sh`.
- **Empleados.** `employees-service` guarda personas: documento, nombre, rol, oficina y estado. El ADMINISTRADOR_RRHH los administra.
  - Un empleado no está vinculado a ningún usuario de acceso.
- **Roles.** Los 11 roles están fijos en el código:
  - en el enum `EmployeeRole`;
  - en el `SecurityConfig` de cada servicio, unas 40 reglas `hasAuthority`;
  - en `capabilities.ts` del frontend.
- **Reglas de negocio que nombran roles:**
  - la aprobación por monto y riesgo (`requiredRole`);
  - las reglas `REQUIRE_ROLE`;
  - el alcance nacional frente al de sucursal (`OfficeAccess`);
  - "solo GERENTE_RIESGO cambia políticas" (`AGENTS.md`).
- **Token.** El JWT lleva `role` y `officeCode` y dura 1 hora (`JWT_TTL`). Un cambio de rol o una desactivación no afecta un token ya emitido hasta que vence.

## Conceptos propuestos

| Concepto | Qué es | Quién lo define |
|----------|--------|-----------------|
| Acceso (permiso) | Capacidad atómica verificable en el backend, p. ej. `credits:approve` o `policies:write` | Código: un permiso nuevo requiere desarrollo, porque el backend debe aplicarlo |
| Perfil (rol) | Conjunto de accesos con nombre y alcance (nacional o de oficina) | Administración, desde la pantalla |
| Usuario | Cuenta de acceso vinculada a un empleado, con un perfil y una oficina | Administración, desde la pantalla |

Los 11 roles actuales pasan a ser perfiles de sistema: se mantienen y no se pueden borrar. Sus accesos son exactamente los de hoy.

## Alternativas

| | A. Administración de usuarios con roles fijos | B. Perfiles configurables con accesos (recomendada, en dos pasos) |
|--|--|--|
| Crear usuarios para empleados | Sí | Sí |
| Crear perfiles nuevos | No | Sí, combinando accesos existentes |
| Cambio en el backend | Solo auth y frontend | Los 8 servicios autorizan por acceso, no por rol |
| Riesgo | Bajo | Medio: toca la seguridad de todos los servicios; exige pruebas de autorización por endpoint |

**Recomendación:** hacer B en dos fases. Así se pueden crear usuarios pronto, sin esperar la migración de la seguridad.

### Fase 12 – Usuarios (auth, employees, frontend)

- Endpoints de auth para buscar, crear, editar, activar, desactivar y restablecer la contraseña.
  - La contraseña inicial es temporal y se exige cambiarla en el primer ingreso.
  - Nunca se envía por correo ni se registra en logs.
- Cada usuario se vincula a un empleado activo. auth valida el empleado y su oficina por HTTP con token interno, sin relaciones entre bases.
  - Al desactivar al empleado, se desactiva su usuario.
- Auditoría de cada cambio: quién, cuándo, valor anterior y nuevo, y motivo.
- **Revocación inmediata.** El JWT agrega `tokenVersion`. Al cambiar el rol o desactivar el usuario, la versión sube y el gateway rechaza los tokens anteriores.
  - Se necesita una consulta cacheada a auth.
  - La alternativa es bajar `JWT_TTL` a 15 minutos y aceptar ese retraso.
- Pantalla "Usuarios", con alta desde la ficha del empleado.
- Al cerrar esta fase, los perfiles siguen siendo los 11 roles fijos.

### Fase 13 – Perfiles y accesos

- auth guarda el catálogo de accesos (cargado por migración), los perfiles y los accesos de cada perfil. Es dueño de esas tablas.
- El JWT lleva `permissions` y `scope` (`NATIONAL` u `OFFICE`), además de `role`, que se conserva para las reglas de negocio.
- Cada `SecurityConfig` pasa de `hasAuthority("GERENTE_RIESGO")` a `hasAuthority("credits:approve")`, etc.
  - `OfficeAccess` usa `scope` en lugar de la lista de roles nacionales.
  - El frontend toma los accesos del token en lugar de `capabilities.ts`.
- **Accesos reservados.** No se pueden asignar a perfiles nuevos, para cumplir `AGENTS.md` y la separación de funciones:
  - `policies:write` queda solo en GERENTE_RIESGO;
  - la administración de usuarios y perfiles no se combina con aprobar ni desembolsar.
- Las reglas de aprobación y `REQUIRE_ROLE` siguen nombrando perfiles. Un perfil nuevo puede elegirse allí si tiene `credits:approve`.
- Pantalla "Perfiles y accesos": matriz de perfiles por accesos, con historial.
- **Pruebas:**
  - una prueba de autorización por endpoint y por acceso;
  - una regresión que confirme que los 11 perfiles de sistema conservan exactamente su comportamiento actual.

## Seguridad que se mantiene en ambas fases

- Identidad, perfil y oficina salen del token firmado, nunca del cuerpo de la petición.
- Nadie puede cambiarse a sí mismo el perfil, la oficina ni el estado.
- No se puede desactivar ni quitar el último usuario con GERENTE_RIESGO ni el último administrador de accesos.
- Contraseñas:
  - mínimo 12 caracteres;
  - BCrypt costo 12;
  - bloqueo temporal tras intentos fallidos (no existe hoy).

## Decisiones que necesito

1. **Alcance:** ¿B en dos fases (recomendado) o solo A?
2. **Quién administra.** Opciones:
   - un perfil nuevo ADMINISTRADOR_ACCESOS (recomendado, por separación de funciones);
   - ampliar ADMINISTRADOR_RRHH: RRHH crea empleados y además les da acceso.
3. **Revocación:** ¿`tokenVersion` con revocación inmediata (recomendado) o TTL de 15 minutos?
4. **Contraseña inicial:** ¿la escribe el administrador y se fuerza el cambio (recomendado), o se genera un enlace de un solo uso? Esto último requiere un servicio de correo, que no existe hoy.
