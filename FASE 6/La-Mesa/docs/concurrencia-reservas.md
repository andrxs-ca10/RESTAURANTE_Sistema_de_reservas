# B04 — Concurrencia y errores seguros de reservas

**Estado vigente:** [cierre B04/B17](cierre-b04-b17.md) desde dev `818fb6ef`, con 37 casos HTTP reales de creación, modificación/cancelación, confirmación y reubicación. La brecha técnica B07/B11 queda verificada localmente; las secciones siguientes conservan el historial de incrementos anteriores. Revisión/publicación de esta corrección y aceptación final siguen pendientes; no se declara B17 terminada.

Avance independiente de HU-06. No implementa la creación, modificación o cancelación de reservas ni acredita todavía concurrencia HTTP. Los contratos comunes siguen en [contratos técnicos](colaboracion/Contratos-Tecnicos-La-Mesa.md), [matriz de propiedad](colaboracion/Matriz-Propiedad-Archivos-La-Mesa.md) y [guía colaborativa](colaboracion/Guia-Trabajo-Colaborativo-La-Mesa.md).

## Componentes disponibles

`TraductorErroresReserva.traducir(DataAccessException)` devuelve una excepción no comprobada, sin SQL, mensaje del proveedor ni causa original. El servicio propietario debe **lanzar** el resultado dentro de su límite transaccional; no capturarlo y devolver éxito. Andrés integra la creación en su único `ReservaService`; Daniela integra las operaciones posteriores de su módulo. No hay servicios o controladores alternativos en este avance.

| Error observado | Traducción | Respuesta MVC preparada |
|---|---|---|
| Código 1644 y SQLSTATE 45000 | `ReservaReglaException`, `REGLA_NEGOCIO` | 409, mensaje genérico sobre datos o disponibilidad |
| Deadlock 1213, timeout 1205 o estado 40001 | `ReservaReglaException`, `CONFLICTO_TEMPORAL` | 409, comprobar el estado antes de volver a intentar |
| Bloqueo tipado por Spring sin causa SQL | `ReservaReglaException`, `CONFLICTO_TEMPORAL` | 409 |
| Infraestructura o SQL no clasificado | `ReservaInfraestructuraException` | 503 genérico |
| Recurso no accesible, detectado por el servicio propietario | `RecursoNoEncontradoException` | 404 sin revelar existencia o titular |

45000 no significa necesariamente solapamiento: también puede representar capacidad, servicio o transiciones. 1062 requiere contexto fiable de operación y restricción; no se atribuye automáticamente al usuario una secuencia defectuosa. Las restricciones CHECK/FK desconocidas también se conservan como error no clasificado hasta disponer de ese contexto. No se analiza texto SQL ni se hacen reintentos automáticos. Ante pérdida de conexión o resultado de commit desconocido se comprueba el estado antes de repetir una operación.

`ReservaErroresAdvice` solo maneja estos tipos propios y utiliza `error/reserva`, con texto escapado y retorno a `/panel`, ruta existente. El handler general del IAM permanece intacto. La asociación de anotaciones/estado/modelo tiene pruebas unitarias; no se presenta como verificación HTTP de endpoints de reserva.

## Garantías existentes inspeccionadas

Se reutilizan `sp_validar_reserva`, los triggers de reservas y las restricciones originales, sin modificaciones de SQL ni esquema. El procedimiento bloquea la mesa y consulta conflictos con lectura de bloqueo; los estados activos son PENDIENTE/CONFIRMADA y los intervalos son [inicio, fin). Los contiguos son compatibles. Código y secuencia se generan en MySQL dentro de la transacción; los terminales no se reactivan ni editan. La actualización revalida modificación, confirmación y reubicación.

No se añade un mecanismo de bloqueo Java. La serialización existente puede rechazar una operación con un deadlock: debe revertirse y comunicarse como conflicto, nunca declararse éxito.

## Ejecución aislada

