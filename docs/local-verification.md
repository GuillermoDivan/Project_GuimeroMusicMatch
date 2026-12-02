# Verificación local por niveles

Receta contrastada en Windows el 2026-10-21; los resultados funcionales no
acreditan ausencia de vulnerabilidades en las dependencias.

Receta para Windows PowerShell 5.1. Ejecutar desde una copia de trabajo dedicada,
sin `.env` operativo ni credenciales compartidas. No necesita archivos locales
externos al checkout salvo las herramientas/dependencias indicadas. No se ha
comprobado una receta Linux equivalente. Un nivel omitido **no** es PASS.

El [caso técnico de arquitectura](architecture.md) explica las fronteras de
Spotify/STOMP, la ubicación privada y la transacción por par, con enlaces a
fuentes y pruebas. Complementa esta receta; no sustituye la ejecución de cada
nivel ni convierte un E2E simulado en evidencia de MySQL o proveedores reales.

## Herramientas y selección de nivel

| Nivel | Precondiciones | Efectos y resultado |
|---|---|---|
| Backend H2 | JDK26 efectivo; acceso a dependencias Maven si no están en caché | Compila, escribe `backend/target`, ejecuta H2 en memoria y JaCoCo; MySQL opt-in omitido. No requiere Docker/Spotify/SMTP. |
| Frontend | Node compatible con `^24.22.0`, npm11.11.0, acceso al registro npm | `npm ci` reemplaza `frontend/node_modules`; tests generan cobertura; build genera `dist`; E2E genera resultados y arranca su propio servidor/contexto headless. Sin API/WS/MySQL/Spotify/SMTP reales. |
| MySQL explícito | Lo anterior para backend; Docker ya funcionando; imagen local exacta abajo;13306 y18081 libres | Crea y destruye exclusivamente un contenedor y un volumen nuevos. Recrea `jaccard_qa`, modifica datos ficticios e instala rutinas reales. Spring crea tablas en `musicmatch_qa031`; tests HTTP usan18081. |

No ejecutar un preflight Docker para H2/frontend: su ausencia u ocupación no
bloquea esos niveles. No iniciar/reconfigurar servicios ni detener procesos ajenos
para liberar un puerto. Ningún comando requiere un navegador visible.

Desde la raíz, seleccionar herramientas **sólo en este proceso**, usando rutas
de instalaciones propias (reemplazar los placeholders; no son descargas):

```powershell
$savedPath = $env:PATH; $savedJava = $env:JAVA_HOME
$javaHome = '<directorio-JDK26>'
$nodeHome = '<directorio-que-contiene-node.exe>'
$npmCli = '<ruta-al-npm-cli.js-de-npm-11.11.0>'
# Node y el CLI de npm pueden provenir de directorios distintos.
$javaVersion = (& "$javaHome\bin\java.exe" -version 2>&1 | Out-String)
if ($LASTEXITCODE -ne 0 -or $javaVersion -notmatch 'version "26(?:\.|"|-)') { throw 'Selecciona un JDK 26 válido.' }
$javacVersion = (& "$javaHome\bin\javac.exe" -version 2>&1 | Out-String)
if ($LASTEXITCODE -ne 0 -or $javacVersion -notmatch 'javac 26(?:\.|\s|-)') { throw 'Selecciona un JDK 26 con compilador.' }
$nodeVersion = & "$nodeHome\node.exe" --version
if ($LASTEXITCODE -ne 0 -or $nodeVersion -notmatch '^v24\.(\d+)\.(\d+)$' -or [int]$Matches[1] -lt 22) { throw 'Selecciona Node compatible con ^24.22.0.' }
$npmVersion = & "$nodeHome\node.exe" "$npmCli" --version
if ($LASTEXITCODE -ne 0 -or $npmVersion -ne '11.11.0') { throw 'Selecciona el CLI npm 11.11.0.' }
$env:JAVA_HOME = $javaHome
$env:PATH = "$javaHome\bin;$nodeHome;$savedPath"
Write-Output "Node=$nodeVersion npm=$npmVersion; JDK 26 seleccionado para esta consola."
# Al terminar, ejecuta en esta consola (también si un nivel falló):
# $env:PATH = $savedPath; $env:JAVA_HOME = $savedJava
```

