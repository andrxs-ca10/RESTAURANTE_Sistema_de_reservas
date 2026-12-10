# Estabilización e integración final — avance local

Estado posterior al PR #21 integrado: [verificación de cierre B04/B17](cierre-b04-b17.md). Se conserva este historial de publicación y sus cifras anteriores; las carreras HTTP con B11 y el recorrido integrado se documentan en la revisión vigente, todavía sin publicar.

## Actualización para publicación autorizada

Luis autorizó posteriormente commit, push exclusivo de `hu-06_estabilizacion-integracion-final` y PR borrador hacia dev, sin merge remoto ni cierre B04/B17. La evidencia y el estado descritos en las secciones históricas inferiores se conservan como históricos del primer avance.

El fetch encontró dev actualizado a `cd89ddfb5add98b7de2adf1e6cc42b4c8885f58e`, con PR #18/#19/#20: comprobante/QR B13, notificaciones B12 y gestión propia B11. El avance local se conservó primero en `5e40ba4` y se integró origin/dev mediante merge local. No se reescriben commits ni autores. Main y dev locales se conservan en sus referencias previas; solo se publica la rama de estabilización.

Se resolvieron tres conflictos: `resultados.html`, `resultados.js` y `ResultadosDisponibilidadMysqlTest`. Se conserva el formulario remoto `form-continuar`, sus criterios, radio requerido y texto dinámico; se mantiene la mejora local que deshabilita Continuar sin mesa. No se descartan verificaciones de rendimiento, seguridad o persistencia. Los nuevos módulos se incorporan con sus implementaciones originales. El redirect temporal al detalle fue sustituido por el comprobante propio de B13, con pruebas de acceso propio/ajeno.

El navegador y las 310 pruebas descritos más abajo corresponden al primer avance. La regresión posterior al merge ejecutó el script oficial sobre MySQL aislado: **349 aprobadas, 0 fallidas, 0 errores y 0 omitidas**, BUILD SUCCESS y empaquetado Spring Boot, en 4 min 41 s. Incluye 23 casos HTTP B04, 2 carreras B11 de servicio, 14 casos de gestión propia, comprobante/QR y notificaciones/SMTP de laboratorio. Se verificaron 200 archivos src idénticos a la copia probada, diff y diff del índice sin errores, doce referencias y copia SQL intactas, JAR con driver MySQL sin entorno privado, y checksums/contenedores operativos conservados. El escaneo del material preparado no encontró tokens, claves privadas ni rutas personales. No se reutiliza evidencia antigua para declarar probados los módulos nuevos. B04/B17 permanecen parciales; faltan matriz HTTP cruzada completa con B11, revisión humana, aceptación visual/accesible y entrega SMTP externa B14.

## Historial del avance anterior al nuevo fetch

## Alcance y coordinación autorizada

Luis autorizó actualizar dev tras el PR #17, crear `hu-06_estabilizacion-integracion-final`, integrar B07 mediante merge local y corregir integración, navegación, permisos, seguridad y compatibilidad de los módulos existentes. No autoriza publicación en esta etapa. No se implementan B11/B12/B13/B14 de Daniela.

Base dev verificada mediante fetch: `48195ec7aa837d5ec5a4557d56c95af43ac6bcfb`. B07 de Andrés/Camilo: `5d39837fc5cc6988b0472b9d01b952c855a64306`. Árbol inicial limpio; main se conserva. Antes de corregir, la combinación dev+B07 pasó el script oficial en MySQL IT: **281 aprobadas, 0 fallidas, 0 errores y 0 omitidas**, con empaquetado satisfactorio. Se preservan historia y autoría.

| Propietario | Archivos previstos y cambio mínimo autorizado |
|---|---|
| Andrés B07 | `RecepcionService`, `RecepcionController`, vistas de recepción y tests: traducir errores, distinguir 404/409/503, conectar entrada y probar operaciones reales concurrentes. |
| Luis, integración/IAM | `PortalController`, `IamConfig` y pruebas: liberar únicamente la ruta de recepción y aplicar los permisos específicos de mesas/clientes acordados, conservando CSRF y guardias de gestión. |
| Daniela B02/B10 | `resultados.html`, `resultados.js` y enlaces de dashboard/historial: conectar exclusivamente el GET de confirmación B03 y ocultar accesos sin permiso mediante el nuevo `NavegacionAdvice` de solo presentación. No se cambian sus DTO ni sus servicios de gestión/notificación/comprobante. |
| Compartidos | `.gitattributes`, comprobaciones Docker/Linux y documentación: corregir únicamente incompatibilidades demostradas, sin intervenir el entorno operativo ni el SQL original. |

