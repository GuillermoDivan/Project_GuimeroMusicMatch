# MusicMatch

Nivel: **Spec canónico de producto**

Estado: **Vigente**

## Propósito

MusicMatch conecta personas a partir de sus gustos musicales y habilita conversaciones seguras entre perfiles compatibles.

## Capacidades del producto

- Identidad local y autenticación mediante Spotify OAuth.
- Perfil personal y perfil musical sincronizado.
- Onboarding y preferencias de compatibilidad.
- Matching musical basado inicialmente en artistas.
- Conversaciones privadas asociadas a matches.
- Bloqueos, reportes y moderación administrativa.
- Roles persistentes `USER` y `ADMIN`, con invitaciones administrativas de un solo uso.
- Gestión de imágenes, cuenta y reactivación.

## Decisiones canónicas

- Spotify autentica o vincula la cuenta; MusicMatch administra el perfil local y la sesión.
- Una cuenta local se registra y luego inicia sesión explícitamente.
- Una cuenta local debe vincular Spotify y completar preferencias antes de usar matching.
- La compatibilidad inicial usa Jaccard simétrico sobre artistas distintos.
- El ranking de artistas y los géneros no alteran el porcentaje inicial.
- Un match generado crea su conversación asociada.
- Un bloqueo impide el acceso de los participantes a la conversación.
- El historial bloqueado solo queda disponible para auditoría administrativa.
- Los reportes tienen estados de moderación compartidos entre backend y frontend.
- `ADMIN` solo accede a auditorías de mensajes y a la invitación de otros administradores.
- `USER` es el rol predeterminado del registro público.
- El primer `ADMIN` se crea manualmente en base de datos cuando el esquema esté listo; no existe bootstrap automático.
- `AGENTS.md` y los archivos `*.xlsx` son locales y no deben versionarse.

## Alcance actual

El baseline funcional aceptado reside en `develop`. Los detalles históricos MUMA-001 a MUMA-005 están archivados. Los únicos detalles funcionales abiertos se encuentran en `specs/details/`.

## Fuera de alcance canónico actual

- Verificación de propiedad del email.
- Ubicación y aplicación geográfica de la preferencia de distancia.
- Artistas seguidos, recomendaciones y períodos adicionales de Spotify.
