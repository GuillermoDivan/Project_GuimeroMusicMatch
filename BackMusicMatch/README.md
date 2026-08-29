# MusicMatch Backend

Backend de MusicMatch, una aplicación que busca compatibilidad entre personas a partir de sus gustos musicales y permite conversar mediante chat.

## Estado actual

El backend implementa autenticación local y Spotify OAuth, onboarding, perfiles musicales, preferencias, matching, chat REST/STOMP, reportes, bloqueos, imágenes locales o remotas y reactivación de cuentas por correo.

## Requisitos y configuración

- Java 25.
- MySQL.
- Maven Wrapper incluido.
- Credenciales de Spotify.
- Gmail SMTP para la reactivación de cuentas.

Copiar las variables necesarias desde `.env.example` al archivo ignorado `.env`. No exponer esos valores al frontend.

La base de datos usa el modelo JPA con `spring.jpa.hibernate.ddl-auto=update`. No se utiliza Flyway. Las entidades de mensajes y tokens de reactivación se crean o actualizan al iniciar el backend.

Las imágenes cargadas como archivo se almacenan en el directorio configurado por `PROFILE_IMAGE_DIR` y se exponen como URLs controladas `/media/profile-images/{uuid}.ext`. Las URLs externas se almacenan como referencias `http` o `https` sin descargar la imagen.

## Ejecución

Desde `BackMusicMatch`:

```bash
# Windows
mvnw.cmd spring-boot:run

# Unix-like
./mvnw spring-boot:run
```

El backend escucha por defecto en `http://localhost:8080`.

## Autenticación

### Cuenta local

1. `POST /users/register` crea la cuenta y devuelve `201` con `{ "userId": number }`. No devuelve token.
2. `POST /users/login` autentica las credenciales y devuelve `{ "access": "...", "refresh": "...", "userId": number, "role": "USER|ADMIN" }`.
3. `POST /users/refresh` rota un refresh token válido y devuelve un nuevo access y refresh token.
4. `POST /users/logout` revoca el refresh token recibido y es idempotente.
5. El frontend conserva access y refresh en `localStorage` y envía el access token como `Authorization: Bearer <token>`.
6. La cuenta local debe vincular Spotify desde onboarding mediante `POST /users/spotify/link` antes de acceder al matching.

Los access tokens duran 2 horas por defecto y los refresh tokens 48 horas. La renovación es rotativa y se mantiene en memoria, por lo que los refresh tokens activos se pierden al reiniciar el backend.

La recuperación usa `POST /users/password/forgot` y `POST /users/password/reset`. La solicitud de recuperación no revela si el email existe; el enlace enviado por correo es de un solo uso y vence en 1 hora por defecto.

El registro público siempre crea `USER`. Las cuentas `ADMIN` se crean mediante una invitación enviada por otro administrador en `POST /admin/invitations`; la aceptación se realiza con `POST /admin/invitations/accept`, sin requerir Spotify ni onboarding.

### Spotify OAuth

1. El frontend redirige a `GET /oauth2/authorization/spotify`.
2. Spotify vuelve al backend en `/login/oauth2/code/spotify`.
3. MusicMatch crea o recupera el usuario por `spotifyId`.
4. Se sincronizan hasta 50 artistas principales de `long_term` y los géneros incluidos por Spotify para esos artistas.
5. El backend redirige al frontend a `FRONTEND_URL/auth/callback#token=<JWT>&refresh=<REFRESH>&userId=<ID>`.

La redirect URI configurada en Spotify debe coincidir exactamente con `SPOTIFY_REDIRECT_URI`, normalmente `http://localhost:8080/login/oauth2/code/spotify`.

Los permisos actuales son:

```text
user-read-private user-read-email user-top-read
```

Nunca se vinculan cuentas locales solo por coincidencia de email. La vinculación explícita utiliza una intención firmada de corta duración en una cookie `HttpOnly`.

## Perfil y seguridad

- `GET /users/id/{id}` consulta un perfil.
- `PUT /users/id/{id}` edita el perfil propio.
- `POST /users/{userId}/photo` recibe una imagen multipart, valida tipo, contenido, nombre y tamaño, y la almacena con UUID.
- `POST /users/spotify/link` inicia la vinculación de Spotify.
- `GET /preferences/id/{userId}` consulta preferencias.
- `POST /preferences/{userId}` crea preferencias.
- `PUT /preferences` actualiza preferencias y valida el rango de edad.
- `DELETE /users/{banningId}/ban/{matchId}` bloquea a la otra persona y desactiva match y chat.
- `GET /users/bannedlist/{userId}` lista bloqueados.
- `PUT /users/{banningId}/unban/{unbannedUserId}` desbloquea y reactiva la relación asociada.
- `DELETE /users/id/{id}` desactiva la cuenta y guarda el estado previo de sus relaciones activas.
- La desactivación envía un enlace Gmail de un solo uso y vencimiento configurable a `/users/reactivate?token=...`.

Los errores HTTP utilizan un DTO común con timestamp, status, error, message y path. También se utiliza para respuestas de autenticación y autorización.

Los administradores solo pueden consultar auditorías de mensajes, actualizar estados de moderación e invitar otros administradores. No pueden usar matching, Spotify, onboarding ni chats como participantes.

## Matching

El matching utiliza artistas distintos y la similitud simétrica de Jaccard:

```text
shared = cantidad de artistas presentes en ambos perfiles
union = cantidad de artistas distintos presentes en cualquiera de los perfiles
compatibility = 100 * shared / union
```

El orden, el ranking y los géneros no modifican el porcentaje inicial. `POST /generatematches/{userId}` genera candidatos, evita pares existentes en ambas direcciones y crea cada match junto con su chat.

## Chat

- `GET /chats/users/{userId}` devuelve la bandeja paginada.
- `GET /chats/{chatId}` devuelve el resumen de una conversación.
- `GET /chats/{chatId}/messages?page=0&size=30` devuelve la página más reciente con los mensajes en orden cronológico de lectura.
- STOMP requiere el JWT en el header `Authorization` del frame `CONNECT`.
- El cliente envía `{ "content": "..." }` a `/app/send/{chatId}`.
- Los mensajes nuevos se reciben en `/topic/chat/{chatId}` con ID, chat, autor, contenido y timestamp.
- El cliente solicita historial por `/app/history/{chatId}` y recibe páginas en `/user/queue/history`.
- `POST /reported-messages` recibe `{ "messageId": number, "reason": string }`; el backend obtiene el autor, chat y reportante autenticado.

El bloqueo y el cierre de un match desactivan también su chat.

## Swagger

Con el backend levantado:

- Swagger UI: `http://localhost:8080/swagger-ui.html`.
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`.

## Verificación

```bash
# Windows
mvnw.cmd verify

# Unix-like
./mvnw verify
```

`verify` compila el backend y ejecuta las pruebas unitarias.

## Out Of Scope / Maybe Later

- `GET /v1/me/following?type=artist` y el scope `user-follow-read` para incorporar artistas seguidos como señal secundaria.
- `GET /v1/recommendations/available-genre-seeds` como fuente auxiliar de un catálogo de géneros.
- Múltiples períodos de Spotify como `short_term` y `medium_term`.
- Ranking o pesos por posición dentro del cálculo de compatibilidad.
- Uso de géneros como señal del porcentaje de compatibilidad.
- Fecha de captura y período de origen dentro de la relación usuario-artista.
- Una fórmula de matching más rica y exclusiones avanzadas de candidatos.
- Almacenamiento de objetos durable para soportar múltiples instancias del backend.
