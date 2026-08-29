# FRONT-E2E

Tipo: **Spec de calidad**

Estado: **Archivada**

## Alcance completado

- Landing y registro local sin crear sesión.
- Login local exitoso y rechazado.
- Recuperación de contraseña sin revelar existencia de cuenta.
- Aceptación de invitación administrativa simulada.

## Verificación

- `npm run e2e`: 6 tests passed.
- Playwright usa respuestas API simuladas y no requiere Spotify, SMTP ni MySQL.