Esta autorización procede de Luis en la conversación; no acredita revisión ni conformidad de Andrés/Daniela. Los cambios de B02 se mantienen acotados para reconciliarlos con el trabajo de Daniela al integrar sus futuras ramas. No se envían mensajes a terceros ni se publica esta rama.

La auditoría de fases 1–5, doce HU y diecisiete pantallas distinguirá implementación existente, pruebas ejecutadas y dependencias pendientes. No se declarará completo B04 mientras falten verificaciones reales B11, ni se cerrará B17 con una comprobación parcial.

Merge local de B07: `fe3e6b88bd5a067fe10a859d76dd0d7e14801bf5`, con dev `48195ec` y B07 `5d39837` como ancestros. Es el único commit nuevo de esta sesión y contiene la incorporación original de B07; las correcciones posteriores quedan sin commit ni publicación. Main local se conserva en `09aa11c282933bd9fd146f31b523a9f75819e779`.

## Cambios funcionales revisados

- `/recepcion` y `/recepcion/reservas` usan el controlador real de B07. `PortalController` conserva administración, perfil y el JSON propio. No hay handlers duplicados.
- Confirmación y reubicación conservan `@Transactional`, bloqueo de la reserva y SQL parametrizado. Errores de regla/estado y bloqueo responden 409, recurso inexistente 404, IDs inválidos 400 y errores técnicos 503. Las excepciones se propagan para rollback; únicamente un éxito confirmado termina con PRG 303.
- La consulta del detalle ya no exige implícitamente CONSULTAR_DISPONIBILIDAD a quien solo tiene VER_PANEL_RESERVAS. Si una cuenta puede gestionar pero no consultar alternativas, se informa y no se invoca el servicio protegido de disponibilidad; las guardias de escritura no se relajan.
- Mesas y búsqueda tienen matchers específicos de rol+GESTIONAR_MESAS/BUSCAR_CLIENTES antes del matcher del panel. B07 mantiene VER_PANEL_RESERVAS y añade GESTIONAR_RESERVAS_TODAS en las acciones.
- `DestinoPortal` escoge una entrada permitida después del login y al abrir `/panel`; evita enviar cuentas con permisos parciales a módulos prohibidos. El caso sin módulos autorizados conserva una vista de cuenta propia y logout, sin acceso administrativo adicional.
- B02 asocia sus radios a un formulario GET nativo con los cuatro criterios y mesa requerida. Funciona sin JavaScript; la mejora JS deshabilita Continuar mientras no haya selección. B03 revalida al revisar y al guardar. No se escribe ni bloquea una reserva por seleccionar.
- Se ocultan los enlaces Buscar mesa/Nueva reserva cuando falta CONSULTAR_DISPONIBILIDAD. La visibilidad usa las autoridades actuales, pero no sustituye la autorización de filtros y servicios.

## Concurrencia y pruebas focalizadas

La suite HTTP real B04 se amplió a **23 casos** reutilizando su instrumentación JDBC sobre conexiones reales: cinco repeticiones de creación/creación, tres de reubicación/reubicación y tres de creación/reubicación; confirmaciones idempotentes concurrentes y confirmación frente a reubicación sobre la misma fila; rollback posterior a UPDATE tanto de confirmar como de reubicar; mesa fuera de servicio; CSRF, rol, campos permitidos y recurso inexistente.

Las barreras se colocan antes del INSERT/UPDATE o antes de bloquear la misma reserva, según el escenario, para no fabricar un bloqueo circular entre participantes del test. Se exige transacción activa, autocommit desactivado y dos CONNECTION_ID distintos. Se comprueban mesa/estado/código/propietario y secuencia persistidos, respuestas seguras y ausencia de escrituras parciales. Los límites anteriores de espera se conservan. No hay mocks de repositorios ni transacción externa en estas carreras.

La ejecución focalizada del código actualizado pasó **66 pruebas, 0 fallos, 0 errores y 0 omitidas**: 20 B07, 23 HTTP B04, 13 B02 y 10 destinos por permisos. Después se añadieron dos pruebas de integración de permisos reales/visibilidad, incluidas en la regresión completa. Una invocación preliminar sobre la copia de laboratorio anterior no acredita estas correcciones y no se usa como evidencia nueva.

La primera regresión del incremento ejecutó 310 casos y encontró una expectativa histórica de B10 que exigía `/recepcion` → `auth/panel`. Se corrigió exclusivamente esa expectativa a `recepcion/panel`, conservando `/admin` → `auth/panel`. Ese intento queda registrado como 309 aprobadas, 1 fallida, 0 errores y 0 omitidas; no se oculta ni se suma a los casos finales.

## Windows, Linux y Docker

