# MusicMatch

[English](#english) · [Español](#español)

## English

Use JDK 26, Node.js 24.22.0, npm 11.11.0 and MySQL 8.

### First run

1. Create the `musicmatch` database in MySQL. Use an account that can create tables and routines.
2. Copy [backend/.env.example](../backend/.env.example) to `backend/.env`. Set `DB_USERNAME` and `DB_PASSWORD`. Keep the UTC settings in `DB_URL`.
3. Generate `JWT_SECRET` with `node -p "require('crypto').randomBytes(32).toString('base64')"` and paste the result into `.env`.
4. For Spotify, set `SPOTIFY_CLIENT_ID`, `SPOTIFY_CLIENT_SECRET` and the exact `SPOTIFY_REDIRECT_URI` registered with Spotify. For email, set `MAIL_USERNAME` and `MAIL_PASSWORD` to your Gmail address and app password.

### Start the app

1. In `backend/`, run `.\mvnw.cmd spring-boot:run` on Windows or `sh mvnw spring-boot:run` on macOS and Linux.
2. **First run only.** Once Spring creates the tables, run [AlgorithmMatches.sql](../backend/stored_procedures/AlgorithmMatches.sql) in the `musicmatch` database.
3. In a second terminal, open `frontend/`, run `npm ci` to install dependencies, then `npm start`.

Open [http://localhost:4200](http://localhost:4200).

---

## Español

Usa JDK 26, Node.js 24.22.0, npm 11.11.0 y MySQL 8.

### Configuración inicial

1. Crea la base `musicmatch` en MySQL. Usa una cuenta con permisos para crear tablas y rutinas.
2. Copia [backend/.env.example](../backend/.env.example) a `backend/.env`. Completa `DB_USERNAME` y `DB_PASSWORD`. Conserva las opciones UTC de `DB_URL`.
3. Genera `JWT_SECRET` con `node -p "require('crypto').randomBytes(32).toString('base64')"` y pega el resultado en `.env`.
4. Completa `SPOTIFY_CLIENT_ID` y `SPOTIFY_CLIENT_SECRET`. En `SPOTIFY_REDIRECT_URI`, usa la URL de redirección registrada en Spotify. Para el correo, usa tu dirección de Gmail en `MAIL_USERNAME` y una contraseña de aplicación en `MAIL_PASSWORD`.

### Arranque

1. En `backend/`, ejecuta `.\mvnw.cmd spring-boot:run` en Windows o `sh mvnw spring-boot:run` en macOS y Linux.
2. **Solo la primera vez.** Cuando Spring cree las tablas, ejecuta [AlgorithmMatches.sql](../backend/stored_procedures/AlgorithmMatches.sql) en la base `musicmatch`.
3. En otra terminal, entra en `frontend/`, instala las dependencias con `npm ci` y ejecuta `npm start`.

Abre [http://localhost:4200](http://localhost:4200).