La selección es sólo para esta consola y sus procesos hijos; permanece hasta
cerrarla o ejecutar manualmente la restauración indicada, incluso si un nivel falla.
El CLI de npm puede
estar separado del ejecutable Node; se ejecuta siempre con el Node seleccionado.
Java debe informar26 (Maven exige [26,27)); Node24.22.0 y npm11.11.0 son las
versiones de referencia de los manifests. Maven Wrapper fija3.9.5. No cambiar
engines, packageManager, lockfile o umbrales para resolver un fallo. Si se usa
`npm.cmd`, verificar que su Node efectivo no sea otro instalado junto al launcher.
El E2E usa `process.execPath` y la CLI Angular instalada para el servidor hijo,
conservando el Node que ejecutó Playwright, sin depender de un `npm.cmd` hijo.

## 1. Backend por defecto: H2

Los comandos Maven usan cwd `backend/`; lanzar el bloque siguiente desde la
raíz (cambia de directorio y lo restaura). No preparar MySQL ni copiar
`.env.example` a `.env` para esto.
El opt-in heredado se desactiva en el proceso hijo aunque el padre tuviera true:

```powershell
Push-Location backend
$previousOptIn = $env:MUSICMATCH_MYSQL031
try {
    $env:MUSICMATCH_MYSQL031 = 'false'
    $mavenVersion = .\mvnw.cmd --version
    $mavenVersion
    if ($LASTEXITCODE -ne 0 -or ($mavenVersion -join "`n") -notmatch 'Java version:\s*26(?:\.|,|\s)') { throw 'Maven no está usando JDK 26.' }
    .\mvnw.cmd verify
    if ($LASTEXITCODE -ne 0) { throw 'Backend verify falló; revisar target/surefire-reports.' }
} finally {
    $env:MUSICMATCH_MYSQL031 = $previousOptIn
    Pop-Location
}
```

Las pruebas Spring de este nivel definen H2 y secretos sintéticos; no necesitan
un proveedor real. Resultado esperado: `BUILD SUCCESS`, reportes Surefire con
ejecutados/omitidos explícitos y `target/site/jacoco/index.html`. El test MySQL
condicional se omite: no es SQL real ejecutado. No hay contador fijo de pruebas.
JaCoCo exige80% de instrucciones/líneas/ramas **en las áreas/exclusiones de
`pom.xml`**, no cobertura universal de toda la aplicación. Un fallo Enforcer,
Surefire o JaCoCo falla el nivel; no saltarlo con `-DskipTests`.

## 2. Frontend: cobertura, build y E2E simulado

Los comandos npm usan cwd `frontend/`; lanzar este bloque desde la raíz, tras
seleccionar `$nodeHome` y `$npmCli` arriba. Cada llamada comprueba inmediatamente
su código nativo:

```powershell
Push-Location frontend
$previousPort = $env:MUSICMATCH_E2E_PORT
try {
    & "$nodeHome\node.exe" "$npmCli" ci
    if ($LASTEXITCODE -ne 0) { throw 'npm ci falló.' }
    & "$nodeHome\node.exe" "$npmCli" test -- --coverage
    if ($LASTEXITCODE -ne 0) { throw 'Tests/cobertura frontend fallaron.' }
    & "$nodeHome\node.exe" "$npmCli" run build
    if ($LASTEXITCODE -ne 0) { throw 'Build/budgets fallaron.' }
    $env:MUSICMATCH_E2E_PORT = '14236' # Elegir un puerto local libre; no matar su ocupante.
    & "$nodeHome\node.exe" "$npmCli" run e2e
    if ($LASTEXITCODE -ne 0) { throw 'E2E falló; revisar test-results.' }
} finally {
    $env:MUSICMATCH_E2E_PORT = $previousPort
    Pop-Location
}
```

Equivalentes con launcher compatible comprobado: `npm ci`,
`npm test -- --coverage`, `npm run build`, `npm run e2e`. Si falta Chromium,
desde `frontend/` usar el ejecutable Node seleccionado:
`& "$nodeHome\node.exe" node_modules/playwright/cli.js install chromium` y
comprobar `$LASTEXITCODE`; instala la caché de pruebas, no un navegador de usuario.
No usar `--headed`, CDP/perfiles personales ni reutilizar un servidor existente.

Resultado esperado: tests Vitest con coverage V8 explícita80% en
líneas/funciones/ramas/statements y exclusiones actuales de `vitest.config.ts`;
build production con budgets initial500kB warning/1MB error y estilo5kB
warning/8kB error; Playwright headless exitoso. Un warning no es error ni permiso
para ampliar budgets. Se escriben cobertura, `dist` y `test-results` locales;
no versionar artefactos ni modificar lockfile por inferencia.

`npm ci` puede terminar correctamente y avisar vulnerabilidades: conservar el
aviso por separado; los gates funcionales no lo corrigen. La validación local
del 2026-10-21 con `npm audit --json --include=dev`, contra el registro público
npm, informó0avisos (info/low/moderate/high/critical) con Vite8.3.3 instalado.
El override raíz exacto y temporal `vite: 8.3.3` sustituye deliberadamente el pin
Vite8.3.0 de Angular build22.2.3 y cubre también Vitest; Angular22.2.3,
TypeScript6.0.3 y Vitest4.1.11 se mantienen.8.3.3 es el primer parche de la rama
8.3 para [GHSA-698v-4r3x-3vcv](https://github.com/advisories/GHSA-698v-4r3x-3vcv),
[GHSA-r825-w8mm-5pxw](https://github.com/advisories/GHSA-r825-w8mm-5pxw) y
[GHSA-587h-7wmj-h5pm](https://github.com/advisories/GHSA-587h-7wmj-h5pm).
El resultado corresponde a esa resolución y fecha, no garantiza ausencia
universal o futura de vulnerabilidades ni borra los avisos históricos.
Retirar el override cuando una versión oficial estable compatible del builder
incorpore Vite corregido requiere revisar la cadena/peers, regenerar el lock y
repetir instalación limpia, `npm ls --all`, auditoría completa y gates sin él;
la mera publicación no basta. No se demostró explotación; dev-only/loopback
**no** prueban inmunidad. No usar endpoints de apertura de editor ni payloads,
ni aplicar audit fix/downgrades u otros overrides por inferencia.

E2E intercepta API y WebSocket y falla ante llamadas API no simuladas. Las
pruebas geográficas reemplazan `navigator.geolocation`: no usan GPS, permisos
del dispositivo ni ubicación de una persona. No prueban OAuth/SMTP reales,
persistencia MySQL ni transporte STOMP conectado; éstos no se deducen de un verde.

La resolución vigente, contrastada el **2026-10-28**, usa Vitest y coverage-v8
**4.1.12** y fast-uri **3.1.9**. Las menciones a Vitest4.1.11 anteriores describen
la comprobación histórica del2026-10-21. Son parches mínimos: los advisories
[GHSA-qxg6-89mg-rqv8](https://github.com/advisories/GHSA-qxg6-89mg-rqv8) y
[GHSA-xp26-3454-mjgp](https://github.com/advisories/GHSA-xp26-3454-mjgp) identifican
la corrección de mocker4.x en4.1.12; la [release fast-uri3.1.9](https://github.com/fastify/fast-uri/releases/tag/v3.1.9)
corrige cuatro avisos de parsing/normalización de URI dentro del rango existente
de AJV. Angular22.2.3, TypeScript6.0.3, Node24.22.0/npm11.11.0 y el override
Vite8.3.3 se conservan, sin añadir dependencias directas u overrides.
`npm ci --include=dev --strict-peer-deps`, el árbol completo y
`npm audit --json --include=dev` contra el registro público se comprobaron tanto
en el workspace como en una copia nueva sin dependencias ni artefactos previos:
instalaciones/árboles coherentes y0info/low/moderate/high/critical. Este resultado
fechado reemplaza el aviso inicial de4moderate, no lo borra ni certifica
inmunidad permanente; mantener la auditoría completa junto a los gates.

## 3. MySQL real opt-in, destructivo y propio

Se selecciona por separado. Sólo Windows PowerShell5.1 está comprobado. Requiere
Docker CLI/engine ya disponible y la imagen local `mysql:8.0.36`, ID de contenido
`sha256:a532724022429812ec797c285c1b540a644c15e248579c6bfdf12a8fbaab4964`.
El preparador comprueba ese ID y usa `--pull=never`; no instala/inicia Docker ni
descarga imágenes. No es una afirmación de versión más reciente.

El engine debe ser **Docker Desktop Linux local**, accesible mediante
`npipe:////./pipe/dockerDesktopLinuxEngine` o `npipe:////./pipe/docker_engine`.
Antes de contactar el daemon resuelve la selección efectiva (DOCKER_CONTEXT,
DOCKER_HOST o contexto activo) leyendo configuración local; rechaza SSH/TCP,
incluso localhost TCP, pipes no acreditados y selección TLS. Un DOCKER_HOST
remoto se rechaza aunque DOCKER_CONTEXT lo eclipse: no hay fallback silencioso.
Después verifica identidad/OS del daemon y fija ese endpoint con `--host` para
**todas** las consultas, readiness, SQL, hijo pre-Spring y cleanup. Revalida su
ID; un contexto global cambiado durante la ejecución no redirige operaciones.
Sólo neutraliza selectores en cada proceso hijo; no cambia contexto/env global.

