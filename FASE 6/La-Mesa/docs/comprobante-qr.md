# Comprobante y QR de reserva — B13 / HU-04

## Alcance

| Ruta | Respuesta | Regla |
|---|---|---|
| `GET /cliente/reservas/{id}/comprobante` | Pantalla 08B (`cliente/comprobante.html`): código, estado, fecha, horario, mesa, personas e imagen del QR. | CLIENTE + `GESTIONAR_RESERVAS_PROPIAS` y titular por sesión. |
| `GET /cliente/reservas/{id}/qr` | `image/png` generado en memoria con ZXing 3.5.4 (ya incluido en el POM); contenido = `codigo_unico`. | Misma validación de titular, aunque la página ya se haya autorizado. `Cache-Control: no-store, private`. |

- **Autorización:** `ComprobanteService` aplica `@PreAuthorize` y una transacción de solo lectura, toma la identidad de `AuthService.identidad()` y reutiliza `ReservaRepository.buscarPropia` (B03).
- **Errores:** una reserva ajena o inexistente da 404 (`RecursoNoEncontradoException`) sin confirmar que exista. Un id fuera del rango INT positivo da 400. Sin permiso o con otro rol, 403; sin sesión, al login.
- **QR sin datos personales:** no incluye nombre, correo, teléfono ni secretos, no se guarda en la base y no habilita una búsqueda pública por código.
- **Reservas terminadas:** una reserva cancelada o finalizada conserva su comprobante solo como consulta, con un aviso.

## Cambios coordinados

| Archivo (propietario) | Cambio |
|---|---|
| `ReservaController` (Andrés, B03) | Tras crear, redirige con 303 a `/cliente/reservas/{id}/comprobante` en lugar del redirect temporal a `/detalle`. |
| `ReservaMysqlTest` (Andrés) | El patrón de redirección esperado pasa a `/cliente/reservas/*/comprobante`. |
| `ReservaHttpConcurrenciaMysqlTest` (Luis, B04) | La URL esperada termina en `/comprobante`. Además se corrigió el fixture `loginOtro()`: el teléfono usaba `substring(0, 15)` sobre `System.nanoTime()`, que falla cuando ese valor tiene menos de 15 dígitos; ahora se completa con ceros. Las aserciones no cambian. |

En archivos propios:
- **07:** «Continuar con Mesa X» lleva a la pantalla 08.
- **Panel, historial y detalle (B10):** enlazan «Ver comprobante».
- **`HistorialReservaItem`:** el estado pasa a `EstadoReserva`.
- **`detallePropio`:** devuelve `ReservaResumen`.

## Pruebas

`ComprobanteQrMysqlTest` (MySQL 3326) cubre:
- página propia con sus datos y la imagen del QR;
- el PNG decodificado con el `QRCodeReader` de ZXing coincide con `codigo_unico`;
- cabeceras `image/png` y `no-store, private`;
- reserva cancelada;
- reserva ajena o inexistente → 404 en HTML y en PNG;
- id inválido → 400;
- sin sesión, recepción, administración y cliente sin permiso;
- servicio llamado sin autenticación o sin permiso;
- ausencia de escrituras en reservas y notificaciones;
- flujo HTTP 07 → 08 → POST → 303 → 08B → QR válido.
