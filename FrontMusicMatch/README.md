# MusicMatch Frontend

Frontend de MusicMatch construido con Angular 21. La aplicación presenta una experiencia en español para descubrir compatibilidades musicales y mantener conversaciones privadas.

## Requisitos Y Ejecución

- Node.js compatible con Angular 21.
- npm 11.
- Backend MusicMatch disponible en `http://localhost:8080`.

```bash
npm install
npm start
```

La aplicación queda disponible en `http://localhost:4200`. La compilación se genera con `npm run build`.

La verificación incluye `npm test` y `npm run e2e`.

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
