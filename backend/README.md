# MusicMatch Backend

## English

MusicMatch's REST and WebSocket backend connects people by musical preferences and provides profiles, private chats and moderation.

Technologies: Java 26, Spring Boot 4.1.1, JPA/MySQL, Spring Security, OAuth2/JWT, MapStruct, Spring Mail and WebSocket/STOMP. Packages separate domain, application and infrastructure.

Configure `.env` using `.env.example` with MySQL, Spotify OAuth and SMTP settings. From this directory run `mvnw.cmd spring-boot:run` and `mvnw.cmd verify` (or `./mvnw` on Unix-like systems). API: `http://localhost:8080`; OpenAPI: `/v3/api-docs`; Swagger: `/swagger-ui.html`.

Select JDK 26 through `JAVA_HOME` for the current shell; `mvnw.cmd --version` must report Java 26. Maven enforces this major version for compilation/tests. Tests use H2 and JaCoCo 0.8.15, retaining 80% minimum instructions, lines and branches in the configured scope. After packaging, run `docker build -t musicmatch-backend .` for the digest-pinned Temurin Java 26 runtime. The build context excludes `.env` and local data.

Features include local access/refresh authentication, Spotify login/linking, profiles, artist/genre synchronization, Jaccard matching, paginated chat/STOMP, reports/blocking, administrator invitations/audit, image URLs, password recovery and account reactivation.

Spotify uses up to 50 long-term top artists. Distinct artists determine compatibility; order and genres do not change the score. Blocking closes the associated match/chat. Backend authorization checks role and ownership.

---

## Español

Backend de MusicMatch, una plataforma que conecta personas a partir de sus gustos musicales y habilita conversaciones privadas con controles de seguridad y moderación.

## Requisitos Y Ejecución

- JDK 26, seleccionado con `JAVA_HOME` en la consola actual; comprobar `mvnw.cmd --version`.
- MySQL.
- Credenciales de Spotify OAuth.
- Credenciales SMTP para los flujos de correo.

La configuración utiliza las variables de `.env.example`. El backend se ejecuta en `http://localhost:8080`.

```powershell
.\mvnw.cmd spring-boot:run
```

La verificación completa se realiza con:

```powershell
.\mvnw.cmd verify
```

Maven exige Java 26 para compilar y ejecutar tests. Las pruebas usan H2 y JaCoCo 0.8.15, con mínimos del 80% de instrucciones, líneas y ramas en el alcance configurado. Tras empaquetar, `docker build -t musicmatch-backend .` crea la imagen de ejecución Temurin Java 26 fijada por digest; `.env` y los datos locales quedan fuera del contexto de construcción.

## Capacidades

- Autenticación local con access tokens y refresh tokens rotativos.
- Autenticación y vinculación mediante Spotify OAuth 2.0.
- Perfiles personales, artistas principales y géneros musicales.
- Preferencias de compatibilidad y matching basado en artistas.
- Chats REST y STOMP con entrega, lectura, historial paginado y reconexión.
- Reportes, bloqueos, auditoría administrativa e invitaciones ADMIN.
- Imágenes remotas validadas e imágenes locales con URLs controladas.
- Recuperación de contraseña y reactivación de cuentas mediante tokens de un solo uso.

## Arquitectura

- Java 26 y Spring Boot 4.1.1.
- Persistencia JPA sobre MySQL.
- Separación entre dominio, aplicación e infraestructura.
- DTOs tipados y mappers MapStruct.
- Spring Security para autenticación, autorización por rol y control de propiedad.
- WebSocket/STOMP para mensajería en tiempo real.
- OpenAPI disponible en `/swagger-ui.html` y `/v3/api-docs`.

## Autenticación Y Spotify

MusicMatch administra el perfil local y la sesión. Spotify autentica la identidad y aporta hasta 50 artistas principales de largo plazo junto con sus géneros.

Las cuentas locales se registran y autentican de forma independiente. La vinculación explícita de Spotify se realiza desde onboarding mediante `POST /users/spotify/link` y utiliza una intención firmada de corta duración.

Los permisos solicitados son:

```text
user-read-private user-read-email user-top-read
```

## Matching

La compatibilidad utiliza la similitud simétrica de Jaccard sobre artistas distintos:

```text
shared = cantidad de artistas compartidos
union = cantidad de artistas distintos presentes en ambos perfiles
compatibility = 100 * shared / union
```

El orden de los artistas y sus géneros no alteran el porcentaje. La generación de candidatos evita pares existentes en cualquiera de las dos direcciones y crea el match junto con su chat.

## Seguridad Y Moderación

- Las operaciones sensibles requieren autenticación y control de propiedad.
- Los roles `USER` y `ADMIN` tienen capacidades separadas.
- Los bloqueos desactivan el match y el chat asociados.
- Los reportes conservan el contexto necesario para auditoría.
- El historial de conversaciones está disponible para moderación administrativa.
- Los errores HTTP utilizan un DTO común y consistente.
