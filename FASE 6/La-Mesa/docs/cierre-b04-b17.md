# Verificación de cierre B04 y B17

## Estado vigente tras PR #22–24

Ver [validación definitiva](entrega-validacion-definitiva.md): 365 pruebas sin fallos/errores/omisiones, 37 HTTP, Docker y cuatro contextos verificados; correcciones visuales conservadas, B14 externo documentado y B17 de Laura incorporados. La revisión humana y los límites de accesibilidad/compatibilidad permanecen explícitos. Las notas inferiores describen revisiones anteriores y no sustituyen este estado.


Revisión visual posterior al PR #22: [aceptación visual y accesible](aceptacion-visual-final.md). Registra correcciones y 132 medidas focalizadas actuales, conserva las evidencias técnicas inferiores y distingue la comprobación local de la aceptación humana pendiente. No se vuelve a ejecutar la regresión completa por esa revisión de presentación.

## Autorización posterior de publicación

Luis autorizó publicar esta revisión mediante commit y push exclusivamente en la rama de estabilización y PR hacia dev. La comprobación previa no encontró cambios nuevos en origin/dev respecto a `818fb6ef`. Se reutilizan las 364 pruebas y evidencias inferiores: el código coincide con la copia probada, por lo que no se repite la regresión completa. Solo se actualiza esta nota documental. La autorización sustituye la restricción histórica de no publicar de las secciones siguientes; no permite merge ni modificar main, y no representa aprobación de otro integrante ni cierre formal B04/B17.

## Alcance y base

