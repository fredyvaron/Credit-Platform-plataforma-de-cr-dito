# Entrega – Proyecto Final Bootcamp (Código Facilito)

Esta carpeta reúne el material base para completar la entrega del proyecto final.

## Contenido

- `formulario-entrega.md`: texto listo para copiar/ajustar en el formulario.
- `guion-video.md`: guion de 5 minutos (qué decir y qué mostrar).
- `documentacion-proyecto.md`: base de contenido para convertir a PDF (documentación del proyecto).
- `../evidencias/`: capturas y resultados de pruebas/E2E (Swagger, health, smoke test, frontend).

## Checklist de entrega

- [ ] **Título** (ver `formulario-entrega.md`)
- [ ] **Descripción** (ver `formulario-entrega.md`)
- [ ] **Integrantes** (agregar nombre completo tal como debe salir en el certificado)
- [ ] **Repositorio público** (GitHub/GitLab público; sin secretos)
- [ ] **Link página web** (opcional, si despliegas)
- [ ] **PDF de documentación** (exportar `documentacion-proyecto.md` a PDF y subir a Google Drive con enlace público)
- [ ] **Video 5 min** (grabar con `guion-video.md`, subir a YouTube/Drive y pegar enlace)
- [ ] Confirmar que el repo no incluya `.env.local` ni credenciales

## Nota importante

Antes de entregar, confirma con el mentor estos puntos de la rúbrica:
- La rúbrica menciona **Basic Auth**; este proyecto usa **JWT Bearer** (más robusto). 
- La rúbrica menciona **H2**; este proyecto usa **PostgreSQL** (punto extra) y se levanta con Docker Compose.
- Se agregó **OpenAPI/Swagger** en los servicios.
