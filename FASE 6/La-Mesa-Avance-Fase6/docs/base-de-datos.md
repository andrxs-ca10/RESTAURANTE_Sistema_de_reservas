# Base de datos verificada

El SQL académico permanece intacto en `reference/FASE 4/` y `database/original/`. Fue importado directamente por la imagen oficial en un volumen nuevo. No hubo incompatibilidades de importación con MySQL 8.4.13, ni necesidad de corregir el original. Referencia de compatibilidad revisada: [cambios de MySQL 8.4](https://dev.mysql.com/doc/refman/8.4/en/upgrading-from-previous-series.html). La evidencia funcional procede de la ejecución local, no de esa documentación.

## Estructura original

Diez tablas: usuarios, roles, permisos, roles_permisos, registros_cambio, mesas, reservas, notificaciones, configuraciones_restaurante y secuencias_reserva. Se verificaron sus claves primarias, ocho relaciones foráneas, siete restricciones únicas con nombre, diecisiete CHECK, cinco columnas ENUM de tablas base e índices de soporte. `verificacion.sql` obtiene los metadatos reales y columnas de los índices para revisión. No había reservas huérfanas.

Cinco procedimientos: sp_validar_reserva, sp_actualizar_estado_mesa, sp_sincronizar_estados_mesas, sp_mesas_disponibles y sp_registrar_cambio.

Dieciséis triggers: cinco sobre reservas (bi, bu, ai, au, bd), trg_mesas_capacidad_bu, trg_usuarios_rol_au, tres de roles, tres de permisos y tres de roles_permisos. Se inspeccionaron mediante la cuenta instaladora.

Cinco vistas: v_panel_reservas, v_historial_cliente, v_reservas_activas_cliente, v_catalogo_mesas_publico y v_notificaciones_cliente.

Los datos originales dieron ocho usuarios, ocho mesas, nueve reservas y un registro de auditoría. Hay tres roles y nueve permisos, con diecisiete asignaciones: tres CLIENTE, cinco RECEPCIONISTA y nueve ADMINISTRADOR, exactamente conforme al original. Los hashes ficticios se sustituyen únicamente mediante el mecanismo de desarrollo documentado en `iam.md`.

## Privilegios

la_mesa_app tiene SELECT y EXECUTE sobre el esquema, INSERT/UPDATE en las tablas operativas requeridas, UPDATE en configuración y DELETE limitado a roles_permisos para revocar asignaciones. No tiene privilegios globales, CREATE, ALTER, DROP, TRIGGER, GRANT OPTION ni borrado de usuarios o reservas. Los triggers y procedimientos ejecutan la auditoría con su definidor instalador.

El validador de arranque comprueba el contrato accesible al usuario web y las filas esenciales. La inspección completa de triggers se separó porque MySQL exige privilegios que también permiten modificarlos. No se concedió TRIGGER a la aplicación para satisfacer un diagnóstico. La presencia de metadatos no sustituye las pruebas de comportamiento ejecutadas contra MySQL real.

## Migración V001

`database/migrations/V001__recuperacion_acceso.sql` añade tres tablas, sin alterar las diez académicas:

- migraciones_aplicadas: versión y momento de aplicación.
- limites_recuperacion: filas de bloqueo transaccional por clave HMAC, para serializar solicitudes concurrentes.
- recuperaciones_acceso: usuario opcional, identificadores protegidos, código y concesión HMAC, vigencia, intentos, verificación, uso único y resultado de entrega.

La migración crea índices y una FK a usuarios y concede únicamente INSERT/UPDATE adicionales a la cuenta web. Usa CREATE TABLE IF NOT EXISTS y registro de versión para poder reaplicarse sin borrar datos. No es un reparador automático de estructuras parcialmente alteradas: inspeccionar y detenerse ante cualquier error. Se aplica con root mediante el script, nunca durante una petición web. Después de V001 hay trece tablas base: diez originales y tres auxiliares IAM.

## Reglas probadas

`ReglasMysqlTest` ejecuta sobre el contenedor 3326: unicidad de correo/teléfono/número de mesa, capacidad positiva y suficiente, horario, anticipación, exclusión de INACTIVA/MANTENIMIENTO, intervalos contiguos, conflicto, código único, modificación y reubicación con revalidación, cancelación/liberación, rechazo de reactivación, historial, sincronización, permisos y auditoría. Los rechazos comprueban códigos SQL concretos, para no confundir un error de privilegios con una regla de negocio.

Dos conexiones reales compiten por una mesa nueva: exactamente una transacción confirma. La segunda se rechaza por conflicto/deadlock y no deja otra reserva activa. Hay también una carrera de registro de correo: una cuenta se crea y la otra solicitud recibe duplicidad.

Las pruebas de escritura se aíslan en transacciones con rollback cuando es posible. Las carreras requieren commit y permanecen exclusivamente en la base de integración identificada. No se usa H2. El backend aún no expone creación/modificación de reservas: esas pantallas y servicios pertenecen a la etapa 5.
