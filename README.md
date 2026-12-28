# MusicMatch

[English](#english) · [Español](#español)

## English

**Meet people who share your taste in music.**

[Watch the demo](https://youtu.be/lseHFM8hGVA) · [Local setup](docs/local-verification.md#english) · [Architecture](docs/architecture.md#english)

### Walkthrough

1. **Connect Spotify** to build your profile with your top artists.
2. **Set your preferences** for age, distance and the kind of connection you want.
3. **Find people** who share your taste in music. If your list has 4 artists and the other person's list contains only 3 of those 4, you're a 75% match.
4. **Chat privately** with your matches in real time.

### Technologies

| Area | Tools |
| --- | --- |
| [Frontend](frontend/) | Angular 22.2.3 · TypeScript 6.0.3 · RxJS |
| [Backend](backend/) | Java 26 · Spring Boot 4.1.1 · JPA · MySQL |
| Access | Spring Security · JWT · Spotify OAuth 2.0 |
| Real-time chat | WebSocket · STOMP |
| Tests | JUnit · H2 · JaCoCo · Vitest · Playwright |

### Screenshots

![Discovery screen with two profiles and their shared musical tastes.](docs/images/musicmatch-discovery.png)

<details>
<summary>View more screenshots</summary>

![Local registration form.](docs/images/musicmatch-registration.png)

![Profile setup with image choices and example details.](docs/images/musicmatch-onboarding.png)

![Spotify linking prompt in first steps.](docs/images/musicmatch-spotify.png)

![Private conversation with Lucía about favorite music.](docs/images/musicmatch-chat.png)

![Profile screen with personal details, private location and connection preferences.](docs/images/musicmatch-profile.png)

![Moderation screen with a sample report and its status in Spanish.](docs/images/musicmatch-moderation.png)

</details>

### Authorship and terms

Copyright 2026 GuillermoDivan applies **only to the author's own contributions**.

---

## Español

**Conoce personas que comparten tus gustos musicales.**

[Ver la demo](https://youtu.be/V6tL8e5voBc) · [Instalación local](docs/local-verification.md#español) · [Arquitectura](docs/architecture.md#español)

### Recorrido

1. **Vincula Spotify** para crear tu perfil con los artistas que más escuchas.
2. **Elige tus preferencias** de edad, distancia y tipo de relación.
3. **Descubre personas** que comparten tus gustos musicales. Si tu lista tiene 4 artistas y la otra incluye únicamente a 3 de esos 4, la compatibilidad musical es del 75 %.
4. **Chatea en privado** con tus matches en tiempo real.

### Tecnologías

| Área | Herramientas |
| --- | --- |
| [Frontend](frontend/) | Angular 22.2.3 · TypeScript 6.0.3 · RxJS |
| [Backend](backend/) | Java 26 · Spring Boot 4.1.1 · JPA · MySQL |
| Acceso | Spring Security · JWT · Spotify OAuth 2.0 |
| Chat en tiempo real | WebSocket · STOMP |
| Pruebas | JUnit · H2 · JaCoCo · Vitest · Playwright |

### Capturas

![Descubrimiento con dos perfiles y sus gustos musicales compartidos.](docs/images/musicmatch-discovery.png)

<details>
<summary>Ver más capturas</summary>

![Formulario de registro local.](docs/images/musicmatch-registration.png)

![Primeros pasos con opciones de imagen y datos de ejemplo.](docs/images/musicmatch-onboarding.png)

![Pantalla para vincular Spotify durante los primeros pasos.](docs/images/musicmatch-spotify.png)

![Conversación privada con Lucía sobre música favorita.](docs/images/musicmatch-chat.png)

![Perfil con datos personales, ubicación privada y preferencias de conexión.](docs/images/musicmatch-profile.png)

![Pantalla de moderación con un reporte de ejemplo y su estado en español.](docs/images/musicmatch-moderation.png)

</details>

### Autoría y términos

Copyright 2026 GuillermoDivan se aplica **sólo a sus aportaciones propias**.