Desde `backend/` (JDK26 seleccionado), después de consultar disponibilidad:

```powershell
.\src\test\scripts\verify-local-mysql.ps1 -EnableMySql
```

Para incluir negativos reales del preflight Spring con contexto propio válido:
`.\src\test\scripts\verify-local-mysql.ps1 -EnableMySql -CheckSpringPreflight`.
Ejecuta Maven con overrides Hikari ENV/JVM, aliases relaxed y fábricas alternativas;
exige rechazo antes de Hikari/JPA y cero conexiones a un listener alterno propio.
Esos nonzero son **rechazos esperados**, no tests funcionales verdes. Después
ejecuta el opt-in positivo normal; no usa una base ajena ni baja assertions.

Para comprobar únicamente las guardas con dobles instrumentados, desde
`backend/`: `.\src\test\scripts\test-local-mysql-guard.ps1`. Requiere13306 libre
para un listener efímero propio; no necesita Docker/JDK ni ejecuta SQL real.
Cuenta operaciones simuladas y exige cero mutaciones en los rechazos. No
sustituye la ejecución positiva MySQL ni acredita la identidad de un engine real.

Opcional: `-WorkDirectory '<directorio-nuevo-absoluto-fuera-del-checkout>'`.
Debe ser nuevo. Por defecto genera uno en el temporal del usuario. Directorio
privado con ACL de usuario actual y SYSTEM; manifest sin contraseña permanece
como recibo. No compartir el archivo efímero `mysql.env`, ni volcar `docker
inspect` completo (contiene contraseña en Env), transcripts o entorno completo.
La contraseña aleatoria sólo vale para esta ejecución, pasa por archivo
restringido al crear y por `docker exec -e MYSQL_PWD` **por nombre**, nunca por
valor en argumentos/logs/manifest. El archivo se elimina al finalizar y las
variables de proceso se restauran también al fallar.

