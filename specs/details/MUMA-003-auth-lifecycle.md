# Detalle funcional · Ciclo de autenticación

Spec canónico: `MUSICMATCH`
Referencia histórica: `MUMA-003`

Estado: **Implementado; rate limiting provisional**

## Cubierto actualmente

- El backend valida el formato del email mediante `@Valid` y `@Email`.
- El registro normaliza el email y rechaza duplicados.
- El logout elimina la sesión local del frontend.
- La API es stateless y el JWT expira según su configuración vigente.
- Una respuesta `401` limpia la sesión y redirige al login.
- El access token dura 2 horas por defecto.
- El refresh token dura 48 horas por defecto.
- Los JWT incluyen `type`, `jti` y `userId`.
- El refresh solo acepta tokens tipados como `refresh`.
- Cada refresh consume el token anterior y emite uno nuevo.
- Logout revoca el refresh token recibido y es idempotente.
- Los refresh activos se mantienen en memoria, igual que en CRM.
- El frontend conserva access y refresh en `localStorage`.
- El interceptor intenta refresh ante un `401` y reenvía la solicitud original.
- El refresh inválido fuerza logout local y vuelve al login.
- La recuperación acepta solicitudes públicas, responde `202` sin revelar si el email existe y envía un enlace simple por correo.
- El enlace de recuperación usa un token hash de un solo uso con vencimiento predeterminado de 1 hora.
- El cambio de contraseña invalida los refresh tokens activos del usuario.
- La respuesta de refresh inválida es `401`, no error interno.
- El rate limiting predeterminado es de 10 logins por minuto, 5 registros por hora, 20 refresh por minuto y 5 operaciones de recuperación por hora por IP.

## Diferencias aprobadas respecto de CRM

- No se incluye `role` en los JWT porque MusicMatch no tiene un rol de usuario equivalente en este flujo.
- No se incluye `userUpdatedAt` porque el modelo MusicMatch no tiene ese campo.
- No se modificó la lógica de autenticación ni sincronización de Spotify; solo se transporta el refresh necesario en el callback OAuth.

## Pendiente para otra ocasión

- Comparación final con nuevas versiones de GuimeroCMR, si cambia su ciclo de tokens.
- Verificación de propiedad del buzón, solo si se incorpora como requisito.

El rate limiting de autenticación está implementado con límites configurables en memoria y queda sujeto a revisión posterior.

## Criterio de cierre

El alcance actual está cerrado. Los pendientes futuros no reabren el alcance histórico de MUMA-003.

Tests, documentación y deploy no son condiciones de cierre.
