# MusicMatch · Frontend

Frontend standalone de MusicMatch construido con Angular 21. La aplicación está en español y usa el backend local en `http://localhost:8080`.

## Requisitos

- Node.js compatible con Angular 21
- npm 11
- Backend MusicMatch ejecutándose en el puerto `8080`

## Comandos

```bash
npm install
npm start
npm test -- --watch=false
npm run build
```

El servidor de desarrollo se abre en `http://localhost:4200`. La compilación de producción se genera en `dist/music-match`.

## Flujo de autenticación

- La entrada principal navega al OAuth del backend en `http://localhost:8080/oauth2/authorization/spotify`.
- `/` es la landing pública con Spotify como acción principal y accesos locales secundarios.
- `/auth/callback` consume `#token=<JWT>&userId=<ID>` o `#error=<code>`, elimina el fragmento de la URL y dirige al onboarding cuando la autenticación es válida.
- El registro local envía `POST /users/register` y, al completarse, inicia sesión automáticamente con `POST /users/login`.
- El login local usa `POST /users/login`.
- La sesión se conserva solo durante la pestaña mediante `sessionStorage`; no se interpreta el JWT ni se consulta un endpoint de perfil.
- `/onboarding` está protegido y permite iniciar `POST /users/spotify/link` para vincular una cuenta local con Spotify.

La URL central del backend se encuentra temporalmente en `src/app/core/config/app-environment.ts`.

## Arquitectura

- `core/auth`: cliente de autenticación, sesión y traducción de errores.
- `core/http`: interceptor Bearer y limpieza de sesión ante respuestas 401.
- `core/guards`: guards de sesión y visitante.
- `core/models` y `core/config`: contratos API tipados y configuración local.
- `features/auth`: login, registro y callback OAuth cargados de forma diferida.
- `features/onboarding`: pantalla protegida preparada para la siguiente etapa.
- `shared`: marca, composición visual común y pantalla 404.