### Guardas y ciclo de vida

- Antes de crear directorio/volumen/contenedor o activar JVM: URL cerrada
  `jdbc:mysql://127.0.0.1:13306/musicmatch_qa031?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true`,
  usuario root, puertos13306/18081 libres, nombres y volumen no existentes,
  imagen local exacta. `-Url`/`-User` sólo permiten ese destino (ambas opciones
  UTC pueden invertir orden); rechaza aliases, credenciales embebidas, hosts
  múltiples, otros esquemas/sufijos/puertos y opciones desconocidas. No imprime
  la entrada inválida. Un recurso preexistente no se adopta aunque tenga labels031.
- Genera runID aleatorio, nombres únicos `musicmatch-036-<runID>` y volumen
  `musicmatch-036-<runID>-data`; bind exclusivo127.0.0.1:13306→3306.
  Labels `project=musicmatch/change=MUMA-031` identifican compatibilidad con el
  fixture geográfico031 ejecutado, **no procedencia de todo este preparador**.
  Ownership operativo separado: `managed-by=MUMA-036/run-id=<runID>`.
- Registra CID exacto, nombre/volumen/fecha, imagen, labels y URL no secreta.
  Antes de cada copia, SQL o limpieza revalida CID actual, Running (salvo
  limpieza), nonce, etiquetas, imagen, bind/puerto efectivo y único mount volume
  propio. No basta el nombre mutable ni una etiqueta. La metadata en disco
  también se contrasta con nonce ambiental y Docker antes de Spring/JPA/DDL;
  URL/usuario/password/driver efectivos deben coincidir. La receta opt-in cerrada
  no admite propiedades adicionales `spring.datasource.*` (incluido Hikari,
  DataSourceClassName/JNDI/type/props), ni propiedades de conexión JPA/Hibernate
  alternativas. Normaliza nombres ENV/JVM/JSON/YAML para cubrir aliases relaxed;
  sólo conserva las cuatro propiedades básicas y `hibernate.format_sql` actual.
  También rechaza el archivo de configuración Hikari por propiedad JVM
  `hikaricp.configurationFile`, antes de que el constructor del pool lo lea.
  Ejecutar Maven opt-in directamente sin este contexto falla antes del datasource.
