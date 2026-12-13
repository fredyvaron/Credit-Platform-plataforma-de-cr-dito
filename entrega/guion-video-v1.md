# Guion de video (5 minutos) – Proyecto Final

## Recomendación de formato
- **No necesitas diapositivas largas.**
- Mejor opción: **1 diapositiva simple de inicio** + demo en vivo del proyecto.
- Alternativa: solo grabación de pantalla con voz.

### Diapositiva inicial (opcional, 1 sola)
Contenido sugerido:
- **Título:** Credit Platform – Plataforma de solicitudes de crédito con microservicios
- **Nombre:** [Tu nombre completo]
- **Curso:** Bootcamp Backend con Java y Spring – Código Facilito
- **Tecnologías:** Java, Spring Boot, PostgreSQL, Docker, Swagger, JWT

---

## Guion minuto a minuto (qué decir y qué mostrar)

### 0:00 – 0:30 | Introducción
**Mostrar:** diapositiva inicial o `README.md` del repositorio.  
**Decir:**
> “Hola, mi nombre es [tu nombre]. Presento mi proyecto final del bootcamp de Backend con Java y Spring de Código Facilito. Se llama *Credit Platform*, una plataforma basada en microservicios para gestionar solicitudes de crédito de extremo a extremo.”

### 0:30 – 1:15 | Qué problema resuelve y arquitectura
**Mostrar:** diagrama/arquitectura en `README.md` o `docs/architecture.md`.  
**Decir:**
> “El sistema cubre el flujo completo del crédito: autenticación, registro de clientes, creación de solicitudes, evaluación de riesgo, aprobación o rechazo y desembolso. La arquitectura está compuesta por 8 microservicios más un API Gateway. Cada servicio tiene su propia base de datos PostgreSQL y sus migraciones con Liquibase, lo que permite separar responsabilidades y datos por dominio.”

### 1:15 – 2:00 | Tecnologías y criterios de la rúbrica
**Mostrar:** estructura del repo (`auth-service`, `credits-service`, etc.), un `pom.xml` y/o `evidencias/`.  
**Decir:**
> “El backend está desarrollado con Java y Spring Boot. Usé Spring Security con JWT y autorización por roles, Spring Data JPA, validaciones, manejo global de excepciones y documentación OpenAPI/Swagger. También incluye Actuator para monitoreo y Docker Compose para levantar todo el entorno. Además realicé pruebas y dejé evidencias del funcionamiento.”

### 2:00 – 3:15 | Demo API con Swagger (punto clave)
**Mostrar:** navegador en `http://localhost:8081/swagger-ui/index.html` (Auth).  
**Decir:**
> “Ahora muestro la documentación OpenAPI. En el servicio de autenticación hago login para obtener un token JWT.”
**Acción:** ejecutar `POST /api/auth/login` (ejemplo).

**Mostrar:** botón **Authorize** en Swagger.  
**Decir:**
> “Copio el token y lo autorizo en Swagger para consumir endpoints protegidos.”

**Mostrar:** `http://localhost:8086/swagger-ui/index.html` o `http://localhost:8082/swagger-ui/index.html`.  
**Decir:**
> “Aquí se ven los endpoints del servicio, con sus modelos y ejemplos de request. Puedo ejecutar una consulta o creación para mostrar la respuesta de la API.”
**Acción:** ejecutar un GET/POST y mostrar respuesta (200/201). Si da tiempo, mostrar un error de validación (400) o acceso no autorizado (401/403).

### 3:15 – 4:15 | Flujo extremo a extremo (E2E)
**Mostrar:** `evidencias/smoke-test.txt` y/o `evidencias/docker-ps.txt`.  
**Decir:**
> “Además del uso manual por Swagger, ejecuté una prueba de humo end-to-end que valida el flujo completo: login, creación/actualización de política, creación de cliente, creación de solicitud, evaluación de riesgo, aprobación y desembolso. Aquí está la evidencia del resultado exitoso.”

**Opcional (si hay tiempo):** mostrar `http://localhost:8088` (frontend) con una pantalla del flujo.

### 4:15 – 4:50 | Monitoreo y pruebas
**Mostrar:** `evidencias/health-and-openapi.txt`, `/actuator/health` o capturas en `evidencias/`.  
**Decir:**
> “Para monitoreo, los servicios exponen endpoints de Actuator como health. También documenté la API con OpenAPI por servicio y ejecuté pruebas automatizadas en los módulos modificados, además de la compilación del proyecto.”

### 4:50 – 5:00 | Cierre
**Mostrar:** repositorio/README o diapositiva de cierre.  
**Decir:**
> “En conclusión, Credit Platform cumple los objetivos de un proyecto backend con Java y Spring: APIs REST, seguridad, persistencia, validación, manejo de errores, documentación OpenAPI, monitoreo y pruebas. El código y la documentación están en el repositorio público. Muchas gracias.”

---

## Checklist antes de grabar
- [ ] Stack levantado (`docker compose ps` con servicios healthy).
- [ ] Navegador con pestañas abiertas: Swagger auth, Swagger credits/clients, frontend.
- [ ] Tener un usuario demo y contraseña a mano (no mostrar secretos innecesarios).
- [ ] Carpeta `evidencias/` abierta.
- [ ] Micrófono probado y notificaciones apagadas.
- [ ] Duración objetivo: 4:30–5:00 minutos.

## Comandos útiles (para tener listos)

```bash
# Levantar stack
./scripts/start-stack.sh

# Estado
docker compose --env-file .env.local ps

# Smoke test (evidencia E2E)
set -a && source .env.local && set +a
./scripts/smoke-test.sh
```

## URLs útiles para la demo
- Frontend: `http://localhost:8088`
- Gateway: `http://localhost:8080`
- Swagger Auth: `http://localhost:8081/swagger-ui/index.html`
- Swagger Clients: `http://localhost:8082/swagger-ui/index.html`
- Swagger Credits: `http://localhost:8086/swagger-ui/index.html`
- Health (gateway): `http://localhost:8080/actuator/health`
