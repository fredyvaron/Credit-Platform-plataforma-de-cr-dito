# Video promocional para LinkedIn

**Duración objetivo:** 60–90 s · **Formatos:** 16:9 horizontal (`promo.html`) y 9:16 vertical
(`promo-vertical.html`) · **Sin audio obligatorio** (los textos en pantalla cuentan la
historia; puedes añadir voz o música después).

> No se puede generar un `.mp4` directamente desde este repositorio. Los entregables son dos
> HTML autocontenidos que se graban a pantalla. Ver `README.md` para el paso a paso.

## Guion / storyboard

| # | Tiempo | En pantalla | Voz en off (opcional) | Recurso visual |
|---|--------|-------------|------------------------|----------------|
| 1 | 0:00–0:08 | **Credit Platform** · *Microservicios para el ciclo completo de un crédito* · badge "Proyecto personal" | "Un crédito no es un formulario: es un proceso con riesgo, reglas y dinero." | Título con degradado, animación de entrada |
| 2 | 0:08–0:17 | **"Un crédito no es un formulario."** 3 bullets: riesgo, política, aprobación y desembolso; trazabilidad por solicitud | "Cada paso debe ser auditable y consistente." | Tarjetas que aparecen en cascada |
| 3 | 0:17–0:27 | **Arquitectura:** Angular → Gateway :8080 → 7 servicios, cada uno con su PostgreSQL y Liquibase | "Ocho servicios backend, una base por servicio, sin consultas cruzadas." | Diagrama de cajas |
| 4 | 0:27–0:38 | **Flujo:** Solicitud → Riesgo → Política → Aprobación → Cronograma → Desembolso | "Del formulario al desembolso, con reglas de negocio en el backend." | Pasos horizontales animados |
| 5 | 0:38–0:50 | **Ingeniería:** idempotencia, JWT + token interno, alcance por oficina, timeouts y circuit breakers, métricas | "Lo difícil no es que funcione: es que no duplique dinero ni se caiga en silencio." | 4 tarjetas con iconos/etiquetas |
| 6 | 0:50–1:00 | **Motor financiero:** Francés / Alemán / Americano · tasas por nivel de riesgo · plan congelado al aprobar | "El cronograma se calcula, se previsualiza y se congela al aprobar." | 3 columnas comparativas |
| 7 | 1:00–1:11 | **Evidencia:** 285 pruebas · 16 385 checks k6 · 0 % errores · p95 ≤ 66 ms · Prometheus/Grafana | "Medido en local, no en una diapositiva." | Números grandes |
| 8 | 1:11–1:20 | **"Diseñado como sistema, no como demo."** Stack + CTA: "Hablemos de backend y sistemas distribuidos." | "Arquitectura, código y decisiones documentadas." | Cierre + stack + invitación |

## Reglas de estilo
- Una idea por slide; máximo ~12 palabras por bloque.
- Texto secundario en gris; nunca más de 2 tamaños de fuente por slide.
- Sin jerga interna ni nombres de empresas reales.
- No prometer "producción" ni "listo para clientes": es un proyecto personal validado en local.

## Qué grabar
1. Abre `promo.html` (16:9) o `promo-vertical.html` (9:16) en el navegador (Chrome/Edge/Safari).
2. Pantalla completa (F11 / ⌃⌘F). Horizontal a 1920×1080; vertical a 1080×1920.
3. Graba 80–90 s (QuickTime: Archivo → Nueva grabación de pantalla; o Loom/OBS).
4. Recorta el inicio/fin y, en la versión vertical, recorta las franjas laterales.
5. Exporta H.264 MP4.
6. Opcional: añade música libre de regalías y subtítulos incrustados (LinkedIn reproduce en silencio).
