# MusicMatch Frontend

## English

Angular 22.2.3 frontend with TypeScript 6.0.3, RxJS and STOMP client. The user interface is in Spanish. Use Node.js 24.22.0 LTS (`.nvmrc`) and npm 11.11.0; installation enforces the declared engines. The [local verification guide](../docs/local-verification.md) selects and verifies Node and npm separately for the current shell.

Run `npm ci`, `npm start` and `npm run build` from this directory. Frontend: `http://localhost:4200`; backend: `http://localhost:8080`. Tests: `npm test` (Vitest 4.1.12) and `npm run e2e` (Playwright with simulated APIs, without Spotify/SMTP/MySQL). Install the test browser when needed with `npx playwright install chromium`.

Playwright always starts its own frontend and does not reuse an existing server. If port 4200 is occupied, set `MUSICMATCH_E2E_PORT` to a free local port for the current shell before running E2E.

The application provides local/Spotify authentication, password recovery, onboarding, discovery/matching, paginated conversations, STOMP chat, reports/blocking, profile/avatar/preferences editing and administrator audit/invitations.

Architecture: `core` contains auth, HTTP/interceptor, guards, models and API/STOMP clients; `features` contains auth, onboarding, matching, chat, profile and administration; `shared` contains common visual elements.

The frontend calls MusicMatch only. The backend manages Spotify OAuth, music synchronization and session issuance. STOMP sends JWT authentication in the CONNECT frame.

See the [local verification guide (Spanish)](../docs/local-verification.md) for explicit coverage (`npm test -- --coverage`), unchanged build budgets and headless E2E. Tests mock API/WebSocket and the location sensor: they do not prove connected STOMP, GPS, MySQL or real Spotify/SMTP. The guide also covers the official npm CLI fallback and selecting the same Node for the E2E child server.

Private location needs explicit consent; status/revision, 720h UTC expiry and reciprocal 5/25/100/500km radii govern new matches. Withdrawal preserves previous chats/matches. Backend demo never seeds location/consent or substitutes OAuth: reset true can delete demo relationships with third parties and related chat data; false still rewrites profiles/passwords/preferences/bans. Removing the profile does not erase persisted data.

---

## Español

Frontend de MusicMatch construido con Angular 22.2.3 y TypeScript 6.0.3. La aplicación presenta una experiencia en español para descubrir compatibilidades musicales y mantener conversaciones privadas.

## Requisitos Y Ejecución

- Node.js 24.22.0 LTS, registrado en `.nvmrc`.
- npm 11.11.0; la instalación exige los engines declarados. La [guía local](../docs/local-verification.md) permite seleccionar y verificar Node y npm por separado para la consola actual.
- Backend MusicMatch disponible en `http://localhost:8080`.

```bash
npm ci
npm start
```

La aplicación queda disponible en `http://localhost:4200`. La compilación se genera con `npm run build`.

La [guía canónica por niveles](../docs/local-verification.md) incluye `npm test -- --coverage` (Vitest 4.1.12, mínimos80 explícitos), `npm run build` con budgets existentes y `npm run e2e` (Playwright headless con API/WS simulados, sin Spotify/SMTP/MySQL). Si hace falta instalar Chromium para las pruebas, ejecutar `npx playwright install chromium`. Si falta npm.cmd, la guía usa el entrypoint oficial npm con el Node seleccionado; el servidor hijo E2E usa ese mismo Node y la CLI Angular instalada.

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

La ubicación se solicita con consentimiento explícito y se conserva en la API privada separada del perfil; puede retirarse. El estado/revisión, TTL de 720h UTC y radios recíprocos 5/25/100/500km condicionan nuevas compatibilidades. Retirar ubicación no borra matches/chats previos. Los tests geográficos usan sensor ficticio: no GPS ni permisos físicos del dispositivo.

El perfil demo pertenece al backend, no crea consentimiento/ubicación ni un proveedor OAuth ficticio. Reset true puede borrar relaciones demo con terceros y chats/mensajes/reportes; false sigue reescribiendo perfiles, contraseñas, preferencias y bans. Retirar el perfil demo no borra lo persistido. Ver los límites completos en la guía; un E2E verde no acredita MySQL, Spotify, SMTP ni STOMP real conectado.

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
