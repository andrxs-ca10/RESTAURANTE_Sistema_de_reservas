# B04 — Concurrencia y errores seguros de reservas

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