- Readiness autenticada con `SELECT 1` está acotada a90s; no significa que las
  rutinas estén instaladas. No hay fallback a3306 u otra base.
- Limpieza automática sólo de recursos creados **en esta invocación**, con
  identidad revalidada; nunca prune, stop global ni kill por puerto. Si cambió
  identidad, conserva el recurso y denuncia CID/volumen/runID pendientes. Un
  fallo de limpieza no oculta el fallo original. El manifest no autoriza adoptar
  recursos en otra ejecución. Las guardas CLI no aíslan los derechos del SO.
- El recibo no secreto se escribe **antes** del primer create y marca cada intento
  como `attempting` antes de enviarlo. Un timeout/nonzero puede ocurrir después
  de que el daemon haya creado: se conserva `uncertain`, etapa, nombres/runID,
  imagen y endpoint/daemon. **No** significa cero recursos. No se duplica create
  ni se limpia un CID desconocido o el volumen posiblemente montado. Se elimina
  el envfile y restaura el entorno, preservando el fallo original aunque cleanup
  falle. Antes de cualquier reintento, comprobar que la CLI propia anterior ya
  terminó y consultar, sólo en el endpoint del recibo, la identidad actual de
  esos nombres/labels/CID/mounts. Si no puede acreditarse creación de esa
  invocación, dejar intacto e informar al responsable; no adoptar por nombre ni
  usar prune/force como recuperación. El recibo por sí solo no autoriza borrar.

### Orden SQL y resultados

1. `verify-jaccard.ps1` conserva labels031/033; requiere CID y contexto propios,
   copia `src/test/resources/jaccard-regression.sql` y
   `stored_procedures/AlgorithmMatches.sql`, tira/recrea **sólo `jaccard_qa`**,
   crea tablas ficticias e instala las cuatro rutinas. Ejecuta las assertions
   reales existentes de Jaccard simétrico/artistas distintos/exclusiones.
