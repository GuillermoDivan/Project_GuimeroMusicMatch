# MusicMatch

[English](#english) · [Español](#español)

## English

### Architecture

```mermaid
flowchart TB
    location["Browser location"] -->|With permission| web["Angular"]
    web <-->|REST API| api["Java · Spring Boot"]
    web <-->|WebSocket · STOMP| api
    api <-->|JPA and SQL| db[(MySQL)]
    api <-->|OAuth 2.0 and Web API| spotify["Spotify"]
    api -->|SMTP| mail["Email server"]
    api <-->|Profile photos| files["File storage"]
```

### Angular

```text
frontend/src/app/
├── core/          API clients, authentication and routing guards
├── features/      Sign-in, onboarding, profiles, matching, chat and admin
├── shared/        Reusable components
├── app.config.ts  Application configuration
└── app.routes.ts  Routes
```

### Java

```text
backend/
├── src/main/
│   ├── java/com/guimero/musicmatch/
│   │   ├── application/     Business logic and services
│   │   ├── domain/          Entities, DTOs and interfaces
│   │   └── infrastructure/  Controllers, security and configuration
│   └── resources/           Application settings
├── src/test/                Automated tests
└── stored_procedures/       Music compatibility and distance filters
```

### Other technologies

- **Frontend** — TypeScript, RxJS and SCSS.
- **Backend** — Spring Security, JWT, Hibernate and OpenAPI.
- **Build and deployment** — Node.js, npm, Maven and Docker.
- **Testing** — JUnit, H2, JaCoCo, Vitest and Playwright.

## Español

### Arquitectura

```mermaid
flowchart TB
    location["Ubicación del navegador"] -->|Con permiso| web["Angular"]
    web <-->|API REST| api["Java · Spring Boot"]
    web <-->|WebSocket · STOMP| api
    api <-->|JPA y SQL| db[(MySQL)]
    api <-->|OAuth 2.0 y Web API| spotify["Spotify"]
    api -->|SMTP| mail["Servidor de correo"]
    api <-->|Fotos de perfil| files["Sistema de archivos"]
```

### Angular

```text
frontend/src/app/
├── core/          Clientes de API, autenticación y protección de rutas
├── features/      Acceso, primeros pasos, perfiles, matches, chat y administración
├── shared/        Componentes reutilizables
├── app.config.ts  Configuración de la aplicación
└── app.routes.ts  Rutas
```

### Java

```text
backend/
├── src/main/
│   ├── java/com/guimero/musicmatch/
│   │   ├── application/     Lógica de negocio y servicios
│   │   ├── domain/          Entidades, DTO e interfaces
│   │   └── infrastructure/  Controladores, seguridad y configuración
│   └── resources/           Configuración de la aplicación
├── src/test/                Pruebas automatizadas
└── stored_procedures/       Compatibilidad musical y filtros de distancia
```

### Otras tecnologías

- **Frontend** — TypeScript, RxJS y SCSS.
- **Backend** — Spring Security, JWT, Hibernate y OpenAPI.
- **Compilación y despliegue** — Node.js, npm, Maven y Docker.
- **Pruebas** — JUnit, H2, JaCoCo, Vitest y Playwright.
