# MusicMatch

[English](#english) · [Español](#español)

## English

**Find people through the music you share, then start a private conversation.** MusicMatch brings artist-based compatibility, personal preferences and chat into one journey, instead of leaving a shared musical taste as just a profile detail.

[Walkthrough](#walkthrough) · [Screenshots](#screenshots) · [Technology and source map](#technology-and-source-map) · [Authorship and terms](#authorship-and-terms) · [Existing features and local development](#existing-features-and-local-development)

**Current individual evolution:** [GuillermoDivan](https://github.com/GuillermoDivan), based on **MusicMatch**. This describes the current individual work, not sole authorship of inherited material or dependencies. [Provenance](docs/provenance.md) links the first preserved snapshot and original attribution.

**Code available under mixed terms:** [own noncommercial conditions](LICENSE), [notices and scope](NOTICE.md), and the preserved [No Country MIT license](backend/LICENSE).

### Walkthrough

1. **Build your musical profile.** Register/sign in locally and explicitly link Spotify, or authenticate with Spotify. The backend handles OAuth and synchronizes up to 50 long-term top artists.
2. **Choose how to connect.** Edit your profile, age range, connection intent and distance radius. New matches require a separate, consented location reading for both people; there is no background tracking.
3. **Discover compatible profiles.** Matching uses symmetric Jaccard similarity over distinct artists. Cards show compatibility and lead to a profile or conversation; reciprocal geographic eligibility is separate and does not change the musical score.
4. **Continue in private.** Open the matched chat, read its paginated history and exchange authenticated real-time messages. Blocking and message reporting are available.

**Observable result:** compatible-profile cards connected to persistent conversations, with delivery/read states. These are application capabilities, not claims about real users or measured business impact. Source: [routes](frontend/src/app/app.routes.ts), [matching SQL](backend/stored_procedures/AlgorithmMatches.sql), [chat UI](frontend/src/app/features/chat/chat-detail/chat-detail.component.ts) and [realtime client](frontend/src/app/core/api/chat/chat-realtime.service.ts).

### Screenshots

Angular screens captured with example profiles and simulated API and chat responses. Artist names are used as musical examples; compatibility scores and location status are illustrative. No live Spotify, GPS or backend connection is represented in these images.

[Watch the application walkthrough](docs/musicmatch-demo.webm) (about 96 seconds). It shows simulated registration, password recovery and reset, administrator invitations, local sign-in and Spotify linking; image selection, profile and preference editing; location status, consent and withdrawal; discovery, closing a match, chat with delivery/read states, reporting, blocking and unblocking; account deactivation and reactivation; and moderation. Data, image upload, Spotify authorization, API, location, reactivation link and chat responses are simulated. Live Spotify, GPS, email delivery and backend persistence are not demonstrated.

![Local registration form.](docs/images/musicmatch-registration.png)
*Registration — create a local profile.*

![Profile setup with image choices and example details.](docs/images/musicmatch-onboarding.png)
*First steps — personalize your profile.*

![Spotify linking prompt in first steps.](docs/images/musicmatch-spotify.png)
*Music — explicitly link Spotify before completing the profile.*

![Discovery screen with two profiles and their shared musical tastes.](docs/images/musicmatch-discovery.png)
*Discovery — explore people with musical tastes in common.*

![Private conversation with Lucía about favorite music.](docs/images/musicmatch-chat.png)
*Conversation — a chat that starts with a shared artist.*

![Profile screen with personal details, private location and connection preferences.](docs/images/musicmatch-profile.png)
*Profile — choose what to share and how you would like to connect.*

![Moderation screen with a sample report and its status in Spanish.](docs/images/musicmatch-moderation.png)
*Moderation — review reports and their status.*

### Technology and source map

| Area | Current implementation | Evidence |
| --- | --- | --- |
| Backend | Java 26 · Spring Boot 4.1.1 · Maven Wrapper · JPA/MySQL | [pom.xml](backend/pom.xml), [application settings](backend/src/main/resources/application.properties) |
| Frontend | Angular 22.2.3 · TypeScript 6.0.3 · RxJS ~7.8.0 · STOMP client ^7.3.0 | [package.json](frontend/package.json), [routes](frontend/src/app/app.routes.ts) |
| Local tooling | Node ^24.22.0 · npm 11.11.0 | [engines/package manager](frontend/package.json), [.nvmrc](frontend/.nvmrc) |
| Account and Spotify boundary | Local JWT sessions; explicit Spotify linking and provider calls handled by the backend | [Spotify account service](backend/src/main/java/com/guimero/musicmatch/application/helpers/spotify/SpotifyAccountService.java), [link-intent service](backend/src/main/java/com/guimero/musicmatch/infrastructure/security/SpotifyLinkIntentService.java) |
| Discovery | Distinct-artist Jaccard, reciprocal geographic eligibility, match/chat persistence | [SQL](backend/stored_procedures/AlgorithmMatches.sql), [generation service](backend/src/main/java/com/guimero/musicmatch/application/implementations/MatchAlgorithmServiceImpl.java) |
| Conversations | Paginated REST history and JWT-authenticated, membership-checked STOMP | [WebSocket configuration](backend/src/main/java/com/guimero/musicmatch/infrastructure/configurations/WebSocketConfig.java), [realtime client](frontend/src/app/core/api/chat/chat-realtime.service.ts) |
| Verification sources | Spring Boot/Security Test, H2 and scoped JaCoCo 80% gates; Vitest and simulated-API Playwright E2E | [backend build configuration](backend/pom.xml), [backend tests](backend/src/test/java/com/guimero/musicmatch), [frontend scripts](frontend/package.json), [E2E sources](frontend/e2e) |

The backend separates domain, application and infrastructure; Angular separates core, shared and feature areas. These flows show the scope of the current evolution without asserting an absolute complexity ranking against its starting point. Test tools and thresholds describe repository configuration, not a fresh test-run result.

[Architecture and technical decisions (Spanish)](docs/architecture.md): static diagram and source-backed retrospective decisions on Spotify, private location and per-pair transactions.

### Authorship and terms

Copyright 2026 GuillermoDivan applies **only to the author's own contributions**. [Provenance](docs/provenance.md) records MusicMatch as the starting point; it does not claim a complete rewrite or ownership of all assets.

- **Scope:** the [root LICENSE](LICENSE) contains original noncommercial conditions for new grants over rights the holder can license this way, without withdrawing valid existing permissions. No Country's MIT material, dependencies, third-party assets and valid prior grants, including the author's, retain their terms and take precedence for their respective portions; see [NOTICE](NOTICE.md).
- **Allowed:** private noncommercial study, learning, research, experimentation, testing and evaluation; copies/modifications, forks and free redistribution only for those same noncommercial purposes, retaining terms, notices and credits and identifying changes. Free access or a zero price alone does not mean noncommercial.
- **Portfolio evaluation:** recruiters/employers, including for-profit companies, may review sources, documents and screenshots and compile/test locally in private solely to assess skills. This does not permit productive business use, integration, services or SaaS. Hiring a person is not itself commercialization of the software.
- **Commercial reservation:** sale, commercial sublicensing, paid packaging/access, advertising, services/SaaS, commercial integration or software exploitation for revenue or direct/indirect commercial benefit are not granted over the covered own rights. Neither free access nor an educational, charitable, public or nonprofit organization creates a general exception. Unless another valid permission already covers the use, additional commercial permission must be prior, express and written; public access and silence do not grant it. The holder retains commercial exploitation and separate permissions only for their own rights.

Statutory rights/exceptions, including fair use where applicable, remain intact. These terms do not guarantee complete protection of the mixed product or retroactive exclusivity. Professional legal review is recommended, not asserted to have occurred; warranty/liability limits apply only as allowed by law. **The full own-terms text is in Spanish in [LICENSE](LICENSE); this English summary is not a separate grant.**

### Existing features and local development

[Local verification guide (Spanish)](docs/local-verification.md): independent H2, frontend coverage/build/headless mock E2E, and opt-in disposable MySQL checks.

<details>
<summary>Expand the preserved feature list, location/privacy contract, SQL installation and local commands</summary>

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

The first steps and profile screens offer an explicit consent button for a single browser location reading, never background tracking. Only the latest point, rounded by the server to four decimal places, is stored for 30 days (720 hours). Revoking location or deactivating the account deletes it; expired points stop being eligible immediately and are deleted by a 60-second cleanup cycle, with recovery cleanup at startup. Infrastructure backups/binlogs are outside this active-store deletion guarantee. Coordinates and exact distances are not published. Use HTTPS outside localhost; a browser position is not proof of physical presence.

New matches require both users' current locations and inclusive maximum radii: **MUY_CERCA 5 km, CERCA 25 km, LEJOS 100 km, MUY_LEJOS 500 km**. Both radii must hold. Missing locations or radii block new generation with an actionable profile message; existing matches and conversations remain unchanged. Four-decimal quantization can affect eligibility near a boundary; musical Jaccard scores are unchanged.

The private owner-only resource is `GET/PUT/DELETE /users/{userId}/location`. GET returns status/timestamps and a private strong ETag, never coordinates. Each consented capture starts with GET; PUT sends only latitude/longitude/consent and that concrete ETag in `If-Match` (428 if missing, 412 if obsolete). A conflict requires a new explicit capture, not replay. DELETE is idempotent. Responses use `no-store`; ADMIN cannot use this resource.

Install geographic SQL explicitly in the verified MusicMatch database after Hibernate has created/updated its tables: execute `backend/stored_procedures/AlgorithmMatches.sql` with a MySQL client and the selected database, then inspect `SHOW CREATE PROCEDURE generateAlgorithm` and `SHOW CREATE FUNCTION geo_eligible`, `geo_distance_km`, `geo_radius_km`. The script replaces these routines; take generation offline during replacement and do not resume if installation fails. Hibernate does **not** install routines. Configure the MySQL session in UTC (Connector/J `connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true`) and verify `SELECT DATABASE(), @@session.time_zone, UTC_TIMESTAMP(6)`. No coordinate backfill or automatic demo consent is performed.

### Structure and technologies
- `backend/`: Java 26, Spring Boot 4.1.1, Maven Wrapper, Spring Data JPA/MySQL, Spring Security, OAuth2/JWT, MapStruct, Spring Mail and STOMP.
- `frontend/`: Angular 22.2.3, TypeScript 6.0.3, RxJS and STOMP client; `core`, `shared` and feature areas.
- Backend packages separate domain, application and infrastructure. The browser calls MusicMatch APIs; the backend handles Spotify communication.
- Backend tests use Spring Boot/Security Test, H2 and JaCoCo; frontend tests use Vitest and Playwright with simulated APIs.

### Local development
Requirements: JDK 26, Node.js 24.22.0 LTS, npm 11.11.0, MySQL, Spotify OAuth configuration and SMTP configuration for email flows. Configure `backend/.env` using `backend/.env.example`. Select and verify JDK, Node and npm for the current shell using the [local verification guide](docs/local-verification.md); Node and the npm CLI may be in separate directories. Maven rejects other Java major versions, Node is recorded in `frontend/.nvmrc`, and installation enforces npm engines.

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

</details>

---

## Español

**Encuentra personas por la música que comparten y comienza una conversación privada.** MusicMatch reúne compatibilidad por artistas, preferencias personales y chat en un mismo recorrido, para que la afinidad musical no quede sólo como un dato del perfil.

[Recorrido](#recorrido) · [Capturas](#capturas) · [Tecnologías y mapa de fuentes](#tecnologías-y-mapa-de-fuentes) · [Autoría y términos](#autoría-y-términos) · [Funcionalidades existentes y desarrollo local](#funcionalidades-existentes-y-desarrollo-local)

**Evolución individual actual:** [GuillermoDivan](https://github.com/GuillermoDivan), basada en **MusicMatch**. Esto describe el trabajo individual actual, no la autoría exclusiva del material heredado ni de las dependencias. La [procedencia](docs/provenance.md) enlaza la primera instantánea conservada y la atribución original.

**Código disponible bajo términos mixtos:** [condiciones propias no comerciales](LICENSE), [avisos y alcance](NOTICE.md) y [licencia MIT de No Country](backend/LICENSE) preservada.

### Recorrido

1. **Construye tu perfil musical.** Regístrate/inicia sesión localmente y vincula Spotify de forma explícita, o autentícate con Spotify. El backend gestiona OAuth y sincroniza hasta 50 artistas principales de largo plazo.
2. **Elige cómo conectar.** Edita perfil, edades, intención de conexión y radio de distancia. Los nuevos matches requieren una lectura de ubicación separada y consentida para ambas personas; no hay seguimiento continuo.
3. **Descubre perfiles compatibles.** El matching utiliza Jaccard simétrico sobre artistas distintos. Las tarjetas muestran compatibilidad y llevan al perfil o a la conversación; la elegibilidad geográfica recíproca es separada y no cambia la puntuación musical.
4. **Continúa en privado.** Abre el chat del match, consulta el historial paginado e intercambia mensajes autenticados en tiempo real. Hay bloqueo y reporte de mensajes.

**Resultado observable:** tarjetas de perfiles compatibles conectadas a conversaciones persistentes, con estados de entrega/lectura. Son capacidades de la aplicación, no afirmaciones sobre usuarios reales o impacto comercial medido. Fuentes: [rutas](frontend/src/app/app.routes.ts), [SQL de matching](backend/stored_procedures/AlgorithmMatches.sql), [UI de chat](frontend/src/app/features/chat/chat-detail/chat-detail.component.ts) y [cliente en tiempo real](frontend/src/app/core/api/chat/chat-realtime.service.ts).

### Capturas

Pantallas de Angular capturadas con perfiles de ejemplo y respuestas simuladas de API y chat. Los artistas son ejemplos musicales; los porcentajes y el estado de ubicación son ilustrativos. Las imágenes no representan conexiones reales con Spotify, GPS ni backend.

[Ver el recorrido de la aplicación](docs/musicmatch-demo.webm) (aproximadamente 96 segundos). Muestra registro, recuperación y cambio de contraseña, invitaciones administrativas, acceso local y vinculación de Spotify simulados; selección de imagen y edición de perfil y preferencias; consulta, consentimiento y retirada de ubicación; descubrimiento, cierre de match, chat con estados de entrega y lectura, reporte, bloqueo y desbloqueo; desactivación y reactivación de cuenta; y moderación. Los datos, la carga de imagen, la autorización de Spotify, el enlace de reactivación y las respuestas de API, ubicación y chat son simulados. No muestra Spotify o GPS reales, entrega de correo ni persistencia del backend.

![Formulario de registro local.](docs/images/musicmatch-registration.png)
*Registro — crea un perfil local.*

![Primeros pasos con opciones de imagen y datos de ejemplo.](docs/images/musicmatch-onboarding.png)
*Primeros pasos — personaliza tu perfil.*

![Pantalla para vincular Spotify durante los primeros pasos.](docs/images/musicmatch-spotify.png)
*Música — vincula Spotify de forma explícita antes de completar el perfil.*

![Descubrimiento con dos perfiles y sus gustos musicales compartidos.](docs/images/musicmatch-discovery.png)
*Descubrimiento — conoce personas con gustos musicales en común.*

![Conversación privada con Lucía sobre música favorita.](docs/images/musicmatch-chat.png)
*Conversación — una charla que empieza con un artista compartido.*

![Perfil con datos personales, ubicación privada y preferencias de conexión.](docs/images/musicmatch-profile.png)
*Perfil — elige qué compartir y cómo te gustaría conectar.*

![Pantalla de moderación con un reporte de ejemplo y su estado en español.](docs/images/musicmatch-moderation.png)
*Moderación — consulta los reportes y su estado.*

### Tecnologías y mapa de fuentes

| Área | Implementación actual | Evidencia |
| --- | --- | --- |
| Backend | Java 26 · Spring Boot 4.1.1 · Maven Wrapper · JPA/MySQL | [pom.xml](backend/pom.xml), [configuración de aplicación](backend/src/main/resources/application.properties) |
| Frontend | Angular 22.2.3 · TypeScript 6.0.3 · RxJS ~7.8.0 · cliente STOMP ^7.3.0 | [package.json](frontend/package.json), [rutas](frontend/src/app/app.routes.ts) |
| Herramientas locales | Node ^24.22.0 · npm 11.11.0 | [engines/gestor de paquetes](frontend/package.json), [.nvmrc](frontend/.nvmrc) |
| Cuentas y frontera Spotify | Sesiones JWT locales; vinculación explícita y llamadas al proveedor gestionadas por el backend | [servicio de cuentas Spotify](backend/src/main/java/com/guimero/musicmatch/application/helpers/spotify/SpotifyAccountService.java), [intención de vinculación](backend/src/main/java/com/guimero/musicmatch/infrastructure/security/SpotifyLinkIntentService.java) |
| Descubrimiento | Jaccard por artistas distintos, elegibilidad geográfica recíproca y persistencia de match/chat | [SQL](backend/stored_procedures/AlgorithmMatches.sql), [servicio de generación](backend/src/main/java/com/guimero/musicmatch/application/implementations/MatchAlgorithmServiceImpl.java) |
| Conversaciones | Historial REST paginado y STOMP autenticado con JWT y control de membresía | [configuración WebSocket](backend/src/main/java/com/guimero/musicmatch/infrastructure/configurations/WebSocketConfig.java), [cliente en tiempo real](frontend/src/app/core/api/chat/chat-realtime.service.ts) |
| Fuentes de verificación | Spring Boot/Security Test, H2 y gates JaCoCo 80% delimitados; Vitest y E2E Playwright con APIs simuladas | [configuración de build backend](backend/pom.xml), [tests backend](backend/src/test/java/com/guimero/musicmatch), [scripts frontend](frontend/package.json), [fuentes E2E](frontend/e2e) |

El backend separa dominio, aplicación e infraestructura; Angular separa core, shared y features. Estos flujos muestran el alcance de la evolución actual sin afirmar una superioridad absoluta de complejidad sobre el punto de partida. Herramientas y umbrales de pruebas describen configuración del repositorio, no el resultado de una ejecución nueva.

[Arquitectura y decisiones técnicas](docs/architecture.md): diagrama estático y decisiones retrospectivas trazables sobre Spotify, ubicación privada y transacciones por par.

### Autoría y términos

Copyright 2026 GuillermoDivan se aplica **sólo a sus aportaciones propias**. La [procedencia](docs/provenance.md) documenta MusicMatch como punto de partida; no afirma reescritura íntegra ni titularidad sobre todos los activos.

- **Alcance:** el [LICENSE raíz](LICENSE) contiene condiciones propias no comerciales para nuevas concesiones sobre derechos que el titular pueda licenciar así, sin retirar otros permisos vigentes. El material MIT de No Country, las dependencias, activos ajenos y concesiones anteriores válidas, incluidas las del propio autor, mantienen sus términos y prevalecen para sus respectivas porciones; véase [NOTICE](NOTICE.md).
- **Permitido:** estudio, aprendizaje, investigación, experimentación, pruebas y evaluación privada no comerciales; copias/modificaciones, forks y redistribución gratuita sólo para esos mismos fines no comerciales, conservando términos, avisos y créditos e identificando cambios. Acceso gratuito o precio cero no significan por sí solos no comercial.
- **Evaluación de portfolio:** recruiters/empleadores, incluidas empresas lucrativas, pueden revisar fuentes, documentos y capturas y compilar/probar localmente en privado sólo para valorar competencias. No permite uso empresarial productivo, integración, servicios ni SaaS. Contratar a una persona no equivale por sí mismo a comercializar el software.
- **Reserva comercial:** no se conceden venta, sublicencia comercial, empaquetado/acceso de pago, publicidad, servicio/SaaS, integración comercial ni explotación del software para ingresos o beneficio comercial directo/indirecto sobre los derechos propios cubiertos. Ni gratuidad ni condición educativa, benéfica, pública o no lucrativa crean una excepción general. Salvo otro permiso vigente que ya ampare el uso, el permiso comercial adicional debe ser previo, expreso y escrito; acceso público y silencio no lo conceden. El titular conserva su explotación y posibles permisos separados sólo sobre lo propio.

Los derechos y excepciones legales, incluido el fair use donde proceda, permanecen intactos. Estos términos no garantizan protección completa del producto mixto ni exclusividad retroactiva. Se recomienda revisión jurídica profesional, sin afirmar que haya ocurrido; los límites de garantías/responsabilidad rigen sólo en lo permitido por la ley. **El texto íntegro de las condiciones propias está en español en [LICENSE](LICENSE); el resumen inglés no es una concesión separada.**

### Funcionalidades existentes y desarrollo local

[Guía de verificación local](docs/local-verification.md): niveles independientes de H2, cobertura/build/E2E headless simulado del frontend y MySQL descartable opt-in.

<details>
<summary>Desplegar la lista conservada de funcionalidades, contrato de ubicación/privacidad, instalación SQL y comandos locales</summary>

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

Las pantallas de primeros pasos y perfil ofrecen un botón de consentimiento explícito para una sola lectura del navegador, nunca seguimiento continuo. Se guarda únicamente el último punto, redondeado por servidor a cuatro decimales, durante 30 días (720 horas). Retirar ubicación o desactivar cuenta lo borra; al caducar deja de ser elegible inmediatamente y se elimina en el siguiente ciclo de limpieza de 60 segundos, con limpieza de recuperación al arrancar. El borrado del almacén activo no garantiza borrado de backups/binlogs de infraestructura. No se publican coordenadas ni distancias exactas. Usar HTTPS fuera de localhost; la lectura del navegador no prueba presencia física.

Los nuevos matches requieren ubicación vigente y un radio máximo inclusivo para ambas personas: **MUY_CERCA 5 km, CERCA 25 km, LEJOS 100 km, MUY_LEJOS 500 km**. Deben cumplirse ambos radios. Sin ubicación o radio se pide corregir el perfil, sin generar ni alterar matches/conversaciones existentes. La cuantización a cuatro decimales puede afectar bordes; no cambia la puntuación musical Jaccard.

El recurso privado del propietario es `GET/PUT/DELETE /users/{userId}/location`. GET devuelve sólo estado/fechas y ETag fuerte privado. Cada captura consentida comienza por GET; PUT envía únicamente latitude/longitude/consent y ese ETag concreto en `If-Match` (428 si falta, 412 si quedó obsoleto). Un conflicto requiere otra captura explícita, no reenvío. DELETE es idempotente. Respuestas `no-store`; ADMIN no tiene acceso a este recurso.

Instalar SQL geográfico explícitamente en la base MusicMatch verificada después de crear/actualizar tablas con Hibernate: ejecutar `backend/stored_procedures/AlgorithmMatches.sql` con un cliente MySQL y la base seleccionada; comprobar `SHOW CREATE PROCEDURE generateAlgorithm` y `SHOW CREATE FUNCTION geo_eligible`, `geo_distance_km`, `geo_radius_km`. El script reemplaza esas rutinas: detener generación durante el reemplazo y no reanudar si falla. Hibernate **no** instala rutinas. Configurar sesión MySQL UTC (Connector/J `connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true`) y comprobar `SELECT DATABASE(), @@session.time_zone, UTC_TIMESTAMP(6)`. Sin backfill de puntos ni consentimiento automático de demo.

### Estructura y tecnologías
- `backend/`: Java 26, Spring Boot 4.1.1, Maven Wrapper, Spring Data JPA/MySQL, Spring Security, OAuth2/JWT, MapStruct, Spring Mail y STOMP.
- `frontend/`: Angular 22.2.3, TypeScript 6.0.3, RxJS y cliente STOMP; áreas `core`, `shared` y features.
- El backend separa dominio, aplicación e infraestructura. El navegador consume MusicMatch; el backend gestiona Spotify.
- Pruebas backend con Spring Boot/Security Test, H2 y JaCoCo; frontend con Vitest y Playwright sobre APIs simuladas.

### Desarrollo local
Requisitos: JDK 26, Node.js 24.22.0 LTS, npm 11.11.0, MySQL, configuración Spotify OAuth y SMTP para los flujos de correo. Configurar `backend/.env` usando `backend/.env.example`. Seleccionar y verificar JDK, Node y npm para la consola actual según la [guía de verificación local](docs/local-verification.md); Node y el CLI de npm pueden estar en directorios distintos. Maven rechaza otras versiones mayores de Java, Node queda registrado en `frontend/.nvmrc` y la instalación comprueba los engines de npm.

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

</details>
