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

### Private location and new matches
Reception, expiry checks and cleanup use the database's UTC clock, also used by SQL matching; browser and application-host clocks cannot extend or delay that validity window. Each precheck commits before candidate selection, then each eligible pair and its chat commit atomically. If a later pair fails, generation reports an error while previously committed relationships remain available; retrying does not duplicate them.

Onboarding and profile offer an explicit consent button for a single browser location reading, never background tracking. Only the latest point, rounded by the server to four decimal places, is stored for 30 days (720 hours). Revoking location or deactivating the account deletes it; expired points stop being eligible immediately and are deleted by a 60-second cleanup cycle, with recovery cleanup at startup. Infrastructure backups/binlogs are outside this active-store deletion guarantee. Coordinates and exact distances are not published. Use HTTPS outside localhost; a browser position is not proof of physical presence.

New matches require both users' current locations and inclusive maximum radii: **MUY_CERCA 5 km, CERCA 25 km, LEJOS 100 km, MUY_LEJOS 500 km**. Both radii must hold. Missing locations or radii block new generation with an actionable profile message; existing matches and conversations remain unchanged. Four-decimal quantization can affect eligibility near a boundary; musical Jaccard scores are unchanged.

The private owner-only resource is `GET/PUT/DELETE /users/{userId}/location`. GET returns status/timestamps and a private strong ETag, never coordinates. Each consented capture starts with GET; PUT sends only latitude/longitude/consent and that concrete ETag in `If-Match` (428 if missing, 412 if obsolete). A conflict requires a new explicit capture, not replay. DELETE is idempotent. Responses use `no-store`; ADMIN cannot use this resource.

Install geographic SQL explicitly in the verified MusicMatch database after Hibernate has created/updated its tables: execute `backend/stored_procedures/AlgorithmMatches.sql` with a MySQL client and the selected database, then inspect `SHOW CREATE PROCEDURE generateAlgorithm` and `SHOW CREATE FUNCTION geo_eligible`, `geo_distance_km`, `geo_radius_km`. The script replaces these routines; take generation offline during replacement and do not resume if installation fails. Hibernate does **not** install routines. Configure the MySQL session in UTC (Connector/J `connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true`) and verify `SELECT DATABASE(), @@session.time_zone, UTC_TIMESTAMP(6)`. No coordinate backfill or automatic demo consent is performed.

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

### Ubicación privada y nuevos matches
Recepción, vigencia y limpieza usan el reloj UTC de la base, el mismo del matching SQL; ni el reloj del navegador ni el del host de aplicación prolongan o retrasan esa ventana. El precheck confirma antes de seleccionar candidatos y cada par elegible confirma junto a su chat de forma atómica. Si falla un par posterior, la generación informa un error pero conserva las relaciones ya confirmadas; reintentar no las duplica.

Onboarding y perfil ofrecen un botón de consentimiento explícito para una sola lectura del navegador, nunca seguimiento continuo. Se guarda únicamente el último punto, redondeado por servidor a cuatro decimales, durante 30 días (720 horas). Retirar ubicación o desactivar cuenta lo borra; al caducar deja de ser elegible inmediatamente y se elimina en el siguiente ciclo de limpieza de 60 segundos, con limpieza de recuperación al arrancar. El borrado del almacén activo no garantiza borrado de backups/binlogs de infraestructura. No se publican coordenadas ni distancias exactas. Usar HTTPS fuera de localhost; la lectura del navegador no prueba presencia física.

Los nuevos matches requieren ubicación vigente y un radio máximo inclusivo para ambas personas: **MUY_CERCA 5 km, CERCA 25 km, LEJOS 100 km, MUY_LEJOS 500 km**. Deben cumplirse ambos radios. Sin ubicación o radio se pide corregir el perfil, sin generar ni alterar matches/conversaciones existentes. La cuantización a cuatro decimales puede afectar bordes; no cambia la puntuación musical Jaccard.

El recurso privado del propietario es `GET/PUT/DELETE /users/{userId}/location`. GET devuelve sólo estado/fechas y ETag fuerte privado. Cada captura consentida comienza por GET; PUT envía únicamente latitude/longitude/consent y ese ETag concreto en `If-Match` (428 si falta, 412 si quedó obsoleto). Un conflicto requiere otra captura explícita, no reenvío. DELETE es idempotente. Respuestas `no-store`; ADMIN no tiene acceso a este recurso.

Instalar SQL geográfico explícitamente en la base MusicMatch verificada después de crear/actualizar tablas con Hibernate: ejecutar `backend/stored_procedures/AlgorithmMatches.sql` con un cliente MySQL y la base seleccionada; comprobar `SHOW CREATE PROCEDURE generateAlgorithm` y `SHOW CREATE FUNCTION geo_eligible`, `geo_distance_km`, `geo_radius_km`. El script reemplaza esas rutinas: detener generación durante el reemplazo y no reanudar si falla. Hibernate **no** instala rutinas. Configurar sesión MySQL UTC (Connector/J `connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true`) y comprobar `SELECT DATABASE(), @@session.time_zone, UTC_TIMESTAMP(6)`. Sin backfill de puntos ni consentimiento automático de demo.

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
