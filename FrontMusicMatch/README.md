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
npm run build
npm test
npm run e2e
```

El servidor de desarrollo se abre en `http://localhost:4200`. La compilación de producción se genera en `dist/music-match`.

## Flujo de autenticación

- La entrada principal navega al OAuth del backend en `http://localhost:8080/oauth2/authorization/spotify`.
- `/` es la landing pública con Spotify como acción principal y accesos locales secundarios.
- `/auth/callback` consume `#token=<JWT>&refresh=<REFRESH>&userId=<ID>` o `#error=<code>`, elimina el fragmento de la URL y dirige al onboarding cuando la autenticación es válida.
- El registro local envía `POST /users/register` y, al completarse, redirige al login. El usuario inicia sesión explícitamente con `POST /users/login`.
- El login local usa `POST /users/login` y recibe access, refresh token y rol.
- La sesión se conserva en `localStorage`; el interceptor rota el refresh token ante un `401` y reintenta la solicitud original.
- El logout revoca el refresh token en `POST /users/logout` y limpia la sesión local.
- `/auth/forgot-password` solicita recuperación por email y `/auth/reset-password` consume el enlace recibido.
- `/auth/admin-invitation` solo se abre desde un enlace de invitación administrativa y no requiere Spotify.
- Las cuentas `ADMIN` son redirigidas al área oculta de auditorías; las cuentas `USER` continúan por onboarding.
- `/onboarding` está protegido y permite iniciar `POST /users/spotify/link` para vincular una cuenta local con Spotify. El matching permanece bloqueado hasta completar la vinculación y las preferencias.

La URL central del backend se encuentra temporalmente en `src/app/core/config/app-environment.ts`.

`npm test` ejecuta las pruebas unitarias y de componentes con Vitest. `npm run e2e` ejecuta Playwright con la API simulada; la primera ejecución puede requerir `npx playwright install chromium`.

## Arquitectura

- `core/auth`: cliente de autenticación, sesión y traducción de errores.
- `core/http`: interceptor Bearer y limpieza de sesión ante respuestas 401.
- `core/guards`: guards de sesión y visitante.
- `core/models` y `core/config`: contratos API tipados y configuración local.
- `features/auth`: login, registro y callback OAuth cargados de forma diferida.
- `features/onboarding`: vinculación de Spotify, perfil inicial y preferencias.
- `features/matching`: descubrimiento, detalle y acciones del match.
- `features/chat`: bandeja paginada, historial cronológico, STOMP autenticado, envío optimista, reportes y bloqueo.
- `features/profile`: edición del perfil, preferencias, avatar, Spotify, bloqueados y desactivación.
- `shared`: marca, composición visual común y pantalla 404.