2. `verify-geography.ps1` conserva **sólo031**, depende del fixture anterior y
   comprueba radios, reciprocidad, límites/expiración con puntos ficticios.
3. Comprueba `DATABASE()/@@session.time_zone` en cliente mysql, `SHOW CREATE` y
   SHA256 de `geo_radius_km`, `geo_distance_km`, `geo_eligible`, `generateAlgorithm`.
4. Selecciona `MUSICMATCH_MYSQL031=true` exclusivamente para
   `mvnw.cmd test -Dtest=GeographicMySqlIntegrationTest`. Antes de contexto/DDL,
   un initializer de prueba revalida destino y ownership. JPA crea tablas en
   la base separada **`musicmatch_qa031`**; `@BeforeAll` instala el SQL fuente
   real y verifica las cuatro definiciones/digests, UTC de **Connector/J** y
   reloj del servicio. Los tests ejercitan JPA/SQL y HTTP autenticado en18081.

Hibernate `ddl-auto=update` **no instala procedimientos**. Para ejecutar el
producto conectado, crear primero sus tablas en la base elegida y después
instalar explícitamente `stored_procedures/AlgorithmMatches.sql` con cliente
MySQL en esa base, antes de matching. El SQL no tiene `USE` fijo: verificar la
base seleccionada y sesión UTC, las cuatro definiciones y sus resultados. No
copiar los comandos DROP de fixture a una base de producto. No hay Flyway ni
bootstrap automático de rutinas. La URL de `.env.example` usa las mismas
opciones UTC; es ejemplo de producto, no destino del harness.

Resultado esperado por nivel: assertions SQL y geográficas existentes,
`BUILD SUCCESS`/Surefire del opt-in con tests realmente ejecutados y limpieza
propia confirmada. Esto no es `verify` completo ni nuevo gate JaCoCo global.
Un exit0 de `source`/mysql o Docker healthy solo no acredita instalación.
Un nonzero nativo se detecta inmediatamente y detiene la secuencia. Ante fallo,
registrar etapa/código, revisar reportes sin secretos y recursos propios
pendientes; no reintentar contra un recurso previo ni cambiar destino/guardas.

## Geografía, demo y límites de interpretación

Ubicación privada separada del perfil público: consentimiento true explícito,
coordenadas finitas/acotadas y cuatro decimales HALF_UP. Estado/revisión y
retirada se gestionan en la API privada; TTL720h con autoridad UTC y expiración
estricta. Radios5/25/100/500km: deben cumplirse los radios de ambos usuarios.
Retirar ubicación no borra matches/chats previos; impide nueva elegibilidad.
El sensor ficticio en tests no es consentimiento demo ni GPS real.

El perfil Spring `demo` inicializa Sofía/Nico y preferencias/rol ADMIN de demo.
No es un modo offline: OAuth/sincronización Spotify siguen siendo backend-only
y reales en el recorrido conectado. `DEMO_PRIMARY_EMAIL` sólo sincroniza
artistas hacia demo tras evento Spotify válido del perfil explícito; disparar
un evento manual no acredita proveedor real. No inicializa ubicación ni
consentimiento. `DEMO_RESET_ON_STARTUP=true` (default) puede eliminar relaciones,
chats/mensajes/reportes de los usuarios demo, **también con terceros relacionados**.
Con false siguen reescribiéndose perfiles, contraseñas, preferencias y bans;
no es un modo de sólo lectura. Quitar el perfil demo impide futuras
inicializaciones pero **no borra** los datos ya persistidos.

Para una evidencia útil anotar fecha, revisión/diff de fuentes, cwd, versiones
efectivas, comando/nivel, código de salida, reportes/gates, ejecutados/skips,
simulados y no ejecutados. Los contadores históricos no son resultados nuevos.
No adjuntar `.env`, contraseñas, tokens, datos personales ni logs sin sanear.
