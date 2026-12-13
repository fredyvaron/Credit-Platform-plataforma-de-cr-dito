# Documentación de la plataforma

Este directorio concentra la documentación transversal del proyecto. El código y las
migraciones siguen siendo la fuente de verdad; ante una discrepancia, debe corregirse la
documentación y añadirse una prueba cuando el comportamiento sea relevante.

## Índice

- [Arquitectura del sistema](architecture.md): contexto, servicios, datos, flujos,
  seguridad y despliegue.
- [Arquitectura backend](backend-architecture.md): capas, patrones, persistencia,
  integración, errores y operación de los servicios Java.
- [Arquitectura frontend](frontend-architecture.md): aplicación Angular, sesión, rutas,
  API, modo demo, CSP y despliegue.
- [Auditoría de documentación](documentation-audit.md): cobertura de los README por
  servicio y carencias detectadas.
- [Deuda técnica](technical-debt.md): alcance pendiente, decisiones necesarias y límites
  para no intentar todo en un solo corte.
- [Roadmap](roadmap.md): estado actual y mejoras priorizadas.
- [Guion de demostración](guion-demo.md): preparación, recorrido por rol y qué decir sobre
  lo que falta.
- [Promo para LinkedIn](promo/README.md): guion, página animada para grabar y copy de
  publicación del proyecto personal.

## Documentación por componente

### Backend

- [auth-service](../auth-service/README.md)
- [offices-service](../offices-service/README.md)
- [clients-service](../clients-service/README.md)
- [employees-service](../employees-service/README.md)
- [policies-service](../policies-service/README.md)
- [risks-service](../risks-service/README.md)
- [credits-service](../credits-service/README.md)
- [gateway-service](../gateway-service/README.md)

### Frontend

- [README general](../frontend/README.md)
- [Índice técnico](../frontend/docs/README.md)

## Convenciones

- Los diagramas usan Mermaid y deben reflejar dependencias reales, no objetivos futuros.
- Los documentos transversales describen el comportamiento actual; las propuestas van en
  `roadmap.md`.
- Los secretos, contraseñas, tokens y valores de `.env.local` no se documentan.
- Los comandos que usan Docker Compose asumen ejecución desde la raíz del repositorio.
- Los README de servicio son la referencia de variables y ejecución individual.
