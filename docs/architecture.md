# Arquitectura y decisiones técnicas

Registro retrospectivo: **21 de octubre de 2026**. Describe el código existente,
no una arquitectura propuesta ni la fecha original de sus decisiones. No atribuye
su autoría a una persona. Las alternativas y razones interpretadas se rotulan
como reconstrucción, no como testimonios históricos.

[Mapa de fronteras](#mapa-de-fronteras) · [Spotify](#adr-1-spotify-y-vinculación-explícita) ·
[Ubicación privada](#adr-2-ubicación-privada-con-revisión-y-caducidad) ·
[Transacción por par](#adr-3-generación-con-transacción-por-par) ·
[Score y elegibilidad](#score-musical-y-elegibilidad) · [Chat](#chat-rest-y-stomp) ·
[Fuentes y pruebas](#mapa-de-afirmaciones-a-fuentes-y-pruebas)

Para preparar o ejecutar el proyecto, usar la [guía de verificación local](local-verification.md).
Aquí se explican contratos; no se necesita iniciar la aplicación para leerlos.

## Mapa de fronteras

Angular organiza `core`, `shared` y features; Spring separa paquetes de dominio,
aplicación e infraestructura. Es una descripción de organización y flujos, no
una afirmación de arquitectura hexagonal estricta. Los manifiestos de
[backend](../backend/pom.xml) y [frontend](../frontend/package.json) son la fuente
de versiones, dependencias y gates; los nombres de carpetas no demuestran aislamiento.

![Mapa estático: Angular usa REST y STOMP de MusicMatch; el backend gestiona Spotify, correo y MySQL. El punto privado queda fuera del perfil; cada par confirma match y chat. El sensor consentido y los dobles E2E están separados.](images/architecture.svg)

El SVG es una instantánea estática del siguiente fuente Mermaid. Puede abrirse
a tamaño natural para ampliar sus etiquetas, especialmente en móvil; la
explicación textual posterior no depende de leer la imagen. No es una vista en
vivo, animación ni captura del despliegue.

```mermaid
flowchart TB
    accTitle: Fronteras de MusicMatch
    accDescr: Angular consume REST y STOMP. El sensor requiere acción explícita. Spring gestiona Spotify y SMTP y guarda en MySQL. Ubicación privada y transacciones por par son límites distintos. E2E usa dobles, no proveedores reales.
    subgraph browser["Navegador"]
        sensor["Geolocalización: una lectura consentida"]
        ui["Angular: perfil, matching y chat"]
        sensor --> ui
    end
    subgraph backend["Backend Spring"]
        rest["REST: JWT y autorización"]
        ws["STOMP: CONNECT con JWT; no ADMIN"]
        auth["OAuth y vínculo explícito Spotify"]
        location["Ubicación: owner USER, revisión / ETag"]
        generation["Generación: NEVER; precheck COMMIT"]
        pair["Por par: REQUIRES_NEW, READ_COMMITTED"]
        chat["Chat: membresía activa"]
        mail["Recuperación / invitaciones: correo"]
        rest --> auth
        rest --> location
        rest --> generation
        rest --> chat
        rest --> mail
        ws -->|SEND / SUBSCRIBE autorizados| chat
        generation -->|cada candidato| pair
    end
    db[("MySQL: perfiles, artistas, matches, chats; punto privado")]
    subgraph providers["Proveedores externos"]
        spotify["Spotify: UI OAuth y API"]
        smtp["Servidor SMTP"]
    end
    simulated["E2E: API / WS y sensor simulados; no GPS ni proveedores reales"]
    ui -->|REST MusicMatch| rest
    ui <-->|STOMP| ws
    ui -.->|redirección a UI OAuth| spotify
    auth -->|OAuth y API desde backend| spotify
    mail --> smtp
    location -->|punto TTL 720h; reloj UTC BD| db
    generation -->|prefiltro SQL tras precheck| db
    pair -->|locks ASC; recheck; MATCH + CHAT atómicos| db
    chat --> db
    auth --> db
    simulated -.->|dobles de prueba para Angular| ui
```

El navegador navega a la UI OAuth del proveedor; **backend-only** se refiere a
secretos, intercambio OAuth y llamadas a la API Spotify, no a prohibir esa
redirección. El sensor del navegador no es un servicio de mapas del backend.
La REST privada de ubicación devuelve estado/fechas y ETag, nunca el punto,
ni siquiera al propietario. REST de perfiles usa DTOs sin coordenadas.
STOMP autentica CONNECT y verifica destinos y membresía en operaciones de chat.
El nodo E2E representa dobles de prueba, no una conexión real a esas fronteras.

## ADR-1: Spotify y vinculación explícita

**Fecha de registro retrospectivo:** 2026-10-21; fecha original y autor de la
decisión no establecidos aquí.

- **Problema:** distinguir una identidad Spotify de una cuenta local existente
  sin unirlas sólo por coincidir el correo, y delimitar acceso al proveedor.
- **Solución observada:** [SpotifyAccountService](../backend/src/main/java/com/guimero/musicmatch/application/helpers/spotify/SpotifyAccountService.java)
  busca por `spotifyId`; una colisión de email sin vínculo devuelve
  `spotify_link_required`. Vincular requiere una intención explícita autenticada,
  firmada y caducable mediante
  [SpotifyLinkIntentService](../backend/src/main/java/com/guimero/musicmatch/infrastructure/security/SpotifyLinkIntentService.java).
  El [handler OAuth](../backend/src/main/java/com/guimero/musicmatch/infrastructure/security/SpotifyOAuthSuccessHandler.java)
  obtiene hasta 50 artistas `long_term` desde el backend y emite la sesión
  MusicMatch. Angular [solicita el vínculo](../frontend/src/app/core/auth/api/auth-api.service.ts),
  no recibe secretos ni hace esas llamadas a la API Spotify.
- **Alternativas reconstruidas, no historia confirmada:** token del proveedor
  manejado por Angular; unión automática por email; omitir vinculación local.
- **Razón observable e interpretación:** el rechazo explícito de colisiones y
  la validación de ownership están en código y tests. Interpretación del diseño:
  separar autenticación del proveedor de consentimiento para vincular reduce
  uniones de cuenta ambiguas y concentra integración/secretos en el servidor.
- **Trade-offs y límites:** requiere backend, configuración OAuth y proveedor
  disponible para el recorrido conectado; no constituye un modo offline.
  Redirigir a Spotify es legítimo. Los tokens de sesión MusicMatch no son los
  tokens Spotify. Los tests con mapas de perfil no prueban OAuth real ni la
  disponibilidad o los permisos de una cuenta del proveedor.
- **Pruebas fuente:** [SpotifyAccountServiceTest](../backend/src/test/java/com/guimero/musicmatch/application/helpers/spotify/SpotifyAccountServiceTest.java)
  (`loginOrCreateRejectsEmailCollisionAndInactiveSpotifyAccount`,
  `linkRejectsInvalidOwnershipStates`) y
  [SpotifyLinkIntentServiceTest](../backend/src/test/java/com/guimero/musicmatch/infrastructure/security/SpotifyLinkIntentServiceTest.java)
  (intención explícita, falsificación y caducidad).

## ADR-2: Ubicación privada con revisión y caducidad

**Fecha de registro retrospectivo:** 2026-10-21; sin atribución de autor ni fecha
original de decisión.

- **Problema:** habilitar elegibilidad geográfica sin convertir coordenadas en
  parte del perfil ni aceptar una captura obsoleta después de retirar o renovar.
- **Solución observada:** [LocationController](../backend/src/main/java/com/guimero/musicmatch/infrastructure/controllers/LocationController.java)
  expone `GET/PUT/DELETE /users/{userId}/location` sólo al propietario USER activo;
  ADMIN y terceros no acceden. GET devuelve `available`, `receivedAt`,
  `expiresAt` y un ETag fuerte privado, **no coordenadas**. PUT acepta sólo
  `latitude`, `longitude`, `consent: true` y exige la revisión concreta en
  `If-Match`: 428 si falta, 412 si quedó obsoleta. DELETE es idempotente.
  Las respuestas llevan `no-store`.
- **Revisión y tiempo:** [LocationService](../backend/src/main/java/com/guimero/musicmatch/application/helpers/location/LocationService.java)
  serializa mediante el ancla User y rota la revisión al reemplazar, retirar o
  normalizar un punto vencido. [LocationInput](../backend/src/main/java/com/guimero/musicmatch/application/helpers/location/LocationInput.java)
  valida y redondea a cuatro decimales HALF_UP. Se conserva sólo el último punto,
  con TTL exacto de **720 horas**, no un mes de calendario: `receivedAt <= ahora < expiresAt`.
  [LocationConfiguration](../backend/src/main/java/com/guimero/musicmatch/application/helpers/location/LocationConfiguration.java)
  usa [DatabaseLocationClock](../backend/src/main/java/com/guimero/musicmatch/application/helpers/location/DatabaseLocationClock.java),
  autoridad UTC de BD compartida con el SQL; no `Clock.systemUTC()` del host.
  [LocationCleanup](../backend/src/main/java/com/guimero/musicmatch/application/helpers/location/LocationCleanup.java)
  limpia al arrancar y en ciclos de 60 segundos; caducar ya impide elegibilidad,
  aunque el siguiente barrido físico no haya ocurrido. Retirada y desactivación
  borran el punto del almacén activo, no garantizan borrar backups/binlogs.
- **Frontera frontend:** el [control de ubicación](../frontend/src/app/shared/location/location-control.component.ts)
  no captura al abrir la vista: una acción consentida hace GET, una lectura
  puntual del sensor y PUT con ese ETag. Conflicto o fallo exige nueva acción,
  sin replay automático. El punto no entra en
  [UserReadDto](../backend/src/main/java/com/guimero/musicmatch/domain/dtos/user/UserReadDto.java),
  tampoco mediante usuarios anidados en match/chat/auditoría. Retirar ubicación
  no elimina relaciones previas. No hay consentimiento automático de demo.
- **Alternativas reconstruidas:** guardar coordenadas en el perfil público;
  seguimiento continuo; aceptar actualizaciones sin revisión; confiar en el
  reloj del navegador o del host para vigencia.
- **Razón observable e interpretación:** DTO, ETag y consultas temporales son
  verificables. Interpretación: separar punto/estado/perfil limita exposición y
  hace que una operación concurrente vieja no renueve un consentimiento retirado.
- **Trade-offs y límites:** necesita lectura explícita para nuevos matches;
  cuantizar puede cambiar elegibilidad cerca del borde. Una lectura del navegador
  no acredita presencia física. Sin punto vigente o radio se impide generación,
  no el acceso a matches/chats anteriores. No se publican distancias exactas.
- **Pruebas fuente:** [LocationIntegrationTest](../backend/src/test/java/com/guimero/musicmatch/LocationIntegrationTest.java)
  (`realHttpOwnershipPrivateResponsesAndCors`, caducidad, barrido y carreras),
  [DatabaseLocationClockTest](../backend/src/test/java/com/guimero/musicmatch/application/helpers/location/DatabaseLocationClockTest.java),
  [GeographicMySqlIntegrationTest](../backend/src/test/java/com/guimero/musicmatch/GeographicMySqlIntegrationTest.java)
  (`exact720HoursUsesSameDatabaseAuthorityInServiceAndSql`) y
  [geography.spec.ts](../frontend/e2e/geography.spec.ts) con sensor simulado.

## ADR-3: Generación con transacción por par

**Fecha de registro retrospectivo:** 2026-10-21; no establece autor ni fecha
histórica de la decisión.

- **Problema:** el prefiltro puede quedar obsoleto mientras otra operación
  retira ubicación, desactiva una cuenta o cambia radios; dos generaciones
  inversas pueden competir por el mismo par.
- **Solución observada:** [MatchAlgorithmServiceImpl](../backend/src/main/java/com/guimero/musicmatch/application/implementations/MatchAlgorithmServiceImpl.java)
  es un orquestador `Propagation.NEVER`, no una transacción envolvente. El
  precheck `locations.get` confirma su limpieza/revisión y libera locks **antes**
  de seleccionar candidatos mediante `generateAlgorithm` SQL. Su resultado es
  un prefiltro, no una reserva ni snapshot transaccional de todo el lote.
  Cada llamada al proxy de [GeographicPairService](../backend/src/main/java/com/guimero/musicmatch/application/helpers/location/GeographicPairService.java)
  abre `REQUIRES_NEW`, `READ_COMMITTED`, adquiere locks pesimistas User por ID
  ascendente, comprueba existencia bidireccional y reevalúa `geo_eligible` con
  estado actual y UTC de BD tras esperar. Sólo entonces
  [MatchServiceImpl](../backend/src/main/java/com/guimero/musicmatch/application/implementations/MatchServiceImpl.java)
  crea match y chat dentro de **la misma transacción de ese par**.
- **Error parcial y reintento:** si falla un par posterior, la petición puede
  devolver error conservando pares/chats ya confirmados. El cliente puede
  recuperarlos mediante GET paginado de matches y reintentar generación;
  exclusión SQL y comprobación bajo locks evitan recrear pares en ambos sentidos.
  No hay promesa de atomicidad global del lote, compensación saga ni outbox.
- **Alternativas reconstruidas:** una sola transacción para todo el lote;
  confiar sólo en el prefiltro; tomar locks sin orden común; compensar pares ya
  creados. No se afirma que fueran propuestas históricas.
- **Razón observable e interpretación:** anotaciones, orden de locks y recheck
  están en código. Interpretación: acotar contención y consistencia a cada par
  permite confirmar progreso sin retener el lock del precheck durante todo el
  recorrido. El test con fallo de inserción posterior hace observable el coste.
- **Trade-offs y límites:** el consumidor debe tratar un error como resultado
  potencialmente parcial, no como rollback de todo. El recheck es de geografía
  y existencia, no un recálculo global de score/preferencias. Se depende de
  rutinas SQL instaladas y de semántica transaccional/locks de MySQL; H2 o mocks
  solos no prueban concurrencia InnoDB.
- **Pruebas fuente:** [GeographicMySqlIntegrationTest](../backend/src/test/java/com/guimero/musicmatch/GeographicMySqlIntegrationTest.java)
  contiene `authenticatedHttpGenerationBothIdOrdersAndInverseConcurrentDoNotRetainPrecheckLocks`,
  `currentReadAfterWaitingForRevokeDeactivationOrRadiusRejectsLatePair` y
  `laterPairFailureByFixtureTriggerKeepsCommittedPairAndChatAndRetryDoesNotDuplicate`.
  [GeographicPairServiceTest](../backend/src/test/java/com/guimero/musicmatch/application/helpers/location/GeographicPairServiceTest.java)
  comprueba rechazo de pares existentes y resultado SQL no elegible; no sustituye
  esas pruebas MySQL.

## Score musical y elegibilidad

La [implementación SQL](../backend/stored_procedures/AlgorithmMatches.sql) calcula
`100 × |artistas(A) ∩ artistas(B)| / |artistas(A) ∪ artistas(B)|`, usando
`COUNT(DISTINCT ...)` y 0 si la unión está vacía. El score Jaccard es simétrico;
no pondera orden/rank ni géneros.

La geografía es un filtro distinto: Haversine con radio terrestre 6371.0088 km,
dos puntos vigentes y distancia menor o igual que **cada** radio propio:
`MUY_CERCA` 5, `CERCA` 25, `LEJOS` 100, `MUY_LEJOS` 500 km. Exige cuentas USER
activas y preferencias activas. No modifica el score ni expone la distancia.

Esto **no vuelve bilaterales todos los filtros**: edades, género y umbral musical
del SQL se evalúan desde las preferencias del solicitante; las intenciones de
conexión requieren una opción compartida. Se excluyen el propio usuario y los
pares ya existentes en ambos sentidos. Las assertions de
[verify-jaccard.ps1](../backend/src/test/scripts/verify-jaccard.ps1) comprueban
score, artistas distintos y simetría usando el fixture de esquema y datos ficticios
[jaccard-regression.sql](../backend/src/test/resources/jaccard-regression.sql).
[verify-geography.ps1](../backend/src/test/scripts/verify-geography.ps1) comprueba
por separado la elegibilidad geográfica sobre el esquema ya preparado.

## Chat: REST y STOMP

[ChatController](../backend/src/main/java/com/guimero/musicmatch/infrastructure/controllers/ChatController.java)
ofrece historial REST `Page<MessageReadDto>` y `PATCH /chats/{id}/read` para
marcar como leídos los mensajes correspondientes del chat, con respuesta 204.
No implica un broadcast READ por mensaje. La API verifica rol y participación;
los endpoints de auditoría ADMIN no hacen al administrador participante.

[WebSocketConfig](../backend/src/main/java/com/guimero/musicmatch/infrastructure/configurations/WebSocketConfig.java)
registra el [interceptor STOMP](../backend/src/main/java/com/guimero/musicmatch/infrastructure/configurations/JwtStompChannelInterceptor.java),
que autentica JWT Bearer en CONNECT, rechaza ADMIN y exige chat activo y membresía
en SEND y SUBSCRIBE de chat. La cola privada `/user/queue/history` requiere
autenticación; la solicitud de historial comprueba participación en su chat.
[WebSocketController](../backend/src/main/java/com/guimero/musicmatch/infrastructure/controllers/WebSocketController.java)
difunde mensajes y confirmaciones de entrega al topic del chat y devuelve
historial paginado a la cola privada del usuario.

El controlador usa directamente `MessageService`, sin una delegación paralela
exclusiva de WebSocket. Perfil y primeros pasos comparten la política de cancelación
por vista/sesión y validan el destino de vinculación antes de navegar: únicamente
el endpoint OAuth del backend, no una URL externa recibida en JSON. Los mensajes,
perfiles y reportes siguen siendo texto mediante bindings Angular, sin HTML de
usuario ni bypass de sanitización.
La resolución común de avatares permite protocolos HTTP/HTTPS (además de las
referencias locales del producto) y usa el avatar predeterminado para otros
protocolos o URLs inválidas; no confía sólo en el contexto de imagen del navegador.
Las subidas conservan nombre UUID de servidor,
validación de formato/tamaño/cabecera y escritura sin reemplazar destinos previos;
los destinatarios de correo deben ser un único buzón sin CRLF. Estos controles y
las pruebas negativas acotadas no certifican inmunidad universal.

El [cliente STOMP](../frontend/src/app/core/api/chat/chat-realtime.service.ts) reconecta
con credenciales de la generación de sesión actual. Sus envíos pendientes son
una cola **en memoria del contexto** chat/usuario/sesión; se vacía al desconectar
o cambiar contexto. No es persistencia offline, outbox durable ni garantía de
entrega exactamente una vez. Bloquear o cerrar desactiva el chat asociado:
[UserRelationshipServiceImpl](../backend/src/main/java/com/guimero/musicmatch/application/implementations/UserRelationshipServiceImpl.java)
y [MatchServiceImpl](../backend/src/main/java/com/guimero/musicmatch/application/implementations/MatchServiceImpl.java).

## Mapa de afirmaciones a fuentes y pruebas

Los enlaces anteriores y esta selección permiten contrastar el texto sin
expedientes internos. **Citar una prueba no afirma que se haya ejecutado ahora.**

| Afirmación | Fuente verificable | Prueba fuente y alcance |
|---|---|---|
| OAuth/Spotify backend-only y vínculo no inferido por email | [Handler OAuth](../backend/src/main/java/com/guimero/musicmatch/infrastructure/security/SpotifyOAuthSuccessHandler.java), [cuentas](../backend/src/main/java/com/guimero/musicmatch/application/helpers/spotify/SpotifyAccountService.java) | [SpotifyAccountServiceTest](../backend/src/test/java/com/guimero/musicmatch/application/helpers/spotify/SpotifyAccountServiceTest.java), [intención firmada](../backend/src/test/java/com/guimero/musicmatch/infrastructure/security/SpotifyLinkIntentServiceTest.java): dobles/datos sintéticos, no proveedor vivo |
| Punto fuera del perfil y DTOs anidados | [UserReadDto](../backend/src/main/java/com/guimero/musicmatch/domain/dtos/user/UserReadDto.java), [MatchReadDto](../backend/src/main/java/com/guimero/musicmatch/domain/dtos/match/MatchReadDto.java), [ChatReadDto](../backend/src/main/java/com/guimero/musicmatch/domain/dtos/chat/ChatReadDto.java) | [LocationIntegrationTest](../backend/src/test/java/com/guimero/musicmatch/LocationIntegrationTest.java): owner/tercero/ADMIN, HTTP privado y auditoría sin punto |
| ETag, TTL720h y reloj UTC de BD | [LocationService](../backend/src/main/java/com/guimero/musicmatch/application/helpers/location/LocationService.java), [DatabaseLocationClock](../backend/src/main/java/com/guimero/musicmatch/application/helpers/location/DatabaseLocationClock.java) | [LocationServiceTest](../backend/src/test/java/com/guimero/musicmatch/application/helpers/location/LocationServiceTest.java), [GeographicMySqlIntegrationTest](../backend/src/test/java/com/guimero/musicmatch/GeographicMySqlIntegrationTest.java): límite exacto y reloj compartido |
| Captura sólo explícita, sin replay automático | [Control de ubicación](../frontend/src/app/shared/location/location-control.component.ts), [sensor puntual](../frontend/src/app/core/api/location/geolocation.service.ts) | [location-control.component.spec.ts](../frontend/src/app/shared/location/location-control.component.spec.ts), [geography.spec.ts](../frontend/e2e/geography.spec.ts): sensor/API simulados, no GPS humano |
| Prefiltro separado del par, orden de locks y resultado parcial | [Orquestador](../backend/src/main/java/com/guimero/musicmatch/application/implementations/MatchAlgorithmServiceImpl.java), [par](../backend/src/main/java/com/guimero/musicmatch/application/helpers/location/GeographicPairService.java), [lock User](../backend/src/main/java/com/guimero/musicmatch/domain/repositories/UserRepository.java) | [GeographicMySqlIntegrationTest](../backend/src/test/java/com/guimero/musicmatch/GeographicMySqlIntegrationTest.java): concurrencia inversa, recheck tras espera, fallo posterior y GET/reintento |
| Jaccard DISTINCT y geografía bilateral separados | [AlgorithmMatches.sql](../backend/stored_procedures/AlgorithmMatches.sql) | [verify-jaccard.ps1](../backend/src/test/scripts/verify-jaccard.ps1): assertions de score, artistas distintos y simetría con el fixture de esquema y datos ficticios [jaccard-regression.sql](../backend/src/test/resources/jaccard-regression.sql); [verify-geography.ps1](../backend/src/test/scripts/verify-geography.ps1): elegibilidad geográfica |
| JWT, membresía activa y no participación ADMIN en STOMP | [WebSocketConfig](../backend/src/main/java/com/guimero/musicmatch/infrastructure/configurations/WebSocketConfig.java) | [WebSocketConfigTest](../backend/src/test/java/com/guimero/musicmatch/infrastructure/configurations/WebSocketConfigTest.java): CONNECT, destinos inválidos y acceso ajeno |
| Historial paginado, lectura y cola contextual | [ChatController](../backend/src/main/java/com/guimero/musicmatch/infrastructure/controllers/ChatController.java), [cliente STOMP](../frontend/src/app/core/api/chat/chat-realtime.service.ts) | [MessageServiceImplTest](../backend/src/test/java/com/guimero/musicmatch/application/implementations/MessageServiceImplTest.java), [chat-realtime.service.spec.ts](../frontend/src/app/core/api/chat/chat-realtime.service.spec.ts): permisos/estado y contexto con dobles |
| Correo desde backend; E2E no contacta proveedores reales | [PasswordRecoveryService](../backend/src/main/java/com/guimero/musicmatch/application/helpers/account/PasswordRecoveryService.java), [AdminInvitationService](../backend/src/main/java/com/guimero/musicmatch/application/helpers/account/AdminInvitationService.java) | [PasswordRecoveryServiceTest](../backend/src/test/java/com/guimero/musicmatch/application/helpers/account/PasswordRecoveryServiceTest.java), [E2E](../frontend/e2e/integration.spec.ts): SMTP/API simulados, no entrega externa real |

## Lectura y límites del diagrama

El SVG se generó localmente desde el bloque Mermaid anterior con **Mermaid
12.2.0**, `securityLevel: strict`, `htmlLabels: false`, tema `neutral`, fuente
Arial e IDs deterministas, mediante Playwright **1.62.1** y Chromium headless.
Sus dimensiones naturales se fijan al `viewBox`. No incorpora JavaScript, HTML
embebido, animaciones ni recursos externos. Las
reglas de animación no utilizadas del renderer se retiraron del SVG estático.
El render local no certifica el renderer o CSS de GitHub.

Vinculación de esta instantánea (SHA-256):
- Fuente del bloque, UTF-8/LF incluida su nueva línea final:
  `74c61edcafe842a9f01581ab1a6d3b971f8ca9d08436a5a378baaaaca70c3251`.
- SVG publicado:
  `6f5c591695e6c531f184080dce146bee0d94529c0c0f39bf2a0b7c6ad9d2877b`.

Para regenerarlo, extraer exactamente el contenido del bloque `mermaid` (UTF-8,
LF, sin las cercas), usar esas opciones/versiones en un contexto headless propio
y guardar el SVG de `mermaid.render` con ID y semilla determinista
`musicmatch-architecture`, `flowchart.useMaxWidth: true`. Mantener
texto SVG (`htmlLabels: false` global y en `flowchart`), fijar ancho/alto al
`viewBox`, retirar el estilo raíz porcentual y las reglas de animación no usadas
y comprobar parseo
XML, ausencia de scripts/eventos/recursos externos y apertura como imagen.
El renderer es tooling temporal, **no una dependencia de la aplicación**.

Ni el diagrama ni esta lectura documental prueban conexiones vivas, seguridad
universal, carga de producción o rendimiento. La
[guía de verificación](local-verification.md) separa H2, frontend simulado y
MySQL real opt-in; no se infieren resultados de uno a partir de otro.
