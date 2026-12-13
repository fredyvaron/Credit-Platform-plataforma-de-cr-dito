# Roadmap

## Estado actual

La plataforma es un MVP funcional y reproducible en local:

- Ocho servicios backend con PostgreSQL propio y Liquibase.
- Gateway con JWT, `X-Correlation-Id`, timeouts, circuit breakers por ruta y
  `X-Internal-Service-Token` para llamadas servicio a servicio.
- Flujo completo de crédito: creación idempotente, riesgo, regla de aprobación, rechazo y
  desembolso.
- Backend financiero: tasas por riesgo, métodos Francés/Alemán/Americano y cronograma
  persistido con previsualización al crear y congelación al aprobar.
- Frontend Angular con modo demo, CSP y comprobante PDF. Permite elegir método al crear y
  muestra condiciones, totales y cronograma en el detalle; el PDF incluye el plan de pagos.
- Docker Compose con healthchecks, puertos de aplicación atados a `127.0.0.1` y secretos en
  `.env.local`.
- Ciclo de vida de usuario: cambio obligatorio de contraseña, bloqueo por intentos y
  `token_version`.
- Alcance por oficina en clientes y créditos.
- Observabilidad: `/actuator/prometheus` por servicio, métricas de negocio
  `credits_requests_*` y `risk_evaluations`, Prometheus, Grafana y Alertmanager.
- Pruebas backend por servicio (285 pruebas), E2E de API y pruebas de carga k6 (humo, carga,
  escritura y estrés).
- Frontend: 26 pruebas unitarias, 7 E2E demo y 8 E2E live contra el stack.
- Scripts de entorno, arranque y sincronización de contraseña demo sin imprimir secretos.

Estado beta: funcional y validado en local. No es un despliegue productivo: faltan TLS,
gestión de secretos de producción, rate limiting, contratos OpenAPI, CI/CD y automatización
de entrega.

## Criterios

- **P0**: corrige un defecto o evita un riesgo alto. Debe resolverse antes de ampliar el
  alcance.
- **P1**: mejora necesaria para operar con fallos y tráfico real.
- **P2**: cierra deuda de contrato, producto o experiencia.
- **P3**: madurez operativa y automatización.
- **Diferido**: no se justifica con la escala actual o requiere una decisión de negocio.

No se debe introducir una tecnología solo porque figure en una lista. Cada mejora debe
tener criterio de aceptación, pruebas y responsable.

## P0: correctitud y seguridad

1. **Eliminar el rol inexistente `GERENTE_SUSCURSAL`.**
   - Archivo: `credits-service/src/main/java/com/fredy/credits_service/config/SecurityConfig.java`.
   - Criterio: la lista de rechazo contiene solo roles reales y las pruebas siguen pasando.

2. **Definir un contrato de error estable.**
   - Formato único, códigos por caso, `404` real para recursos ausentes y validación.
   - Criterio: documentación + pruebas de controlador para 400/403/404/409/502/503.
   - Considerar RFC 9457 si se adopta OpenAPI.

3. **Decidir y aplicar alcance de oficina/propiedad.**
   - Hoy aprobar valida la regla, pero rechazar y desembolsar solo validan rol y estado.
   - Criterio: decisión de negocio documentada, validación en backend y pruebas por rol.

4. **Definir la política de auditoría.**
   - Hoy la auditoría vive en `credit_requests`; no hay historial inmutable.
   - Criterio: decidir retención, eventos mínimos y si se requiere tabla/evento separado.

5. **Cerrar la configuración productiva de seguridad.**
   - TLS, secretos gestionados, rotación de `JWT_SECRET`, rate limiting en login/API.
   - Criterio: despliegue de referencia con secretos fuera del repositorio y checklist
     verificado.

6. **Corregir la documentación del flujo de crédito si cambia el código.**
   - La solicitud se persiste después de consultar cliente y oficina. Solo los fallos
     posteriores al guardado dejan `PENDING_RISK`.

## P1: integración y resiliencia

7. **Timeouts y presupuestos de llamada.**
   - Configurar conexión y lectura en todos los `RestClient`.
   - Criterio: una dependencia lenta falla en un tiempo acotado y devuelve `502/503`.

8. **Reintentos seguros y circuit breakers.**
   - Reintentar solo operaciones idempotentes (`GET`, evaluación de riesgo).
   - No reintentar la creación de créditos sin clave de idempotencia.
   - Criterio: pruebas de fallo, recuperación y ausencia de duplicados.

9. **Idempotencia de creación de crédito.**
   - `Idempotency-Key` o clave única de negocio; persistir la respuesta.
   - Criterio: dos envíos iguales producen una sola solicitud.

10. **Sincronizar evaluación manual con el crédito.**
    - Hoy el registro manual no cambia el estado ni el score del crédito.
    - Criterio: regla de negocio explícita y transición consistente.