Base actualizada por fast-forward: dev y `hu-06_estabilizacion-integracion-final` en `818fb6ef9bc9ff1701c7a0a9e41a1055967e2146` (PR #21 integrado por Luis). Main se conserva. Luis autoriza completar pruebas HTTP, corregir defectos comprobados de integración y validar el conjunto; no autoriza publicar esta revisión. B14 sigue con su propietaria y no se reimplementa.

Se reutilizan la auditoría de fases 1–5, fuentes y evidencias anteriores. Las 349 pruebas previas se conservan; no se borran ni deshabilitan. Los resultados anteriores son históricos y no se suman a los casos nuevos. No se atribuye aprobación visual ni revisión humana al equipo.

## Cambios y coordinación de archivos

| Componente / propietario original | Cambio autorizado de integración |
|---|---|
| `ReservaHttpConcurrenciaMysqlTest` / Luis B04 | Amplía la misma instrumentación JDBC/HTTP real con B11 y B07, conservando todos los casos previos. |
| `GestionReservaController`, `cliente/editar-reserva.html`, `GestionReservaMysqlTest` / Daniela B11 | Corrige un 403 demostrado al consultar alternativas desde la edición propia sin CONSULTAR_DISPONIBILIDAD. Permite revisar datos y conservar mesa; consulta alternativa solo si está autorizada. Servicio, binder, SQL, propiedad y CSRF no se relajan. |
| Documentación y matriz compartidas | Actualiza estado, evidencia, límites y pendientes de entrega; no sustituye autorías originales ni conformidad ajena. |

La delegación procede de Luis en esta conversación; no se declara conformidad expresa de la propietaria de B11. No se modifica B14 ni se envían mensajes a terceros.

## Casos HTTP añadidos

Catorce casos nuevos sobre servidor TCP, login, CSRF y conexiones MySQL independientes: modificación frente a creación/modificación/reubicación por el mismo destino (3); cancelación frente a confirmación/reubicación/modificación/cancelación de la misma fila (4); modificación frente a confirmación/reubicación de la misma reserva (2); cancelación/liberación frente a creación/modificación/reubicación (3); rollback después del UPDATE real de modificar/cancelar (2). Total verificado B04: 37, incluidos los 23 anteriores.

Se comprueban respuestas 303/409/503 según resultado, dos CONNECTION_ID distintos, transacción activa sin autocommit, código/propietario/secuencia, reservas sin cruces, conservación de canceladas y ausencia de notificaciones nuevas por actualizar. Los fallos posteriores a UPDATE usan un error 1146 real en la misma conexión, sin detener MySQL ni alterar permisos/tablas. No hay mocks de repositorio ni una transacción externa en estas carreras.

Primer intento: 35 de 37 pasaron. Dos expectativas nuevas suponían un ganador fijo: se corrigió la simetría de cancelación/cancelación, y se contempló el deadlock real entre trigger de alta y cancelación. En ese último caso solo se acepta 409 temporal con rollback de cancelación, rechazo del alta y conservación exacta de la reserva; un intento posterior explícito comprueba liberación y reutilización. No se añade retry automático ni se admite éxito con estado indeterminado. No se redujeron pruebas anteriores ni sus límites.

La prueba nueva de permiso falló primero con 403 donde debía existir edición propia; se conserva esa evidencia roja y se verifica la corrección por separado. La transacción del test revierte sus cambios de permisos; nunca usa la base operativa.

## Validación y pendientes

Focalizada final: **52 aprobadas, 0 fallidas, 0 errores y 0 omitidas** (37 HTTP B04 y 15 B11). El esquema tiene tres roles autenticados: visitante es un contexto público, no un cuarto rol inventado en la base.

### Navegador y responsive

Sobre la imagen Docker actualizada: cliente recorrió login, consulta, lista/plano, selección, revisión, creación, comprobante/QR, historial, modificación y cancelación con código conservado, bandeja, perfil y salida. Dos revisiones de una misma selección comprobaron conflicto sin segunda reserva. Recepción: fecha/estado, detalle, confirmar y reubicar con persistencia; alta de mesa sintética, búsqueda por correo y detalle. Administración: inactivación confirmada de una cuenta sintética conservando rol, auditoría con responsable/afectado/fecha y detalle; permisos inspeccionados sin conceder accesos. Visitante accede a inicio/registro/recuperación y es enviado al login al solicitar recursos protegidos.

T1 completo, recuperación, edición de perfil y negativos conservan su evidencia automatizada; no se cambian contraseñas por navegador. T10 sí guardó la inactivación de un fixture IT, nunca una cuenta operativa. La bandeja conserva el aviso original de creación y el estado LOCAL pendiente; no se presenta como entrega externa ni como aviso nuevo por modificar/cancelar.

**19 estados × 6 anchos = 114 medidas válidas**: 17 pantallas principales y 05B/08B, a 320/390/480/768/1024/1440. Ancho real igual al solicitado, sin overflow; título, idioma español y un h1. Se descartaron medidas dirigidas a otra pestaña y se repitieron esas mediciones. Se inspeccionaron visualmente QR y auditoría móviles. No se certifican todas las variantes de error, contraste, lector de pantalla, otros navegadores ni fidelidad Figma completa; se reutiliza B15 con sus límites.

### Docker y persistencia

Build con el Dockerfile existente, Java 25 y usuario no root `10001:10001`; app solo en loopback 18082 y MySQL aislado. Reinicios exclusivos de MySQL IT y app IT, sin eliminar contenedores/volúmenes: reservas cancelada y confirmada/reubicada, notificaciones, mesa y estado de cuenta sintéticos conservaron sus datos. Readiness volvió a 200; el volumen IT se conserva. La app IT se detuvo durante la regresión final para evitar interferencia de su sincronización.

La corrección Windows/Linux CRLF demostrada en PR #21 se conserva, sin volver a alterar SQL. El build Docker omite tests conforme al Dockerfile; la suite completa se ejecuta por separado con el procedimiento oficial.

### Matriz vigente de doce HU y veinte RF

| HU / RF | Validación disponible | Estado técnico local |
|---|---|---|
| 01 / RF01 | Registro, CLIENTE fijo, formatos/duplicados; IAM y 03 | Funcional verificada; revisión visual ejecutada y aceptación humana pendiente. |
| 02 / RF02 | Alta/edición, unicidad, capacidad, estados; B06/T8 | Verificada. |
| 03 / RF03 | SQL real, criterios, lista/plano, selección; B01/B02/T3/T4/B16 | Verificada; rendimiento local, sin SLA productivo. |
| 04 / RF04–06 | Identidad, código/estado SQL, notificación transaccional/afterCommit, QR propio | B03/B12/B13 integrados; B14 externo documentado por su autora, recepción confirmada por titular; límites en entrega definitiva. |
| 05 / RF07–08 | Panel real, orden/fecha/filtros, acciones; B07/T7/HTTP | Verificada. |
| 06 / RF09–10 | 37 HTTP, conexiones independientes, cruces, rollback y terminales | 37 HTTP aprobados también en regresión definitiva; revisión humana del último PR pendiente. |
| 07 / RF11–12 | Modificar/cancelar propias, código/historial/liberación; B11/T5/T6 | Verificada; corregido permiso opcional de consulta. |
| 08 / RF13–14 | Revisar/confirmar, último admin, revocación, auditoría/afectado; B09/IAM/T10 | Verificada; no conformidad humana atribuida. |
| 09 / RF15–16 | Login, bloqueo/sesión, destinos autorizados, logout; T2/T11 | Verificada. |
| 10 / RF17 | Perfil por identidad, validación y duplicados; IAM/11 | Verificada. |
| 11 / RF18 | Portal/historial por titular, orden/estado/detalle/enlaces; B10 | Verificada. |
| 12 / RF19 | Tres criterios parametrizados, vacío/detalle mínimo/permiso; B08/T9 | Verificada. |
| Complemento RF20 | Recuperación local, límites, vencimiento/uso único, BCrypt | Automatizado local; SMTP externo documentado por autora y confirmado por titular, sin leer ni usar código. |

### T1–T11 y fases académicas

T1: alta/duplicados/validación IAM y navegador histórico, inspección pública actual. T2: login/portal actual. T3: selección→POST→comprobante/QR/notificación actual, canal externo pendiente. T4: selección desactualizada y carreras HTTP actuales. T5: horario modificado con código inmutable. T6: cancelación/historial/liberación. T7: recepción real. T8: alta actual y edición/negativos B06 conservados. T9: correo actual y nombre/teléfono/vacío B08. T10: revisión→confirmación→auditoría actual y negativos/revocación B09/IAM. T11: logout y acceso posterior vuelve al login. No se afirma nueva ejecución de Figma Present.

Se conserva el contraste original de fases 1–5: doce HU, veinte RF, ocho RNF y catorce RN. Se actualizan brechas resueltas sin reextraer fuentes ni cambiar requisitos. MVC/JDBC/MySQL, tres roles, estados/intervalos y SQL académico se conservan. RF06/RF20 externos, disponibilidad productiva, aceptación visual/accesible y revisión del equipo no se acreditan solo por tests locales. No se añaden reportes, configuración por pantalla, pagos, cocina ni penalizaciones.

## Regresión y controles finales

`scripts/probar.ps1` ejecutó Wrapper `clean verify` exclusivamente sobre MySQL aislado: **364 aprobadas, 0 fallidas, 0 errores y 0 omitidas; BUILD SUCCESS y empaquetado Spring Boot**, en 5 min 29 s. Son las 349 anteriores más 14 casos HTTP y uno del defecto de permisos. Se contrastaron los totales de cada suite con la evidencia de 349 y se verificó que las líneas de los tests anteriores se conservan, sin eliminaciones ni deshabilitación. Los 200 archivos `src` coinciden byte a byte con la copia probada. No se cambió código después de esa regresión.

B16 conserva todos sus límites: 30 secuenciales, p95 278 ms y máximo 359 ms; 10 concurrentes, p95/máximo 1563 ms; Hikari máximo 5, pico activo 4 y espera 9; sincronización 16 ms sobre 498 mesas, persistencia estable. Todas las muestras bajo el umbral estricto de 3000 ms. Es medición local de disponibilidad y sincronización, no rendimiento completo de producción ni SLA.

Controles finales: doce referencias/copia SQL intactas; `git diff --check`, revisión de archivos nuevos y patrones de secretos sin hallazgos en el alcance; índice vacío. JAR con driver MySQL, sin `.env` ni buzón local. Usuario web distinto de root y sin TRIGGER, SUPER ni ALL PRIVILEGES. Checksums de las diez tablas operativas y IDs/horas de arranque de los contenedores operativos iguales a la evidencia anterior. Ramas conservadas; main intacta, dev actualizada exclusivamente por fast-forward al merge autorizado. Sin commit, push, PR ni merge remoto de esta revisión.

La brecha técnica HTTP B04 con B07/B11 está resuelta y verificada localmente. **El cierre formal B04/B17 sigue pendiente** de revisión humana y publicación autorizada, aceptación visual/accesible final y B14/entrega SMTP externa. No se sustituye trabajo de su propietaria ni se considera correo local como entrega real.

El cierre técnico local no sustituye revisión humana, aceptación visual completa ni entrega SMTP externa B14. No se realizará commit ni publicación en esta revisión.