El inicializador actual conservaba LF y funcionaba, pero se reprodujo el defecto en un checkout Windows con `core.autocrlf=true`: 18 líneas CRLF y fallo Bash en `set -eu`, código 2. La comprobación ejecutó solo las primeras tres líneas en un contenedor nuevo, sin red, sin credenciales ni SQL. `.gitattributes` ahora fija LF para `*.sh` y `mvnw`. La misma exportación queda con cero CRLF y Bash devuelve 0. El SQL original y sus bytes no se normalizan ni se alteran.

Se comprueba además el Dockerfile existente construyendo una imagen IT con nombre propio. No se reconstruye, recrea ni detiene la aplicación operativa. Las pruebas se ejecutan antes de levantar una app IT adicional para no mezclar suites con otra instancia que cambie estados de la misma base.

## Verificación final ejecutada

El script oficial `scripts/probar.ps1` terminó con **310 aprobadas, 0 fallidas, 0 errores y 0 omitidas**, `BUILD SUCCESS`, en 3 min 19 s. Incluye los 23 casos HTTP reales y el empaquetado Spring Boot. Los 177 archivos de `src` se compararon byte a byte con la copia probada. No se cambió código después de ese resultado.

B16 conserva sus límites y comprobaciones: disponibilidad secuencial (30) p95 129 ms, máximo 130 ms; concurrente (10) p95/máximo 359 ms; conexiones activas máximas observadas 3 de 5 y espera máxima de 9 participantes; sincronización de 249 mesas en 6 ms. Son mediciones del laboratorio, no una certificación de capacidad o disponibilidad productiva. La corrección puntual B16/B02 del incremento anterior se conserva; no se reducen verificaciones de rendimiento.

La imagen Docker se construyó satisfactoriamente con el Dockerfile existente. La app IT adicional quedó `running/healthy`, ligada exclusivamente a loopback en 18082 y al MySQL aislado. El JAR generado contiene el driver MySQL y no contiene `.env` ni buzón local. Las pruebas de la imagen no sustituyen la suite: el Dockerfile omite tests durante build y la regresión completa se ejecutó antes mediante el script oficial.

### Navegador

Se ejecutaron login cliente, consulta, lista/plano, selección, continuación GET B03, creación por POST, detalle propio, historial, acceso a perfil y logout. La reserva creada se confirmó y reubicó desde recepción: persistió CONFIRMADA, cambió a la mesa seleccionada y conservó su código. Se probaron filtros de fecha/estado, alta de una mesa sintética y edición a MANTENIMIENTO, búsqueda por nombre y detalle de cliente.

Administración: login con la cuenta oficial de demostración, usuarios, pantalla de revisión sin guardar, permisos, auditoría y detalle. Un primer intento con un identificador de cuenta incorrecto fue rechazado; el acceso oficial posterior fue correcto. No se guardaron cambios de roles/permisos por navegador. Registro se inspeccionó sin crear una cuenta ni cambiar contraseñas; esos casos y la edición de perfil conservan su cobertura automatizada.

Se midieron detalle propio, panel y detalle de recepción en seis anchos solicitados: 320, 390, 480, 768, 1024 y 1440. No se observó desbordamiento horizontal en las mediciones; el proveedor de navegador reportó 1024 en una captura solicitada a 1440, por lo que no se presenta como medición independiente de 1440 para el panel. No hubo errores de consola capturados. Esto no certifica todas las pantallas/variantes, accesibilidad ni comparación completa con Figma.

### Integridad y controles

`scripts/verificar-referencias.ps1`: doce referencias y copia SQL intactas. `git diff --check` correcto, índice vacío y revisión de archivos modificados/nuevos sin coincidencias de tokens, claves privadas, asignaciones de secretos o rutas personales en el material preparado. Es una comprobación del alcance local, no una auditoría retrospectiva de todos los commits.

Los checksums de las diez tablas originales operativas coinciden antes/después. También coinciden IDs y horas de arranque de los dos contenedores operativos y las siete referencias de ramas locales registradas tras el merge. No se eliminaron ramas ni datos; main y dev no recibieron las correcciones. No hay push, PR nuevo ni merge remoto. Las correcciones posteriores al merge local permanecen sin commit.

## Estado de entrega

B07 está integrado funcionalmente y probado con B04; resta revisión humana y aceptación visual aplicable. B04 continúa parcial hasta ejecutar las carreras con modificación/cancelación reales B11. B11/B12/B13/B14 no se duplicaron. La redirección de creación continúa temporalmente al detalle propio protegido hasta el comprobante B13. B17 y HU-06 no se declaran terminadas. La auditoría y los pendientes imprescindibles están en [cumplimiento de fases 1–5](auditoria-cumplimiento-fases-1-5.md) y [entrega técnica](entrega-integracion-final.md).