11. **Manejo de fallos parciales.**
    - Definir compensación, reintento y reconciliación para solicitudes que quedan
      `PENDING_RISK`.
    - Evaluar outbox/saga solo si el volumen y la consistencia lo requieren.

12. **Eliminar el estado `CREATED` si no se usará** o implementar su transición.
    - Criterio: enum y máquina de estados coherentes, con prueba.

## P2: contratos y producto

13. **OpenAPI por servicio.**
    - Contratos de request/response, errores, ejemplos y autorización.
    - Criterio: documento publicado y validado contra pruebas.

14. **Pruebas de contrato entre servicios y frontend.**
    - Evitar que un cambio de DTO rompa `credits`, `risks` o la consola.
    - Criterio: CI falla ante un contrato incompatible.

15. **Paginación, filtros y ordenamiento.**
    - Los listados descargan todo; el frontend filtra en memoria.
    - Criterio: endpoints paginados y UI con navegación de páginas.

16. **Endpoints de detalle y actualización faltantes.**
    - Créditos ya usa `GET /{id}` con cronograma; políticas y empleados siguen sin detalle.
    - Definir si clientes, empleados y créditos requieren actualización o borrado lógico.
    - Criterio: frontend deja de resolver detalles de políticas y empleados desde listados.

17. **Escritura real de políticas o eliminación de la edición en demo como promesa de
    producto.**
    - El backend no expone actualización ni borradores.
    - Criterio: decisión documentada y UI coherente con la API.

18. **Accesibilidad.**
    - Navegación por teclado, foco en diálogos, contraste y etiquetas.
    - Criterio: auditoría automatizada y revisión manual de flujos críticos.

19. **Internacionalización y formatos.**
    - Hoy la UI está en español y usa COP.
    - Solo si el producto lo requiere.

## P3: operación y entrega

20. **Observabilidad.**
    - Métricas, trazas distribuidas, logs estructurados y alertas.
    - Criterio: una solicitud se sigue por `X-Correlation-Id` entre frontend, gateway y
      servicios.

21. **Pruebas de integración con Testcontainers.**
    - Sustituir dependencia de bases locales para validar migraciones y JPA.
    - Criterio: suite reproducible en CI sin preparar PostgreSQL manualmente.

22. **CI/CD.**
    - Build, pruebas, formato, análisis estático, imágenes y despliegue.
    - Criterio: pipeline obligatorio en cada cambio y artefactos versionados.

23. **Backups, restauración y migraciones seguras.**
    - Estrategia por base, pruebas de restore y ventana de migración.
    - Criterio: restauración documentada y ensayada.

24. **Endurecimiento de contenedores y red.**
    - Límites de recursos, redes internas, políticas de salida y escaneo de imágenes.
    - Criterio: gateway es el único punto de entrada público.

25. **Gestión de dependencias.**
    - Reevaluar vulnerabilidades de desarrollo de Vite y automatizar actualizaciones
      compatibles.
    - Criterio: `npm audit` y escaneo de imágenes revisados en CI.

## Diferido

- **Kafka/RabbitMQ**: útil para eventos y desacoplamiento, pero añade complejidad operativa.
  No es necesario hasta que existan consumidores reales o requisitos de consistencia
  eventual.
- **Kubernetes**: no se justifica para el volumen actual; Docker Compose es suficiente.
- **SSR/PWA**: no hay requisito de SEO u offline.
- **Refresh token**: evaluar junto con revocación y almacenamiento seguro; no agregarlo
  aislado.
- **MFA**: depende de requisitos de seguridad y experiencia de usuario.
- **Firma digital del PDF**: requiere infraestructura y política legal.

## Próximo corte recomendado

Las fases A–F y la observabilidad están implementadas y validadas en local (285 pruebas
backend, E2E de API y k6). El siguiente corte es de endurecimiento para GA:

1. Eliminar el rol residual `GERENTE_SUSCURSAL` y estandarizar el contrato de errores.
2. Precalentar el servicio tras el despliegue y añadir reintento con backoff en el cliente
   (el `response-timeout` del gateway ya se amplió a `15s`; ver deuda técnica: `503`
   transitorio en el primer request tras un reinicio).
3. Añadir OpenAPI y pruebas de contrato entre servicios y frontend.
4. Incorporar Testcontainers y CI/CD con migraciones y carga en el pipeline.
5. Documentar retención/auditoría y decisiones de alcance de oficina.

El alcance completo y lo que requiere decisiones externas está en
[Deuda técnica](technical-debt.md).

## Referencias

- [Arquitectura del sistema](architecture.md)
- [Arquitectura backend](backend-architecture.md)
- [Arquitectura frontend](frontend-architecture.md)
- [Auditoría de documentación](documentation-audit.md)
- [Deuda técnica](technical-debt.md)