Seguir la [configuración de pruebas](pruebas.md) y el [README](../README.md). `ReservaConcurrenciaMysqlTest` exige `LA_MESA_MYSQL_IT=true` y una URL MySQL explícita en `127.0.0.1:3326/reservas_restaurante`; nunca debe apuntar a datos operativos. Las credenciales se suministran mediante el entorno privado y no forman parte de este documento.

Con JDK y entorno privado válidos, desde la aplicación:

```powershell
.\mvnw.cmd -B -Dtest=ReservaConcurrenciaMysqlTest test
.\mvnw.cmd -B clean verify
```

Los fixtures usan mesas exclusivas con números propios e intervalos futuros derivados de CURRENT_DATE de MySQL. Los casos transaccionales se revierten; los que necesitan commits concurrentes conservan únicamente datos sintéticos en el laboratorio. No borran datos, contenedores o volúmenes. No ejecutar la suite simultáneamente con otra que modifique la secuencia global. Los límites de espera son solo de sesión y se restauran al devolver las conexiones; no se modifica la configuración global.

## Evidencia del 8 de diciembre de 2026

- 14 casos SQL reales aprobados, sin fallos, errores ni omisiones, en MySQL 8.4 aislado.
- Tres repeticiones de inserción concurrente con fotos anteriores de REPEATABLE READ: solo una reserva compatible permanece activa y solo avanza una vez la secuencia.
- Intervalos contiguos permitidos; rollback de reserva, secuencia y otra escritura mediante `TransactionTemplate`, propagando la excepción traducida.
- Estados terminales, confirmación con mesa inactiva, capacidad, conservación de código e identificador.
- Conflictos en modificación y reubicación, incluidas dos operaciones concurrentes, sin reservas activas incompatibles.
- Timeout 1205 real con rollback explícito de una escritura previa y deadlock 1213/40001 real con una víctima. El caso de deadlock se omite explícitamente si la detección global estuviera desactivada; en esta ejecución no se omitió.
- Regresión completa con Maven Wrapper `clean verify`: **80 pruebas aprobadas**, 0 fallos, 0 errores y 0 omisiones (45 existentes + 35 nuevas). Empaquetado Spring Boot satisfactorio.
- 21 casos unitarios nuevos: clasificación segura, ausencia de mensajes/causas SQL, tipos y estados del advice. Son pruebas unitarias, no HTTP.

## Verificación HTTP pendiente con módulos reales

| Caso a completar | Dependencia | Evidencia necesaria |
|---|---|---|
| Dos solicitudes de creación para misma mesa e intervalo | B03 de Andrés | Sesiones válidas, CSRF y permiso; una operación confirmada y conflicto seguro; una sola reserva activa |
| Creación frente a modificación/reubicación incompatible | B03 y B11 de Daniela | Operaciones reales concurrentes; ausencia de solapamiento y código conservado |
| Confirmación y transición incompatible | Servicio/controlador propietario | Respuesta segura y estado persistido coherente |
| Fallo después de escribir y pérdida de acceso a BD | Límites transaccionales reales | Sin escrituras parciales, sin éxito ficticio ni SQL en respuesta |
| Recurso ajeno o inexistente | Autorización de los módulos | 404 seguro y aislamiento de identidad; no filtrar propietario |

Cada propietario conserva su autorización, validación y transacción. La consulta previa no sustituye la revalidación al guardar. No hay pruebas HTTP aprobadas contra módulos todavía inexistentes. B04 permanece parcial hasta integrar y verificar los flujos reales y obtener revisión por otro integrante.

## Integración local con B03 — 9 de diciembre de 2026

Esta sección actualiza el estado anterior; conserva la evidencia histórica del 8 de diciembre. Luis autorizó en esta sesión el merge local de `origin/dev`, la conexión mínima de B04 con B03, el ajuste temporal de navegación y las pruebas aisladas. No consta aprobación de Andrés o Daniela: su revisión sigue pendiente. No se autorizaron commit de implementación, push ni PR.

