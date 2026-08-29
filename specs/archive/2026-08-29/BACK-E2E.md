# BACK-E2E

Tipo: **Spec de calidad**

Estado: **Archivada**

## Alcance completado

- Contratos REST de registro, login, refresh y logout.
- Contratos REST de recuperación de contraseña.
- Contratos REST de invitación ADMIN.
- Superficie de endpoints y exclusión de rutas obsoletas de chat, matching y directorio.

## Verificación

- `ControllerSurfaceTest`: 4 tests passed.
- Los escenarios usan MockMvc con servicios simulados y no requieren Spotify, SMTP ni MySQL.
