# Notificaciones de reserva — B12 / HU-04 (RF-06)

## Flujo

1. `ReservaService.crear` (B03) llama a `NotificacionReservaService.registrarCreacion(idReserva)` dentro de su misma transacción. El método exige una transacción activa (`Propagation.MANDATORY`).
2. Se inserta una fila en `notificaciones` (tipo `CREACION`, mensaje de hasta 300 caracteres con el código y el intervalo, `estado_envio` PENDIENTE). `UNIQUE(id_reserva)` y una comprobación previa evitan filas repetidas, y un evento repetido no programa otra entrega.
3. Con `TransactionSynchronization.afterCommit` la entrega se encola en el `correoExecutor` existente. **Un rollback no deja fila ni envío**, y nunca se envía correo desde dentro de la transacción.
4. `EntregaNotificacionService.entregar` intenta cada notificación una sola vez por proceso (exclusión en memoria) y solo si sigue PENDIENTE.

## Resultados de entrega

`ResultadoEnvio` es un resultado técnico y no un estado de la tabla:

| Canal | Resultado técnico | `estado_envio` | Reenvío |
|---|---|---|---|
| SMTP | CONFIRMADO (aceptado por el servidor) | ENVIADA + `fecha_envio` | — |
| SMTP | FALLIDO (rechazo previo a la aceptación: SMTP sin configurar, conexión o host, autenticación, dirección o preparación) | FALLIDA | No automático |
| SMTP | INDETERMINADO (por ejemplo, un timeout tras enviar los datos: el servidor pudo aceptar) | PENDIENTE | **No**; log saneado para revisión del responsable |
| LOCAL (`MAIL_MODE=local`, solo con perfil dev) | CONFIRMADO de la escritura en `.local-mail/notificacion-<id>.eml` | PENDIENTE (no es entrega externa) | — |

**Decisión de Daniela: sin migración.** El ENUM del esquema solo admite PENDIENTE, ENVIADA y FALLIDA, así que LOCAL e INDETERMINADO se distinguen en el resultado técnico y en el log, no de forma durable en la base. La bandeja los muestra como «Envío pendiente de confirmación». Distinguirlos de forma persistente requeriría una migración aditiva coordinada con Luis (ampliar el ENUM y el CHECK), que queda propuesta y no aplicada.

Límites:
- `ENVIADA` significa aceptación técnica del servidor, no lectura.
- Tras un reinicio, una fila PENDIENTE no se reenvía automáticamente.
- No se promete «exactamente una vez» frente al proveedor.
- El proveedor SMTP real se decide en B14, así que no se afirma entrega real.

Las notificaciones son solo de creación: el esquema permite una fila por reserva, por lo que modificar o cancelar (B11) no genera otra.

## Bandeja 05B

`GET /cliente/notificaciones` (CLIENTE + `GESTIONAR_RESERVAS_PROPIAS`) lista `v_notificaciones_cliente`, complementada con `notificaciones.id_reserva`, con `WHERE id_cliente = ?` tomado de la sesión y en orden descendente. Muestra el tipo, el mensaje, el código, la fecha, el estado técnico del envío y enlaces al comprobante y al detalle. No hay estados de leído o no leído porque el esquema no los tiene. Se accede desde el panel 05.

## Cambios coordinados

| Archivo (propietario) | Cambio |
|---|---|
| `ReservaService` (Andrés, B03) | Nueva dependencia `NotificacionReservaService` y una llamada a `registrarCreacion` dentro del mismo `try`, de modo que un error se traduce y revierte toda la creación. |
| `ReservaHttpConcurrenciaMysqlTest` (Luis, B04) | Tras una creación exitosa espera **una** notificación (antes, cero). |

## Pruebas

**`NotificacionReservaMysqlTest`** (modo local):
- fila registrada en la transacción y sin entrega antes del commit; archivo tras el commit; la fila sigue PENDIENTE y sin fecha;
- rollback: ni fila ni archivo;
- evento repetido: una fila, un archivo y un nuevo intento OMITIDO;
- `MANDATORY` sin transacción;
- bandeja solo con lo propio, estado vacío y accesos sin sesión, de recepción o sin permiso.

**`EntregaNotificacionSmtpMysqlTest`** (`JavaMailSender` simulado, sin credenciales):
- aceptado → ENVIADA con fecha;
- conexión rechazada → FALLIDA;
- autenticación rechazada → FALLIDA;
- timeout → PENDIENTE y sin segundo envío;
- clasificación de errores.

Las pruebas que hacen commit usan clientes y mesas nuevos y, al terminar, cancelan sus reservas y desactivan sus mesas.
