# MusicMatch Backend

Backend de MusicMatch, una aplicacion que busca compatibilidad entre personas a partir de sus gustos musicales y permite luego conversar mediante chat.

El proyecto conserva el backend original de ChatBeat, pero el nombre visible y la direccion del producto son MusicMatch.

## MVP

- Spotify como autenticacion principal, con registro e ingreso local alternativo.
- Vinculacion obligatoria con Spotify antes de acceder al matching.
- Creacion o recuperacion de un usuario local de MusicMatch.
- Perfil personal y musical.
- Preferencias de match.
- Matches basados inicialmente en artistas.
- Chat REST y WebSocket/STOMP.

## Spotify

El frontend no consume Spotify directamente. MusicMatch concentra el flujo OAuth y las llamadas a Spotify desde el backend.

### OAuth

1. El frontend redirige al usuario a `GET /oauth2/authorization/spotify`.
2. Spotify vuelve al backend en `/login/oauth2/code/spotify`.
3. El backend crea o recupera el usuario por `spotifyId`, sincroniza sus artistas principales y genera el JWT propio.
4. El backend redirige al frontend a `FRONTEND_URL/auth/callback#token=<JWT>&userId=<ID>`.

Las cuentas creadas localmente deben iniciar la vinculacion autenticada mediante `POST /users/spotify/link`. El backend guarda un intento firmado de corta duracion en una cookie `HttpOnly` y devuelve la ruta de autorizacion. El frontend navega entonces a esa ruta y el callback vincula Spotify a la misma cuenta local. Una coincidencia de email nunca vincula cuentas automaticamente.

La redirect URI configurada en Spotify debe coincidir exactamente con `SPOTIFY_REDIRECT_URI`, normalmente `http://localhost:8080/login/oauth2/code/spotify`.

### Endpoints utilizados

- `/v1/me`: complementa la autenticacion y permite crear o recuperar el usuario local.
- `/v1/me/top/artists?limit=50&time_range=long_term`: fuente principal del perfil musical del MVP.
- `/v1/search?type=artist`: busqueda manual de artistas para onboarding y seleccion posterior. Permite recuperar ID, nombre, imagen y enlace.

### Permisos actuales

```text
user-read-private user-read-email user-top-read
```

Estos permisos permiten leer el perfil basico, el email y los artistas principales del usuario. No se solicita `user-follow-read` en el MVP.

## Matching Musical

### Fuente inicial

Se utilizaran hasta 50 artistas principales de Spotify, usando solamente `long_term`. Se prioriza una afinidad historica y estable por sobre tendencias recientes.

No se utilizara el ranking de cada artista en la primera version. Compartir el mismo artista tendra el mismo valor aunque aparezca en posiciones diferentes. Esto evita que una coincidencia entre las posiciones 1 y 50 sea descartada artificialmente y mantiene el calculo simetrico.

### Formula propuesta

Para dos usuarios A y B:

```text
shared = cantidad de artistas presentes en A y B
union = cantidad de artistas distintos presentes en A o B
compatibility = 100 * shared / union
```

Esta es la similitud de Jaccard. Es simetrica: comparar A contra B produce el mismo resultado que comparar B contra A.

Si un usuario tiene menos de 50 artistas disponibles, se utiliza la cantidad real de artistas de ambos perfiles.

El uso de ranking, pesos, generos, distintos periodos y fechas de captura queda reservado para una etapa posterior.

## Out of Scope / Maybe Later

- `GET /v1/me/following?type=artist`: descartado para el MVP. Podra agregarse como senal secundaria porque representa una preferencia explicita, aunque no mide intensidad de escucha.
- `GET /v1/recommendations/available-genre-seeds`: descartado para el MVP. Mas adelante se podra usar como fuente auxiliar, pero se recomienda mantener un catalogo de generos normalizado por MusicMatch.
- Scope `user-follow-read`: no se solicita por ahora. Se incorporaria junto con el endpoint de artistas seguidos.
- Multiples periodos `short_term`, `medium_term` y `long_term`: descartados inicialmente para no perjudicar a usuarios con poca actividad reciente en Spotify.
- Ranking y pesos por posicion: descartados inicialmente por complejidad y por la asimetria que pueden producir.
- Generos en la formula de compatibilidad: quedan para una etapa posterior.
- Fecha de captura y periodo dentro de la relacion usuario-artista: no forman parte del modelo actual.
- Exclusiones avanzadas, bloqueo y refinamiento de la formula: se implementaran despues de validar el flujo basico.

## Swagger y JWT

Con el backend levantado:

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

Para probar endpoints protegidos:

1. `POST /users/register` crea el usuario local y devuelve `201` con `userId`, pero no autentica.
2. Ejecutar `POST /users/login` con ese email y contraseña.
3. Copiar el campo `token` de la respuesta, sin agregar `Bearer`.
4. Pulsar `Authorize` en Swagger.
5. Pegar el token y confirmar. Swagger agrega `Bearer` automaticamente.
6. Ejecutar los endpoints protegidos desde Swagger.

Para vincular Spotify a la cuenta local, ejecutar `POST /users/spotify/link` con el JWT. La respuesta instala una cookie `HttpOnly` breve y devuelve `{"authorizationPath":"/oauth2/authorization/spotify"}`. Desde un frontend en otro origen local, esta solicitud debe usar credenciales CORS.

El canal WebSocket/STOMP debe probarse con un cliente compatible.
