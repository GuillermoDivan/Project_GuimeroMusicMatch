# MusicMatch Frontend

## English

Angular 22.2.3 frontend with TypeScript 6.0.3, RxJS and STOMP client. The user interface is in Spanish. Use Node.js 24.22.0 LTS (`.nvmrc`) and npm 11.11.0; installation enforces the declared engines.

Run `npm ci`, `npm start` and `npm run build` from this directory. Frontend: `http://localhost:4200`; backend: `http://localhost:8080`. Tests: `npm test` (Vitest 4.1.11) and `npm run e2e` (Playwright with simulated APIs, without Spotify/SMTP/MySQL). Install the test browser when needed with `npx playwright install chromium`.

Playwright always starts its own frontend and does not reuse an existing server. If port 4200 is occupied, set `MUSICMATCH_E2E_PORT` to a free local port for the current shell before running E2E.

The application provides local/Spotify authentication, password recovery, onboarding, discovery/matching, paginated conversations, STOMP chat, reports/blocking, profile/avatar/preferences editing and administrator audit/invitations.

Architecture: `core` contains auth, HTTP/interceptor, guards, models and API/STOMP clients; `features` contains auth, onboarding, matching, chat, profile and administration; `shared` contains common visual elements.

The frontend calls MusicMatch only. The backend manages Spotify OAuth, music synchronization and session issuance. STOMP sends JWT authentication in the CONNECT frame.

---

## Español

Frontend de MusicMatch construido con Angular 22.2.3 y TypeScript 6.0.3. La aplicación presenta una experiencia en español para descubrir compatibilidades musicales y mantener conversaciones privadas.

## Requisitos Y Ejecución

- Node.js 24.22.0 LTS, registrado en `.nvmrc`.
- npm 11.11.0; la instalación exige los engines declarados.
- Backend MusicMatch disponible en `http://localhost:8080`.

```bash
npm ci
npm start
```

La aplicación queda disponible en `http://localhost:4200`. La compilación se genera con `npm run build`.

La verificación incluye `npm test` (Vitest 4.1.11) y `npm run e2e` (Playwright con API simulada, sin Spotify/SMTP/MySQL). Si hace falta instalar Chromium para las pruebas, ejecutar `npx playwright install chromium`.

Playwright siempre inicia su propio frontend y no reutiliza servidores existentes. Si el puerto 4200 está ocupado, definir `MUSICMATCH_E2E_PORT` con un puerto local libre en la consola actual antes de ejecutar E2E.

## Experiencia

- Landing pública con autenticación local y Spotify.
- Registro, login, refresh de sesión y recuperación de contraseña.
- Onboarding de perfil, preferencias y vinculación musical.
- Descubrimiento de matches con porcentaje y contexto de compatibilidad.
- Detalle de perfiles compatibles y acciones de cierre o bloqueo.
- Bandeja de conversaciones e historial cronológico paginado.
- Chat STOMP con envío optimista, estados de entrega, lectura y reconexión.
- Reporte de mensajes y bloqueo desde la conversación.
- Edición de perfil, avatar, preferencias, Spotify, bloqueados y cuenta.
- Área ADMIN para reportes, auditoría e invitaciones administrativas.

## Arquitectura Frontend

- `core/auth`: sesión, autenticación y ciclo de tokens.
- `core/http`: interceptor Bearer y tratamiento de reautenticación.
- `core/guards`: protección de rutas de usuario y administración.
- `core/models`: contratos API tipados.
- `core/api`: clientes HTTP y cliente STOMP.
- `features/auth`: landing, registro, login, callback OAuth y recuperación.
- `features/onboarding`: perfil inicial, Spotify y preferencias.
- `features/matching`: descubrimiento, detalle y acciones del match.
- `features/chat`: bandeja, historial, tiempo real, reportes y bloqueo.
- `features/profile`: edición, preferencias, avatar, Spotify y cuenta.
- `features/admin`: moderación y auditoría.
- `shared`: marca y componentes visuales compartidos.

## Contratos De Integración

Angular consume exclusivamente los endpoints de MusicMatch. Spotify no se invoca desde el navegador: el backend gestiona OAuth, sincroniza los datos musicales y emite la sesión de la aplicación.

La mensajería utiliza STOMP sobre WebSocket con el JWT en el frame de conexión. Los contratos HTTP y los modelos TypeScript mantienen una correspondencia explícita con el backend.
