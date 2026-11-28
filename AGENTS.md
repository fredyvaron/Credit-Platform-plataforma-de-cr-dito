# Reglas del proyecto

## Flujo de trabajo
- Primero analizar; después proponer un plan; implementar solo con aprobación.
- No interpretar la aprobación de una fase como aprobación del proyecto completo.
- Antes de modificar, indicar archivos afectados, riesgos y pruebas.
- No sobrescribir cambios existentes del usuario.
- No realizar commits, push, borrados o migraciones destructivas sin autorización.
- Detenerse si aparece un cambio de alcance o una decisión no aprobada.

## Calidad y simplicidad
- Priorizar código mínimo suficiente, legible y probado.
- No reducir líneas sacrificando seguridad, validación o claridad.
- Evitar interfaces, capas, dependencias y abstracciones sin necesidad concreta.
- No exponer entidades directamente como contratos HTTP.
- Reutilizar lo existente antes de crear componentes nuevos.

## Persistencia
- PostgreSQL con base y usuario propios por servicio con persistencia.
- Cada servicio es dueño de sus tablas y migraciones.
- Prohibidas consultas SQL y relaciones JPA entre bases de servicios.
- Liquibase será el único responsable de cambios de esquema.
- Hibernate debe validar el esquema, no modificarlo.
- No editar changesets ya aplicados: agregar cambios nuevos.
- No borrar volúmenes ni datos para resolver errores sin aprobación.

## Seguridad
- No usar Base64 como token de autenticación.
- No aceptar identidad, roles, score o aprobación como datos confiables
  enviados por el cliente.
- Autorizar operaciones en el backend, no solo en el gateway.
- Solo GERENTE_RIESGO puede cambiar políticas.
- No registrar contraseñas, tokens o información sensible.
- No leer secretos ni usar bases de producción.

## Pruebas
- Crear pruebas de regresión para defectos corregidos.
- Ejecutar pruebas focalizadas y después las afectadas por el cambio.
- Probar migraciones con PostgreSQL de pruebas.
- Nunca afirmar que una prueba pasó si no fue ejecutada.
- Reportar comandos, resultados, fallos y limitaciones.
- No desactivar pruebas ni debilitar verificaciones para lograr un build verde.

## Consumo
- Excluir target, .git, logs y archivos generados.
- No releer archivos sin cambios.
- No imprimir archivos completos ni logs extensos.
- Responder con resumen, diff y resultados verificables.
- Tras dos intentos fallidos de resolver el mismo problema, detenerse,
  resumir la causa y pedir orientación.