### Historia y coordinación de archivos

- `origin/dev`: `0e538d2edb5cd623fc485e61c564cce83cc596a6`, comprobado mediante fetch. La rama local dev avanzó por fast-forward.
- B04 publicada: `fac14cb9c1aef755fe46435b75de0664882c2ea7`. Sus diez archivos y los 35 casos previos se conservaron; estos últimos volvieron a aprobarse tras incorporar dev.
- Merge local sin conflictos: `7e26d894b5dfea94a6e838d7bf798c9ba08d5408`. Ambos commits anteriores son ancestros; se conserva la historia y autoría. Ningún cambio nuevo de implementación está confirmado.
- `main` local se conserva en `09aa11c282933bd9fd146f31b523a9f75819e779`; `origin/main` en `90fb52dc4ae32fb5eab57da516fb05e84294a2f8`. No se actualizó main.

| Archivo | Propietario y cambio autorizado por Luis | Justificación y revisión pendiente |
|---|---|---|
| `service/ReservaService.java` | Andrés B03: inyectar el traductor y lanzar su resultado al capturar `DataAccessException` en creación/lectura | La excepción no comprobada sale del método transaccional y fuerza rollback. Se conserva identidad, validación, repositorio y SQL; revisión de Andrés. |
| `controller/ReservaController.java` | Andrés B03: PRG 303 a `/cliente/reservas/{id}/detalle` | B13 no está integrada. El detalle existente de Daniela filtra por identidad y permiso; se verifican 200 propio y 404 ajeno. Ajuste temporal que debe coordinarse al integrar B13. |
| `ReservaMysqlTest.java` | Andrés B03: actualizar dos conflictos de 503 a 409 y el destino del redirect | Contrato técnico §9 y ruta temporal existente. No se debilitan las reglas ni la autorización. |
| `ReservaHttpConcurrenciaMysqlTest.java` | Luis B04: nueva suite HTTP real | Verifica el núcleo B03 con MySQL; no sustituye repositorios ni añade servicios/controladores de producción. |
| Este documento | Luis B04 | Evidencia, límites y pendientes de su propia tarea. |

### Laboratorio y procedimiento

El clon autorizado no tiene `.env`: el primer intento de `scripts/probar.ps1` se detuvo antes de Maven. Se conservó ese estado. Docker Desktop estaba detenido y se inició; sus servicios operativos arrancaron por su política existente. No se recrearon ni detuvieron.

Se exportó el dev verificado a un directorio temporal fuera del repositorio. Allí se generaron credenciales IT nuevas e independientes. La copia de `compose.pruebas.yaml` usa exclusivamente proyecto/contenedor `la-mesa-b04-session`, volumen `la-mesa-b04-session-data` y puerto `127.0.0.1:3326`; se conservaron el contenedor y volumen IT previos. No se cambió Compose ni configuración privada en el repositorio. Se ejecutó el script oficial sin modificarlo, con su migración V001 y `clean verify`. Para el estado integrado se sincronizaron los fuentes y pruebas de la rama a ese mismo laboratorio; no se copiaron credenciales operativas.

Java 25.0.4.1, Spring Boot 4.2.0, Wrapper 3.9.11 y MySQL 8.4. Las ejecuciones son secuenciales: ninguna suite compite con otra por la secuencia global. Los datos sintéticos con commit quedan únicamente en el volumen exclusivo, sin borrar datos existentes.

### Diseño de la evidencia HTTP

Servidor Spring Boot con puerto TCP aleatorio y `HttpClient` sin seguir redirects automáticamente. Login real, cookies independientes, titulares diferentes y CSRF obtenido de formularios renderizados. No hay `@Transactional` externo en la clase ni mocks de repositorios o servicios.

