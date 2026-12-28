# Procedencia y evolución individual de MusicMatch

## Aporte actual y punto de partida

La evolución actual de MusicMatch es un trabajo individual de [GuillermoDivan](https://github.com/GuillermoDivan), su alias público. **MusicMatch es el punto de partida de esta evolución**, que conserva material heredado junto con aportaciones actuales. No se afirma una reescritura íntegra ni la autoría original de todo el código, imágenes o dependencias; tampoco se atribuye liderazgo de un equipo o resultados de usuarios reales.

La primera instantánea conservada en el historial de este repositorio es el commit `05846a4685f2a41d3f6f5bb3d77ea781bb9c0e83`. Su archivo `LICENSE` contiene el aviso **Copyright (c) 2024 No Country** y el texto MIT que se conserva en [backend/LICENSE](../backend/LICENSE), blob Git `b9c5f0b7ee7900ff5a247ea26dfb19db9da1f4d5`. Esta referencia localiza esa instantánea cuando se dispone del historial correspondiente; no identifica ni inventa la URL de un repositorio original externo de No Country, ni convierte el nombre de una cuenta en prueba de autoría de cada fragmento.

## Alcance técnico observable

El estado actual puede recorrerse desde el [README bilingüe](../README.md): perfil y preferencias, vinculación explícita de Spotify gestionada por el backend, matching por artistas y conversaciones privadas. Sus fuentes permiten examinar el trabajo sin afirmar una superioridad absoluta de complejidad frente al punto de partida:

- [Backend](../backend/pom.xml): Java 26 y Spring Boot 4.1.1, JPA/MySQL, Security/OAuth/JWT y STOMP; separación de dominio, aplicación e infraestructura.
- [Frontend](../frontend/package.json): Angular 22.2.3, TypeScript 6.0.3, RxJS y cliente STOMP; [rutas existentes](../frontend/src/app/app.routes.ts).
- [Matching SQL](../backend/stored_procedures/AlgorithmMatches.sql): Jaccard simétrico por artistas distintos; elegibilidad geográfica recíproca separada de la puntuación musical.
- [Vinculación Spotify](../backend/src/main/java/com/guimero/musicmatch/application/helpers/spotify/SpotifyAccountService.java) y [mensajería](../frontend/src/app/core/api/chat/chat-realtime.service.ts): flujos actuales, no cifras de adopción ni resultados comerciales.

Las capturas y el video del README muestran pantallas de Angular con perfiles y un reporte de ejemplo, y respuestas simuladas de API y chat. Los nombres de artistas se usan como referencias musicales; las puntuaciones son ilustrativas. No muestran una conexión real con el backend, Spotify o GPS, ni métricas de usuarios. El video muestra registro, recuperación y cambio de contraseña, invitaciones administrativas, acceso y vinculación Spotify simulados; selección y carga de imagen, edición de perfil y preferencias, consulta, consentimiento y retirada de ubicación; descubrimiento, cierre de match, chat, reporte, bloqueo, desbloqueo, desactivación, reactivación y moderación. Las acciones, la carga, el enlace de reactivación y la autorización Spotify se responden con dobles y el rótulo identifica los datos y servicios simulados. No muestra persistencia, OAuth, GPS ni entrega de correo reales.

## Autoría y alcance de los términos

El aviso nuevo **Copyright 2026 GuillermoDivan** corresponde exclusivamente a sus aportaciones propias. Las [Condiciones no comerciales de MusicMatch para aportaciones propias](../LICENSE) son un texto propio de alcance prospectivo para derechos que su titular pueda licenciar así; no identifican como suyo cada archivo completo ni establecen un inventario jurídico exhaustivo de titularidad. Una evolución individual y sus nuevas tecnologías no eliminan los derechos del material heredado.

El [NOTICE](../NOTICE.md) distingue las excepciones: MIT de No Country, dependencias, código y activos ajenos, derechos no acreditados y permisos anteriores válidos, incluidos los del propio autor. Cada porción exceptuada conserva sus términos y éstos prevalecen para los derechos que regulan. **No se cambia MIT a no comercial ni se retiran permisos válidamente concedidos.**

## Lectura de portfolio y reserva comercial

Los permisos nuevos cubren estudio, aprendizaje, investigación, experimentación, pruebas y evaluación privada no comerciales, con copias/modificaciones y forks o redistribución gratuita sujetos al mismo fin no comercial y conservación de términos, avisos y créditos. Gratis no equivale necesariamente a no comercial.

Recruiters y empleadores pueden revisar fuentes, documentos y capturas para valorar competencias, y compilar/probar localmente en privado sólo para esa evaluación, incluso en empresas lucrativas. No es un permiso de uso productivo, integración empresarial, servicio, SaaS o explotación comercial del software. La contratación de una persona no equivale por sí misma a comercializarlo.

Sobre los derechos propios cubiertos, no se conceden venta, sublicencia comercial, empaquetado/acceso de pago, publicidad, servicio/SaaS, integración comercial ni explotación del software para ingresos o beneficio comercial directo o indirecto. La gratuidad, la financiación o el carácter educativo, benéfico, público o no lucrativo no crean una excepción general. Salvo otro permiso vigente que ya ampare el uso, los permisos comerciales adicionales requieren autorización previa, expresa y escrita del titular; acceso público y silencio no la conceden. El titular conserva sus derechos propios de explotación y posibles permisos separados, no los derechos de terceros.

El código está disponible bajo **términos mixtos**, no bajo una licencia global sin restricciones comerciales. Se mantienen los derechos y excepciones legales aplicables, incluido el fair use donde proceda. El nuevo texto no restringe ideas ni desarrollos independientes que no utilicen derechos cubiertos, no concede licencias de patentes/marcas, no garantiza exclusividad retroactiva ni protección absoluta de todo el producto y no acredita revisión jurídica profesional. Se recomienda esa revisión para valorar el alcance de cada material y la adecuación de los términos propios. Los límites de garantías y responsabilidad son los del [LICENSE](../LICENSE), sólo en lo permitido por la ley.
