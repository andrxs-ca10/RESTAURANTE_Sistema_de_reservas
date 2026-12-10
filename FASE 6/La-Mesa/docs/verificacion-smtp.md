# Verificación de SMTP externo — B14

## Estado: VERIFICADO con Gmail (recepción confirmada por el titular de la cuenta)

| Dato | Valor |
|---|---|
| Fecha | 10/12/2026 (America/Bogota) |
| Rama / base | `hu-09_verificacion-smtp` desde dev `cd89ddf` (incluye B13, B12 y B11) |
| Proveedor | Gmail: `smtp.gmail.com:587`, STARTTLS obligatorio, autenticación con contraseña de aplicación |
| Configuración | `.env` privado (no versionado ni mostrado): `MAIL_MODE=smtp`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD` y `SMTP_FROM` |
| Cuenta receptora | `l***@gmail.com` (la cuenta autenticada; dirección enmascarada, aportada por el equipo para esta verificación) |
| Entorno | App local (`scripts/iniciar-app.ps1`, perfiles `mysql,dev`, puerto 8080) contra la base de desarrollo (3306) |

## Revisión de configuración en el código

- `application-dev.properties` mapea `la-mesa.mail.modo=${MAIL_MODE:local}`; `application-prod.properties` fuerza `smtp`.
- `CorreoRecuperacionService` y `EntregaNotificacionService` usan el buzón local solo si el modo es exactamente `local`. **Cualquier otro valor activa SMTP**: `smtp` es el valor esperado, pero una errata también lo activaría.
- El modo `local` se rechaza fuera de `dev` o junto con `prod`.
- Spring Mail lee `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD`, `SMTP_AUTH` y `SMTP_STARTTLS` (`application-mysql.properties`), con tiempos de espera de 5 s.

## Resultados

### 1. Primeros intentos: autenticación rechazada

Con las dos primeras configuraciones del `.env` (la cuenta `s***@gmail.com`), Gmail rechazó la autenticación. No se forzó el acceso ni se reintentó automáticamente.

| Evidencia | Valor |
|---|---|
| Notificaciones 7 y 8 (reservas 10 y 11, después canceladas) | FALLIDA, sin `fecha_envio`, un solo intento cada una |
| Recuperación de esa cuenta | FALLIDA |
| Diagnóstico de autenticación (un intento, sin envío) | `jakarta.mail.AuthenticationFailedException`: `535-5.7.8 Username and Password not accepted` |
| Causa detectada sin revelar el valor | En el segundo intento, la contraseña configurada no tenía el formato de una contraseña de aplicación (16 caracteres) |

### 2. Envío real aceptado y recibido

Con la configuración corregida (cuenta `l***@gmail.com`):

| Envío | Estado en la base | Recepción |
|---|---|---|
| Notificación de creación de la reserva `RES-20261210-00012` (notificación 9) | **ENVIADA**, con `fecha_envio` | **Recibida** en la bandeja de entrada, ~1:24 a. m. (confirmado por el titular) |
| Recuperación de contraseña (usuario 11; una sola solicitud, sin enfriamiento) | **ENVIADA** | **Recibida** en la bandeja de entrada, ~1:24 a. m. (confirmado por el titular) |

El código de recuperación no se leyó, no se usó y no se registró: la solicitud quedó sin verificar ni usar. No hubo advertencias de correo en el registro de la app. La reserva 12 se canceló después de la prueba, conservando la fila (B11).

### 3. Fallo controlado

La app se relanzó con el mismo JAR y los mismos perfiles, pero con `SMTP_PASSWORD` inválida **solo en la memoria del proceso** (el `.env` no se modificó). Se creó una reserva con una cuenta desechable `b***@test.test`, de modo que no se envió correo a nadie.

| Evidencia | Valor |
|---|---|
| Notificación 10 (reserva 13, cancelada después) | **FALLIDA**, sin `fecha_envio` |
| Registro | Un solo «Notificación 10 rechazada antes de su aceptación por el canal SMTP.» |
| Reenvío | Ninguno: tras 45 s, el mismo estado y un solo intento |

Al terminar, la app se volvió a levantar con la configuración real del `.env`.

## Pruebas automatizadas

`scripts/probar.ps1`: **305 pruebas, 0 fallos y 0 omitidas**. Desde B14, el script fuerza `MAIL_MODE=local` y vacía `SMTP_HOST`, `SMTP_USER` y `SMTP_PASSWORD` **solo en su propio proceso** después de importar el `.env`. Así las pruebas nunca envían correo real a las cuentas ficticias `@test.test`, aunque el `.env` privado configure SMTP. En la ejecución no hubo ninguna referencia a Gmail ni a errores de correo.

## Límites

- ENVIADA significa aceptación técnica por Gmail. La recepción en la bandeja de entrada la confirmó el titular; la app no puede verificarla ni saber si se leyó.
- El remitente es una cuenta personal de Gmail, sin dominio propio ni SPF/DKIM configurados por el proyecto. Gmail puede reescribir el `From`, aplicar límites de envío o clasificar mensajes como spam en otros destinatarios.
- La entrega es de un solo proceso y sin reenvío automático. Un resultado indeterminado queda PENDIENTE para revisión (B12). No se garantiza «exactamente una vez».
- `MAIL_MODE=local` no prueba correo externo.
- Las cuentas de prueba creadas en la base de desarrollo (usuarios 9 y 11, alias y cuenta desechable) se conservan; sus reservas de prueba están canceladas. Pueden recuperar el acceso con el flujo de recuperación.
- Usar credenciales de otro integrante debe estar autorizado por él (AGENTS.md §8). Este documento no contiene direcciones completas, contraseñas, códigos ni secretos.