La instrumentación exclusiva del test envuelve el DataSource real. Una barrera de dos participantes antes del INSERT verifica transacción activa, autocommit desactivado y dos `CONNECTION_ID()` distintos, y deja ejecutar el JDBC original. Cinco repeticiones de la misma mesa/intervalo exigen exactamente 303 y 409, una reserva activa, código único, secuencia incrementada una vez y cero notificaciones parciales (B12 aún no está integrada). No se exigen IDs AUTO_INCREMENT consecutivos.

Otros casos verifican intervalos contiguos concurrentes, selección anteriormente disponible rechazada tras otra creación, 200 del detalle propio y 404 del ajeno, identidad de sesión frente a campos inyectados, rol, acceso anónimo, CSRF ausente/alterado y validación del formulario. La ausencia aislada del permiso propio sigue cubierta por `ReservaMysqlTest` con MockMvc; no se presenta como una revocación de permiso verificada por TCP.

Para rollback se ejecuta el INSERT real y después una consulta a una tabla deliberadamente inexistente en la misma conexión: error técnico MySQL 1146, respuesta 503 y reversión de reserva y secuencia. El fallo previo a INSERT también devuelve 503. Es un error SQL técnico real y controlado; no acredita pérdida de red, caída del servidor ni resultado de commit desconocido. No se interrumpen servicios, alteran tablas ni introducen reintentos. Un bloqueo real de la mesa en otra conexión provoca timeout 1205; el test acota y restaura el timeout de esa sesión y exige 409 sin escritura persistida. Un primer intento de bloquear directamente la secuencia fue rechazado por los privilegios mínimos de la cuenta web; se corrigió el fixture para bloquear la mesa sin ampliar permisos.

Límites: barrera 10 s, conexión HTTP 5 s, petición HTTP 20 s y futuros 30 s. Los códigos internos, SQL y mensajes de proveedor se rechazan en las respuestas examinadas.

### Regresión inicial y hallazgos

`dev` integrado ejecutó **220 pruebas: 219 aprobadas, 1 fallida, 0 errores y 0 omitidas**. No se sumaron resultados históricos de ramas. Compilaron fuentes y tests; los contextos arrancaron sin conflictos de handlers, beans o DTO. El fallo impidió llegar al empaquetado en esa ejecución.

| Clasificación | Hallazgo / seguimiento |
|---|---|
| Críticos | No observados en el alcance ejecutado; no equivale a auditoría integral. |
| Bloqueantes | No está verificada una regresión totalmente verde para publicación; B16 conserva una aserción desactualizada. B07/B11 bloquean el cierre completo de B04. |
| Funcionales | B16 recibe 200 de resultados B02 pero espera `Consultar disponibilidad`, texto de otra pantalla; no se completó su medición HTTP. Registrar para su propietario/B17 sin cambiar la aserción en esta sesión. |
| Funcionales | B02 conserva criterios y selección, pero muestra que el paso 3 está pendiente y no ofrece navegación a B03. Cambio mínimo propuesto para Daniela: formulario GET a `/cliente/reservas/nueva` con `idMesa`, fecha, horas y personas, habilitado con selección válida y permiso; no se modifica su módulo aquí. |
| Menores | Los matchers globales de recepción y la alineación de DTO siguen para coordinación por sus propietarios; no se amplía esta sesión a corregirlos. |
| Visuales/documentales | Textos de avance de B02 y documentación histórica no reflejan toda la integración. Figma, accesibilidad, navegación general y T1–T11 quedan para B17; no se certifican. |

### Dependencias y estado real

B07 remota está en `5d39837fc5cc6988b0472b9d01b952c855a64306` y no es ancestro de dev. No hay B11 integrada ni rama remota B11 publicada en el fetch. No se incorporaron B07 ni servicios provisionales. Quedan pendientes carreras HTTP de creación frente a modificación/reubicación, confirmación y transiciones con los servicios reales de B07/B11.

B04 continúa **parcial**, con creación B03 integrada localmente y verificaciones posteriores aún pendientes. B12/B13 también siguen pendientes para completar HU-04. No se cierra B17 ni se declara revisión humana o publicación aprobada.

