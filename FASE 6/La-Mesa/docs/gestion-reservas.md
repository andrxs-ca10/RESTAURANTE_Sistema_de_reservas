# Modificar y cancelar reservas propias — B11 / HU-07

## Rutas

| Ruta | Pantalla / resultado | Regla |
|---|---|---|
| `GET /cliente/reservas/{id}/editar` | 10: datos actuales (código inmutable). Con `fecha`, `horaInicio`, `horaFin` y `personas` consulta mesas para los nuevos datos con `DisponibilidadService`, y siempre ofrece «Mantener mesa actual». | Propia y activa (PENDIENTE o CONFIRMADA). Ajena o inexistente → 404; terminada → 409. |
| `POST /cliente/reservas/{id}/modificar` | `ModificarReservaForm` (`idMesa`, `fecha`, `horaInicio`, `horaFin`, `personas`; binder con lista blanca) → 303 a `/detalle?modificada` (10B). | CSRF. Errores de formato o una fecha pasada vuelven al formulario. |
| `POST /cliente/reservas/{id}/cancelar` | Sin campos de negocio → 303 a `/detalle?cancelada`. | CSRF; propietario y estado activo. |

El detalle muestra «Modificar» y una confirmación de cancelación con `<details>` (sin JavaScript) solo si la reserva está activa. El historial enlaza «Modificar» en las reservas activas.

## Transacción y reglas

`GestionReservaService` (`@PreAuthorize` CLIENTE + `GESTIONAR_RESERVAS_PROPIAS`) usa la identidad de `AuthService.identidad()` y, dentro de una `@Transactional`:

1. `SELECT estado FROM reservas WHERE id_reserva=? AND id_cliente=? FOR UPDATE` (`GestionReservaRepository.bloquearPropia`). Si no hay fila → 404; si está terminada → `ReservaReglaException` (409).
2. `UPDATE` de mesa, fecha, horas y personas, o `UPDATE estado='CANCELADA'`, con `WHERE id_reserva=? AND id_cliente=? AND estado IN ('PENDIENTE','CONFIRMADA')`. Nunca toca `codigo_unico`, `id_cliente` ni hace `DELETE`.
3. `trg_reserva_bu` revalida en MySQL el horario, la anticipación (RN-05), la capacidad, el servicio, los cruces (RN-01, excluyendo la propia reserva) y las transiciones (RN-08). Los errores SQL se traducen con `TraductorErroresReserva` (409 de regla o conflicto temporal; 503 de infraestructura) y revierten todo.
4. Se vuelve a leer el resultado con `ReservaRepository.buscarPropia` en la misma transacción.

No se crea un segundo `ReservaService` ni se replican reglas en Java, más allá de validar el formato y que la fecha no sea pasada. La cancelación conserva la fila y su historial, libera el intervalo y no se puede reactivar. No hay penalizaciones. Modificar o cancelar no genera otra notificación, porque el esquema solo permite una por reserva (B12).

## Pruebas

**`GestionReservaMysqlTest`** (transacción revertida, reloj fijo):
- formulario propio con CSRF y opción de mantener la mesa;
- consulta de mesas para los nuevos criterios;
- ajena o inexistente → 404; terminada → 409;
- la modificación conserva id y código;
- se ignoran `codigoUnico`, `estado` e `idCliente` enviados;
- sin CSRF → 403;
- CANCELADA y FINALIZADA → 409 sin cambios;
- conflicto con otra reserva → 409 y rollback;
- anticipación, horario y capacidad revalidados;
- fecha pasada e intervalo invertido;
- la cancelación conserva la fila, libera el intervalo (otro cliente puede reservarlo) y no se repite;
- acciones del detalle según el estado;
- accesos sin sesión, de personal o sin permiso, y servicio sin autenticación.

**`GestionReservaConcurrenciaMysqlTest`** (transacciones confirmadas en paralelo):
- dos modificaciones hacia el mismo hueco: solo una se confirma;
- modificar y cancelar a la vez: quedan serializadas, la reserva termina CANCELADA con su código intacto.
