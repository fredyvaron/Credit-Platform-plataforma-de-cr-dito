# Copy para LinkedIn

> Ajusta el enlace final cuando el repositorio sea público. El proyecto es **personal y
> beta local**; no lo presentes como producción ni como producto con clientes reales.

## Opción 1 — Post principal (recomendado)

Construí una plataforma de microservicios para el ciclo completo de un crédito. No es un CRUD: es un sistema con riesgo, reglas y dinero en juego.

El reto no era "que funcione". Era que no duplique una solicitud, que no apruebe fuera de política y que no falle en silencio.

Qué incluye:
→ 8 servicios backend (Spring Boot) + gateway, cada uno con su PostgreSQL y migraciones Liquibase.
→ Autenticación JWT, autorización por rol y oficina, y token interno entre servicios.
→ Evaluación de riesgo, reglas de aprobación y motor financiero con métodos Francés, Alemán y Americano.
→ Idempotencia en la creación de crédito: la misma clave devuelve la misma solicitud.
→ Timeouts, circuit breakers y fallback controlado en el gateway.
→ Observabilidad con Prometheus, Grafana y métricas de negocio.

Cómo lo validé:
• 285 pruebas backend, 0 fallos.
• Flujo real por el gateway: login, cliente, crédito con evaluación de riesgo e idempotencia verificada.
• Pruebas de carga con k6: 16 385 checks, 0 % de errores y p95 ≤ 66 ms hasta 50 usuarios virtuales.

Es un proyecto personal y una beta local: no está desplegado en producción. Pero me obligó a tomar decisiones de arquitectura, consistencia y observabilidad que un tutorial no te enseña.

Si trabajas en backend, fintech o sistemas distribuidos, me encantaría leer tu opinión: ¿qué habrías hecho distinto?

#Backend #Microservicios #SpringBoot #Java #PostgreSQL #Arquitectura #Fintech #IngenieríaDeSoftware #Docker #Observabilidad

## Opción 2 — Versión corta

Terminé una plataforma de microservicios para el ciclo completo de un crédito: riesgo → política → aprobación → desembolso.

Lo que más aprendí no fue el CRUD, sino la consistencia: idempotencia para no duplicar solicitudes, autorización por oficina y resiliencia para fallar de forma controlada.

285 pruebas backend, flujo E2E real y 16 385 checks de carga con 0 % de errores.

Proyecto personal (beta local, no producción). ¿Qué decisión de arquitectura revisarías primero?

#Backend #Microservicios #SpringBoot #Fintech #PostgreSQL #Arquitectura

## Opción 3 — Gancho técnico (para audiencia senior)

Hay un bug que casi todos los CRUD de crédito tienen: dos clics y dos solicitudes.

En mi plataforma lo resolví con `Idempotency-Key` + índice único: la misma clave devuelve la misma solicitud, y una clave de otro creador responde 409.

Ese tipo de detalle —junto con autorización por oficina, timeouts y métricas de negocio— es lo que separa una demo de un sistema.

Proyecto personal: 8 servicios Spring Boot, PostgreSQL por servicio y validación con k6 (16 385 checks, 0 % errores).

¿Cómo manejas la idempotencia en tus APIs de escritura?

#Backend #APIs #Idempotencia #SpringBoot #Microservicios #Fintech

## Hashtags sugeridos
`#Backend` `#Microservicios` `#SpringBoot` `#Java` `#PostgreSQL` `#Arquitectura` `#Fintech` `#IngenieríaDeSoftware` `#Docker` `#Observabilidad` `#APIs` `#Idempotencia`

## Buenas prácticas al publicar
- La **primera línea** es el gancho: LinkedIn corta el texto a las ~2 líneas.
- Sube el **video nativo** (MP4) en lugar de un enlace: se reproduce solo y tiene más alcance.
- Si quieres incluir el repositorio, ponlo en el primer comentario y menciona "link en comentarios".
- Etiqueta tecnologías, no empresas, y evita afirmar que es un producto en producción.
- Responde los primeros comentarios durante la primera hora.
- No uses capturas con datos reales, tokens ni contraseñas (en la demo ya está evitado).