### Resultados ejecutados en esta sesión

| Ejecución independiente | Ejecutadas | Aprobadas | Fallidas | Errores | Omitidas |
|---|---:|---:|---:|---:|---:|
| Regresión inicial dev, script oficial `clean verify` | 220 | 219 | 1 | 0 | 0 |
| B04 previa conservada tras merge | 35 | 35 | 0 | 0 | 0 |
| Primera integración B03/B04, antes de agregar timeout HTTP | 55 | 55 | 0 | 0 | 0 |
| Suite ampliada, primer fixture de timeout sin privilegio | 56 | 55 | 0 | 1 | 0 |
| Suite específica corregida B03/B04 | 56 | 56 | 0 | 0 | 0 |
| Regresión final integrada, script oficial `clean verify` | 266 | 265 | 1 | 0 | 0 |

Las cifras son de cada ejecución, no deben sumarse como casos únicos. La primera invocación en el clon sin `.env` no ejecutó pruebas. El error del fixture fue corregido sin cambiar privilegios. La última regresión conserva exclusivamente el fallo previo de B16 por el texto esperado; Maven devuelve `BUILD FAILURE`, por lo que no se declara una regresión verde ni aptitud de publicación.

Desglose específico: 14 `ReservaConcurrenciaMysqlTest`, 17 `TraductorErroresReservaTest`, 4 `ReservaErroresAdviceTest`, 10 `ReservaMysqlTest` y 11 `ReservaHttpConcurrenciaMysqlTest`, todos aprobados. La suite HTTP incluye las cinco repeticiones concurrentes; también volvió a pasar íntegra dentro de la regresión final. Los 266 casos proceden de los reportes actuales del estado integrado.

El empaquetado por separado mediante Wrapper `-B -DskipTests package` terminó con **BUILD SUCCESS** y repaquetado Spring Boot satisfactorio: omite la ejecución de pruebas en ese comando, conserva los resultados anteriores y no transforma su fallo en aprobación. Los fuentes y recursos de `src` del laboratorio se compararon byte a byte con los 164 archivos de la rama local, sin diferencias.

Verificaciones finales: doce referencias académicas y copia SQL intactas mediante `scripts/verificar-referencias.ps1`; `git diff --check` y comprobación de espacios del nuevo test satisfactorias. Solo se modifican los cinco archivos identificados; el índice está vacío. No se incluyen configuración privada, logs con tokens, cachés ni artefactos generados en los cambios. La revisión del diff y patrones sensibles no encontró credenciales o rutas personales nuevas; no sustituye un escáner exhaustivo.

Se compararon checksums de las diez tablas operativas originales antes y después de las pruebas: sin cambios. Los identificadores y tiempos de arranque de los contenedores operativos tampoco cambiaron durante las pruebas. Esta verificación comienza después de iniciar Docker Desktop y no afirma disponer de una fotografía anterior a ese arranque. No se realizaron escrituras de prueba en 3306, cambios de esquema operativo, borrado de volúmenes ni reinicios de servicios para provocar errores.

Propuesta de commit, todavía no ejecutada: `feat(hu-06): integrate reservation conflict handling and HTTP concurrency tests`.

Siguientes pasos: revisión de estos cambios compartidos por Andrés y Daniela; corrección de la aserción B16 por su propietario y regresión verde; conectar B02 con B03; integrar las versiones revisadas de B07/B11 y completar las carreras pendientes; coordinar sustitución del detalle temporal por B13 cuando exista. La publicación queda a decisión de Luis después de revisar el estado real.

## Revisión puntual posterior autorizada por Luis

9 de diciembre de 2026. Se conservan las ejecuciones anteriores como histórico. Luis autorizó corregir exclusivamente la expectativa B16 desactualizada, revisar la integración y repetir la regresión oficial; mantiene prohibidos commit de implementación, push, PR y merge remoto.

