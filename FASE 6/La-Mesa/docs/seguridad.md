# Seguridad y verificación

## Medidas implementadas

- Spring Security, proveedor DAO y BCrypt; sin algoritmos de hashing propios.
- CSRF activo en formularios y logout; cookies protegidas, migración de sesión y caducidad tras cambios de seguridad.
- Roles y permisos de MySQL comprobados en rutas y servicios; registro público siempre CLIENTE.
- Identidad personal tomada del principal; consultas con parámetros y control de propiedad.
- Códigos SecureRandom protegidos por HMAC con secreto independiente, caducidad, intentos, uso único, reenvío controlado y límites serializados.
- Respuestas neutrales de login/recuperación; SMTP asíncrono y códigos fuera de logs.
- Auditoría sobre la conexión enlazada a la transacción. @usuario_actual se limpia en finally, incluso al fallar; si no se puede limpiar, se aborta la conexión.
- Cuenta SQL sin privilegios globales, DDL o TRIGGER; instalación y migraciones separadas.
- Thymeleaf escapa datos; CSP limita scripts/estilos a recursos propios y bloquea objetos, bases externas y enmarcado.
- Errores 403/404 sin excepciones, SQL ni secretos en la respuesta.

## Alcance comprobado

Las pruebas Java/MySQL cubren registro, duplicados, validación, login por rol, claves incorrectas, inactividad, bloqueo/expiración/reinicio, escalamiento, propiedad de reservas y perfil, cambios de permisos/estado con invalidación de sesión, CSRF, logout, recuperación válida/incorrecta/vencida/reutilizada, límites y auditoría con excepción. Las carreras de reserva y registro se ejecutan con conexiones reales, sin H2.

La automatización de Chrome añade comprobaciones HTTP reales y del flujo en formularios. No equivale a una auditoría de penetración completa ni al cumplimiento de todos los criterios WCAG. Ver la evidencia ejecutada en `pruebas.md` y `evidencias/etapas-2-3.json`.

## Configuración y pendientes de producción

No versionar `.env`, `.local-mail/`, logs ni archivos PID. El cargador de entorno del backend solo importa sus variables necesarias; no entrega MYSQL_ROOT_PASSWORD al proceso Java. Las claves de demostración se habilitan exclusivamente en dev, nunca con prod.

Usar mysql,prod, HTTPS y un gestor privado de secretos para despliegue; configurar SMTP real y validar su entrega antes de ofrecer recuperación al público. No combinar dev con prod. Revisar proxies de confianza, limitación adicional en el servidor frontal y operación de copias de seguridad al preparar el despliegue final.

Se conserva la información de pruebas: no se borran volúmenes ni datos operativos para reinicializar el entorno. La retención/purga controlada de procesos de recuperación expirados deberá definirse para operación prolongada; no se introdujo una tarea de borrado automático.
