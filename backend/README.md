# MusicMatch API

[English](#english) · [Español](#español)

## English

[Local setup](../docs/local-verification.md#english) · [Architecture](../docs/architecture.md#english) · [Swagger UI](http://localhost:8080/swagger-ui.html)

### How matching works

Spotify supplies up to 50 top artists per profile. The compatibility score is the percentage of distinct artists across both profiles that they share (Jaccard index).

Both people must share their location and be within each other's preferred distance. Location expires after 30 days. Removing it preserves existing matches and chats.

### Tests and packaging

Run `.\mvnw.cmd verify` in this directory on Windows or `sh mvnw verify` on macOS and Linux. The default tests use H2. After packaging, run `docker build -t musicmatch-backend .` to build the Docker image.

Use the `demo` profile only with a disposable database. It overwrites demo accounts on startup and can delete related matches, messages and reports.

---

## Español

[Instalación local](../docs/local-verification.md#español) · [Arquitectura](../docs/architecture.md#español) · [Swagger UI](http://localhost:8080/swagger-ui.html)

### Cómo se calcula la compatibilidad

Spotify aporta hasta 50 artistas por perfil. El índice de Jaccard indica qué porcentaje de los artistas distintos entre ambos perfiles aparece en los dos.

Para crear un match, ambas personas deben compartir su ubicación y estar dentro del radio que eligió cada una. La ubicación caduca a los 30 días. Al retirarla se conservan los matches y chats anteriores.

### Pruebas y empaquetado

Desde esta carpeta, ejecuta `.\mvnw.cmd verify` en Windows o `sh mvnw verify` en macOS y Linux. Las pruebas usan H2 por defecto. Tras el empaquetado, ejecuta `docker build -t musicmatch-backend .` para crear la imagen de Docker.

Usa el perfil `demo` solo con una base descartable. Al iniciar, sobrescribe las cuentas de ejemplo y puede borrar matches, mensajes y reportes asociados.