Se comprobó el propósito original de B16 en `7690df2`: medir disponibilidad real por `/disponibilidad/resultados`, que entonces devolvía el formulario B01. B02 (`098a2a7`) incorporó la página de resultados. La única diferencia de código de esta revisión es la expectativa del título HTML de esa página en `B16RendimientoMysqlTest`; la comparación automática con HEAD confirmó que no hay otros cambios en esa clase. La coordinación y justificación están en `b16-medicion-rendimiento.md`; la autoría de Andrés se conserva. No se modifican umbrales, carga, tiempos máximos, pool ni condiciones de ejecución.

La revisión de `ReservaService`, `ReservaController` y `ReservaMysqlTest` no exigió más cambios: se conservan exactamente los avances anteriores. El traductor captura únicamente `DataAccessException` y lanza la excepción no comprobada fuera del método transaccional; la escritura/lectura continúa en el único servicio B03. El controlador genera el redirect después de que termine la llamada transaccional. El destino es una ruta interna fija con el ID positivo generado por JDBC, sin URL proporcionada por el formulario. El detalle exige CLIENTE y GESTIONAR_RESERVAS_PROPIAS y consulta por identidad de sesión más ID de reserva; tanto recurso ajeno como inexistente responden 404. Las cinco repeticiones HTTP volvieron a verificar 303 de creación, 200 para el propietario y 404 para otro titular. El ajuste sigue siendo temporal hasta B13.

### Nueva evidencia del conjunto integrado

Se reutilizó exclusivamente el laboratorio privado `la-mesa-b04-session` en 3326, con su configuración y volumen anteriores. Docker Desktop estaba detenido y se inició para ejecutar las pruebas; los contenedores operativos arrancaron por su política existente, sin recreación. El script oficial `scripts/probar.ps1` se ejecutó sin cambios contra la copia temporal con los 164 archivos de `src` idénticos a la rama local.

**Wrapper `clean verify`: 266 ejecutadas, 266 aprobadas, 0 fallidas, 0 errores y 0 omitidas; BUILD SUCCESS.** Duración total 2 min 54 s. Incluye 56 casos B03/B04, de ellos 11 HTTP reales, y los dos casos B16. En esta ocasión la misma ejecución completó el empaquetado y repaquetado Spring Boot: no fue necesario omitir pruebas para construir el JAR.

| Medición B16 de esta ejecución | Resultado |
|---|---|
| 30 solicitudes secuenciales, tras cinco calentamientos | p95 262 ms; máximo 310 ms |
| 10 solicitudes concurrentes | p95 y máximo 425 ms |
| Hikari | máximo configurado 5; pico activo 3; pico en espera 9 |
| Sincronización | 7 ms sobre 108 mesas IT; estados persistidos iguales antes/después |

Todas las muestras medidas cumplieron el límite estricto menor de 3000 ms. Entorno Java 25.0.4.1, Boot 4.2.0 y MySQL 8.4 local; estos datos no acreditan rendimiento de todos los módulos ni un SLA productivo.

Checksums de las diez tablas operativas originales iguales antes/después; IDs y tiempos de arranque de los contenedores operativos sin cambios durante las pruebas. Se conservaron todas las ramas y main en sus commits previos. El diff, su comprobación de espacios y las doce referencias/copia SQL se revisaron de nuevo. No se incluyen secretos, configuración privada ni artefactos generados en el trabajo pendiente de Git.

El fallo de compatibilidad B16 queda resuelto y la regresión integrada está verde. B04 continúa **parcial** por las verificaciones HTTP pendientes contra los módulos reales B07/B11; B02 aún requiere conectar la selección con B03. B12/B13/B14 permanecen con sus propietarios y B17 sigue abierto. Propuesta para revisión de Luis: publicar, solo tras su autorización, este avance parcial mediante commit y PR borrador a dev, dejando explícitas esas dependencias y solicitando revisión de otro integrante. En esta sesión no se ejecuta esa publicación.
