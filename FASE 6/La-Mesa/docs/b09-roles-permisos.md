# B09 — Gestión administrativa de roles y permisos

## Alcance

B09 completa los flujos de revisión de cambios de cuenta y permisos, y la consulta de trazabilidad sobre el RBAC y la auditoría ya existentes. No crea roles, permisos, tablas, triggers ni una implementación alternativa de RBAC. Las operaciones persisten en MySQL mediante `PermisosService`, `AuditService` y los triggers/procedimiento del SQL original.

## Flujos

- `POST /admin/permisos/{rol}/confirmar` presenta las asignaciones, altas y retiros antes de persistir. `POST /admin/permisos/{rol}/guardar` vuelve a validar los identificadores y aplica el cambio.
- `POST /admin/usuarios/{id}/confirmar` muestra rol y estado actuales y propuestos. `POST /admin/usuarios/{id}/guardar` valida de nuevo rol, estado e identificador antes de cambiar la cuenta.
- `GET /admin/auditoria/bitacora` lista responsable, afectado, descripción y fecha. `GET /admin/auditoria/registros/{id}` presenta el detalle acotado del registro. Los eventos sin usuario afectado se identifican como cambios de rol o permiso.

Los POST usan CSRF de Spring Security. Los formularios enlazan solo los campos previstos; las consultas nuevas de confirmación y auditoría son parametrizadas y no devuelven hash, correo, teléfono ni datos de autenticación. La vista existente de usuarios conserva el correo que el portal ya mostraba al administrador. La regla administrativa vigente exige `ROLE_ADMINISTRADOR` y `GESTIONAR_USUARIOS_ROLES`; el controlador añade la misma verificación de método. No se modificó `IamConfig` ni `PortalController`.

Los cambios de permisos bloquean la fila del rol y calculan diferencias dentro del contexto transaccional de auditoría. Las entradas nulas, repetidas, desconocidas o fuera de rango se rechazan. Los cambios de cuenta bloquean la fila afectada, aceptan solo `CLIENTE`, `RECEPCIONISTA` y `ADMINISTRADOR`, y solo `ACTIVO` o `INACTIVO`. Las sesiones se revocan únicamente cuando hubo un cambio real. Una operación sin cambios no crea escrituras ni invalida sesiones.

El controlador compartido aún conserva sus POST administrativos previos. Las vistas de esta rama usan las rutas nuevas de revisión; el controlador compartido no fue alterado por respeto a su coordinación de propiedad.

## Pruebas ejecutadas

Entorno verificado el 9 de diciembre de 2026: Java 25.0.5, Maven Wrapper y base MySQL IT aislada en `127.0.0.1:3326`.

- `scripts/probar.ps1` (`clean verify`): **124 aprobadas, 0 fallidas, 0 errores y 0 omitidas**. El grupo `AdminRolesMysqlTest` aprobó sus cinco casos MySQL; `AdminRolesControllerUnitTest` aprobó el estado sin registros.
- Chrome/Playwright contra la aplicación IT en `18082`: **27 comprobaciones, 0 fallidas**. Cuatro vistas administrativas en 320, 390, 480, 768, 1024 y 1440 px; además, previsualización de cuenta, previsualización de permisos y detalle de auditoría. Se comprobó el enlace de salto, etiquetas, áreas táctiles, desbordamiento horizontal y errores JS.
- La prueba de concurrencia inicia dos cambios de permisos simultáneos sobre el mismo rol, verifica el resultado serializado y restaura las asignaciones originales. La prueba se ejecuta en MySQL; no usa H2.

La vista vacía se comprobó en la prueba unitaria del controlador como lista vacía del modelo. La base IT tenía registros de auditoría, por lo que el navegador ejercitó la tabla y el detalle, no el estado vacío renderizado con una base sin registros.

## Diseño y pendientes

La sesión Figma oficial no concedió acceso a la cuenta de trabajo. Por ello, las vistas se construyeron con el sistema de estilos existente y se verificaron en navegador, pero su correspondencia visual exacta con las pantallas 15, 16 y 17 queda **pendiente de revisión con la referencia oficial**. No se afirma conformidad visual con Figma ni cumplimiento WCAG completo.

Antes de considerar B09 terminada: revisar estas vistas con acceso a Figma, revisar el diff con otro integrante y coordinar cualquier cambio posterior a los mappings compartidos del portal. No se creó PR ni se publicó la rama.
