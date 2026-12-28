# MusicMatch Frontend

[English](#english) · [Español](#español)

## English

[Local setup](../docs/local-verification.md#english) · [Architecture](../docs/architecture.md#english)

Run these commands from `frontend/`.

| Task | Command |
| --- | --- |
| Unit tests with coverage | `npm test -- --coverage` |
| Browser tests with a simulated API | `npm run e2e` |
| Production build | `npm run build` |

Install Chromium with `npx playwright install chromium` before the first browser test. If port 4200 is busy, set `MUSICMATCH_E2E_PORT` to a free port.

---

## Español

[Instalación local](../docs/local-verification.md#español) · [Arquitectura](../docs/architecture.md#español)

Ejecuta estos comandos desde `frontend/`.

| Tarea | Comando |
| --- | --- |
| Pruebas unitarias con cobertura | `npm test -- --coverage` |
| Pruebas de navegador con API simulada | `npm run e2e` |
| Compilación para producción | `npm run build` |

Antes de la primera prueba de navegador, instala Chromium con `npx playwright install chromium`. Si el puerto 4200 está ocupado, asigna un puerto libre a `MUSICMATCH_E2E_PORT`.
