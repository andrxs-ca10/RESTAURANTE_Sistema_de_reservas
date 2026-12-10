# B17 — Validación UI, regresión de pantallas del cliente y documentación (Daniela)

Nota posterior de integración: se conserva este informe y sus capturas como evidencia de Laura. Los resultados definitivos, corrección del espaciado del código de reserva y límites vigentes se registran en [validación definitiva](entrega-validacion-definitiva.md); sus 365 pruebas no se suman a los totales históricos inferiores.


Fecha: 10/12/2026. Rama `hu-11_pruebas-ui-documentacion` desde dev `e8c7123` (incluye B13, B12, B11 y B14).

## Alcance y documentos que no se repiten

Esta parte de B17 cubre solo lo que faltaba:
- la regresión en navegador de las pantallas del cliente sobre el dev integrado (Luis ajustó B02 y B11 durante la estabilización);
- la auditoría UI de esas pantallas;
- las evidencias UI nuevas;
- el [manual de usuario](manual-usuario.md).

El estado general, la matriz de HU/RF, T1–T11 completos, Docker, las carreras HTTP y la regresión de 364 pruebas están en los documentos de Luis y Andrés:
- [cierre B04/B17](cierre-b04-b17.md) (estado vigente);
- [auditoría de fases 1–5](auditoria-cumplimiento-fases-1-5.md);
- [entrega técnica](entrega-integracion-final.md);
- [estabilización](estabilizacion-integracion-final.md);
- [regresión backend de Andrés](b17-regresion-backend.md).

T7–T10 (recepción y administración) siguen documentados allí.

**Actualización de estado:** esos documentos dan B14 como pendiente porque son anteriores al PR #23. La entrega SMTP externa ya está verificada con Gmail: notificación de reserva y recuperación aceptadas y recibidas, más un fallo controlado sin reenvío (ver [verificación SMTP](verificacion-smtp.md)).

## Entorno

App IT (`scripts/iniciar-app.ps1 -Pruebas`, puerto 18082) contra MySQL 3326, con Chrome y Playwright 1.62.1 (guion fuera de Git) y un cliente nuevo `@test.test`. En el registro de la app IT no hubo ninguna referencia a SMTP: el correo estuvo en modo local (ver «Cambio coordinado»).

## Regresión de mis pantallas

| Caso | Recorrido | Resultado |
|---|---|---|
| T1 | Registro → login → 05 | OK |
| T2 | Panel 05 vacío con acceso a 05B | OK |
| T3 | 07 con teclado (Espacio y flechas) → 07B → «Continuar con Mesa N» → 08 → 08B → 09 → 05B | OK. QR cargado; `/qr` responde `image/png` con `no-store`; la reserva aparece en 09 y su aviso en 05B como «Envío pendiente de confirmación» (modo local, no ENVIADA). La decodificación del QR la cubre `ComprobanteQrMysqlTest`. |
| T4 | Dos pestañas confirman la misma mesa y horario | OK. La segunda respuesta es HTTP 409 y en 09 solo hay una reserva por esa selección. |
| T5 | 09 → detalle → 10 → «Ver mesas para estos datos» → «Guardar cambios» → 10B | OK. Código conservado y nuevo horario aplicado. |
| T6 | Detalle → confirmar cancelación | OK. Cancelada en 09, sin acciones y con la mesa de nuevo disponible en ese intervalo. |
| T11 | Cerrar sesión → `/cliente` | OK. Redirige al login. |
| Sin JS | 07 → «Continuar» → 08 con radios nativos | OK |

## Auditoría UI (criterios de B15)

11 pantallas o estados × 6 anchos (320, 390, 480, 768, 1024 y 1440) = **66 medidas, 0 hallazgos**, 0 errores de JavaScript. Pantallas o estados auditados: 05 (vacío y con reserva), 07, 07B, 08B, 09 (con datos y con una cancelada), 05B, 10, 10B y la confirmación de cancelación.

Criterios:
- sin overflow horizontal;
- controles de al menos 48 px de alto (los enlaces dentro de un texto se tratan aparte);
- campos con nombre accesible;
- contraste de texto de 4,5:1, o 3:1 en texto grande;
- espaciado de texto (1.4.12) sin recortes nuevos;
- un solo `h1`;
- primer Tab en «Saltar al contenido»;
- indicador de foco visible.

Los campos de fecha y hora quedan fuera de la medición automática del foco por el artefacto de sus subpartes, ya verificado como visible en [validación responsive](validacion-responsive.md).

No es una certificación WCAG: no se probó con lector de pantalla, otros navegadores ni usuarios reales.

## Observaciones en pantallas de otros propietarios (propuestas, sin editar)

| Pantalla | Observación | Propietario | Propuesta |
|---|---|---|---|
| Recepción, «Reservas del día» (1440 px) | La columna «Código» se ve con un espaciado de letras muy amplio; parece que hereda la regla `.codigo` de `la-mesa.css`, pensada para el campo del código de recuperación. | Andrés (B07) / Luis (`la-mesa.css`) | Usar una clase propia para el código de reserva en la tabla. |
| Administración, «Roles y permisos» (1440 px) | Los enlaces Usuarios, Roles y Registro quedan pegados al borde izquierdo, sin margen. | Andrés (B09) | Alinearlos con el contenedor de la página. |

Las brechas visuales frente a Figma de B15 siguen vigentes en [validación responsive](validacion-responsive.md).

## Evidencias versionadas (`evidencias/ui/`, datos ficticios)

| Archivo | Pantalla |
|---|---|
| `resultados-continuar-1440.png` | 07B con una mesa elegida y «Continuar con Mesa N» |
| `comprobante-390.png` | 08B con QR |
| `notificaciones-390.png` | 05B |
| `editar-reserva-768.png` | 10 |
| `detalle-modificada-390.png` | 10B |
| `confirmar-cancelacion-390.png` | Confirmación de cancelación |
| `recepcion-panel-1440.png` | Panel de recepción (para el manual) |
| `admin-permisos-1440.png` | Roles y permisos (para el manual) |

## Cambio coordinado

`scripts/iniciar-app.ps1` (Luis): con `-Pruebas`, fija `MAIL_MODE=local` y vacía `SMTP_HOST`, `SMTP_USER` y `SMTP_PASSWORD` solo en ese proceso. Es el mismo criterio que B14 aplicó a `probar.ps1`. Así la app IT nunca envía correo real con un `.env` configurado para SMTP.

## Pruebas automatizadas

`scripts/probar.ps1`: **364 pruebas, 0 fallos y 0 omitidas**, BUILD SUCCESS. Coincide con el total vigente del cierre de Luis.
