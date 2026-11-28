# Documentación del frontend

Documentación técnica de la consola Angular. El [README del frontend](../README.md) es la
guía principal de uso; estos documentos detallan decisiones, desarrollo, pruebas y
seguridad.

## Índice

- [Arquitectura](architecture.md): módulos, arranque, navegación, datos, demo y PDF.
- [Desarrollo](development.md): requisitos, comandos, configuración y convenciones.
- [Pruebas](testing.md): unitarias, E2E demo, E2E live y resolución de problemas.
- [Seguridad](security.md): sesión, CSP, límites del cliente y despliegue.
- [Capacidad de pago y cumplimiento](capacidad-pago.md): evaluación financiera, codeudor,
  cumplimiento, ajuste de umbrales y brechas frente a prácticas del mercado.

## Contexto del sistema

- [Arquitectura global](../../docs/architecture.md)
- [Arquitectura frontend global](../../docs/frontend-architecture.md)
- [Arquitectura backend](../../docs/backend-architecture.md)
- [Roadmap](../../docs/roadmap.md)

## Convenciones

- La autorización real vive en el backend; los guards solo mejoran la experiencia.
- La sesión nunca se persiste en el navegador.
- Los cambios de demo no salen de memoria.
- Los comandos de Docker se ejecutan desde la raíz del repositorio.
- Los secretos y valores de `.env.local` no se documentan ni se imprimen.
- Los documentos describen el comportamiento actual; las propuestas van al roadmap.
