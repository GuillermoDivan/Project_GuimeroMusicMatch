# Detalle funcional · Rol ADMIN y auditoría

Spec canónico: `MUSICMATCH`
Referencia histórica: `MUMA-005`

Estado: **Implementado; bootstrap manual pendiente**

## Roles

- `USER` es el rol predeterminado y único del registro público.
- `ADMIN` es persistido en `User` y se transforma en autoridad `ROLE_ADMIN`.
- El cliente no puede elegir ni modificar su rol.
- El rol viaja en login, refresh y JWT.

## Invitación

- Un `ADMIN` autenticado puede invitar otro administrador mediante un endpoint protegido.
- La invitación se vincula a un email específico.
- El token se almacena únicamente como hash.
- El token vence y solo puede utilizarse una vez.
- La aceptación solicita nombre y contraseña, pero no Spotify ni preferencias.
- La cuenta creada no genera matches, chats ni onboarding.
- El correo utiliza el `JavaMailSender` existente y un enlace frontend oculto.
- La aceptación no inicia sesión automáticamente.

## Acceso ADMIN

- Puede consultar reportes y estados de moderación.
- Puede modificar el estado de un reporte.
- Puede consultar historial de conversaciones para auditoría.
- Puede invitar administradores.
- No puede vincular Spotify.
- No puede acceder a onboarding, preferencias, matches, perfil de usuario común ni chat participante.
- No puede enviar o suscribirse a mensajes como participante.

## Acceso USER

- Puede utilizar las funciones normales de MusicMatch.
- No puede consultar endpoints administrativos.
- No puede aceptar una invitación sin un token válido.

## Bootstrap inicial

- No se implementa bootstrap automático.
- Una vez disponible la base, se deben asignar `USER` a los usuarios existentes.
- El primer registro `ADMIN` se inserta manualmente en la base de datos con una contraseña BCrypt.
- La identidad, email y contraseña del primer administrador no se guardan en el repositorio.

## Criterio de cierre

El detalle funcional se cierra cuando se inserte el primer `ADMIN` manual y pueda iniciar sesión para acceder a auditorías.

Tests, documentación y deploy no son condiciones de cierre.
