# MusicMatch

## English

MusicMatch connects people through shared musical tastes and provides private conversations, profiles and moderation tools.

### Features
- Local registration/login, rotating refresh tokens, password recovery and account reactivation.
- Spotify OAuth authentication and explicit account linking; synchronization of up to 50 long-term top artists and their genres.
- Profile editing, preferences, local or remote avatars, blocked users and account deactivation.
- Symmetric artist-based Jaccard compatibility, discovery and match actions.
- Paginated chat history and authenticated WebSocket/STOMP messaging.
- Message reports, blocking, administrator audit and administrator invitations.

### Structure and technologies
- `backend/`: Java 26, Spring Boot 4.1.1, Maven Wrapper, Spring Data JPA/MySQL, Spring Security, OAuth2/JWT, MapStruct, Spring Mail and STOMP.
- `frontend/`: Angular 22.2.3, TypeScript 6.0.3, RxJS and STOMP client; `core`, `shared` and feature areas.
- Backend packages separate domain, application and infrastructure. The browser calls MusicMatch APIs; the backend handles Spotify communication.
- Backend tests use Spring Boot/Security Test, H2 and JaCoCo; frontend tests use Vitest and Playwright with simulated APIs.

### Local development
Requirements: JDK 26, Node.js 24.22.0 LTS, npm 11.11.0, MySQL, Spotify OAuth configuration and SMTP configuration for email flows. Configure `backend/.env` using `backend/.env.example`. Set `JAVA_HOME` to JDK 26 for the current shell and verify `java -version` and `mvnw.cmd --version`; Maven rejects other Java major versions. Node is recorded in `frontend/.nvmrc` and npm engines are enforced during installation.

From `backend/`:
```powershell
.\mvnw.cmd spring-boot:run
.\mvnw.cmd verify
```
From `frontend/`:
```bash
npm ci
npm start
npm run build
npm test
npm run e2e
```
API: `http://localhost:8080`; frontend: `http://localhost:4200`. OpenAPI is exposed at `/v3/api-docs` with Swagger UI at `/swagger-ui.html`.

Backend verification uses H2 and JaCoCo 0.8.15 with 80% minimum instruction, line and branch coverage in its configured scope. Frontend E2E tests simulate APIs and do not require Spotify, SMTP or MySQL. Build the Java 26 runtime image from `backend/` after packaging: `docker build -t musicmatch-backend .`. The Docker build context includes only the packaged JAR and Docker configuration, not `.env` or local data.

---

## Español

MusicMatch conecta personas por sus gustos musicales y ofrece conversaciones privadas, perfiles y herramientas de moderación.

### Funcionalidades
- Registro/login local, refresh tokens rotativos, recuperación de contraseña y reactivación de cuentas.
- Autenticación Spotify OAuth y vinculación explícita; sincronización de hasta 50 artistas principales de largo plazo y sus géneros.
- Edición de perfil, preferencias, avatares locales o remotos, usuarios bloqueados y desactivación de cuenta.
- Compatibilidad simétrica Jaccard por artistas, descubrimiento y acciones sobre matches.
- Historial paginado y mensajería autenticada WebSocket/STOMP.
- Reportes, bloqueos, auditoría administrativa e invitaciones ADMIN.

### Estructura y tecnologías
- `backend/`: Java 26, Spring Boot 4.1.1, Maven Wrapper, Spring Data JPA/MySQL, Spring Security, OAuth2/JWT, MapStruct, Spring Mail y STOMP.
- `frontend/`: Angular 22.2.3, TypeScript 6.0.3, RxJS y cliente STOMP; áreas `core`, `shared` y features.
- El backend separa dominio, aplicación e infraestructura. El navegador consume MusicMatch; el backend gestiona Spotify.
- Pruebas backend con Spring Boot/Security Test, H2 y JaCoCo; frontend con Vitest y Playwright sobre APIs simuladas.

### Desarrollo local
Requisitos: JDK 26, Node.js 24.22.0 LTS, npm 11.11.0, MySQL, configuración Spotify OAuth y SMTP para los flujos de correo. Configurar `backend/.env` usando `backend/.env.example`. Seleccionar JDK 26 mediante `JAVA_HOME` en la consola actual y verificar `java -version` y `mvnw.cmd --version`; Maven rechaza otras versiones mayores de Java. Node queda registrado en `frontend/.nvmrc` y la instalación comprueba los engines de npm.

Desde `backend/`:
```powershell
.\mvnw.cmd spring-boot:run
.\mvnw.cmd verify
```
Desde `frontend/`:
```bash
npm ci
npm start
npm run build
npm test
npm run e2e
```
API: `http://localhost:8080`; frontend: `http://localhost:4200`. OpenAPI está en `/v3/api-docs` y Swagger UI en `/swagger-ui.html`.

La verificación backend usa H2 y JaCoCo 0.8.15 con mínimos del 80% de instrucciones, líneas y ramas en el alcance configurado. Los E2E frontend simulan las APIs y no necesitan Spotify, SMTP ni MySQL. Construir la imagen de ejecución Java 26 desde `backend/` después de empaquetar: `docker build -t musicmatch-backend .`. El contexto Docker incluye únicamente el JAR empaquetado y la configuración Docker, no `.env` ni datos locales.
