# Usuarios para iniciar sesión (entorno local)

Estos usuarios los crea Liquibase con el contexto `demo`, que es el valor por defecto de `./scripts/start-stack.sh`. No existen en una instalación con `LIQUIBASE_CONTEXTS=default`.

## Usuarios

| Usuario | Rol | Oficina | Para qué sirve |
|---------|-----|---------|----------------|
| `asesor` | ASESOR_COMERCIAL | CENTRAL | Crear clientes y solicitudes; corregir y reenviar las devueltas |
| `cajero` | CAJERO | CENTRAL | Desembolsar |
| `analista_credito` | ANALISTA_CREDITO | Nacional | Rechazar, desembolsar, codeudor |
| `analista` | ANALISTA_RIESGOS | Nacional | Evaluaciones de riesgo, aprobación |
| `subgerente` | SUBGERENTE_SUCURSAL | CENTRAL | Rechazar y desembolsar en su oficina |
| `gerente` | GERENTE_SUCURSAL | CENTRAL | Aprobar en su oficina, datos de la entidad |
| `director` | DIRECTOR_SUCURSAL | CENTRAL | Rechazar y desembolsar en su oficina |
| `riesgo` | GERENTE_RIESGO | Nacional | Políticas, reglas, salarios, grupos de riesgo, corrección de identidad |
| `auditor` | AUDITOR | Nacional | Consulta de riesgos, políticas e historiales |
| `cumplimiento` | OFICIAL_CUMPLIMIENTO | Nacional | Revisión de cumplimiento |

No hay usuario demo con el rol ADMINISTRADOR_RRHH.

## Contraseña

Los diez usuarios comparten una contraseña local. No está en el repositorio. Se genera al azar en `.env.local`, en la variable `SMOKE_DEMO_PASSWORD`, la primera vez que se ejecuta `start-stack.sh`.

1. Ver la contraseña (solo en tu equipo, no la compartas ni la subas al repositorio):
   ```bash
   grep '^SMOKE_DEMO_PASSWORD=' .env.local | cut -d= -f2-
   ```
2. Con el stack levantado, sincronizarla en la base de auth. Requiere `htpasswd`, que viene con Apache en macOS.
   ```bash
   ./scripts/set-demo-password.sh
   ```
   Hazlo después del primer arranque o si el inicio de sesión falla.
3. Entrar en http://localhost:8088 con cualquier usuario de la tabla y esa contraseña.

Para usar otra contraseña, edita `SMOKE_DEMO_PASSWORD` en `.env.local` y vuelve a ejecutar `set-demo-password.sh`.

## Usuarios para beta (sin datos demo)

Con `LIQUIBASE_CONTEXTS=default` no existen los usuarios de la tabla. Créelos uno por uno con el stack levantado:

```bash
./scripts/create-user.sh maria.gomez GERENTE_RIESGO
./scripts/create-user.sh juan.ruiz ASESOR_COMERCIAL CENTRAL
```

- La contraseña se pide dos veces, sin mostrarla, y debe tener al menos 12 caracteres.
- El script no modifica usuarios que ya existen.

## Modo demostración (sin backend)

La pantalla de inicio ofrece "Entrar en modo demostración": eliges un rol y no hay contraseña. Usa datos en memoria del navegador y no tiene las funciones nuevas de políticas de riesgo. Se desactiva con `DEMO_AVAILABLE=false`.
