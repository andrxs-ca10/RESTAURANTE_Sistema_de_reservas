#!/bin/bash
set -eu
# Las claves generadas son hexadecimales: sin interpolación SQL arbitraria.
[[ "$MYSQL_APP_USER" == "la_mesa_app" ]] || { echo 'Usuario de aplicación inesperado' >&2; exit 1; }
[[ "$MYSQL_APP_PASSWORD" =~ ^[a-f0-9]{64}$ ]] || { echo 'Formato de clave de aplicación inválido' >&2; exit 1; }
MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=socket -uroot <<SQL
CREATE USER 'la_mesa_app'@'%' IDENTIFIED BY '${MYSQL_APP_PASSWORD}';
GRANT SELECT ON reservas_restaurante.* TO 'la_mesa_app'@'%';
GRANT INSERT, UPDATE ON reservas_restaurante.usuarios TO 'la_mesa_app'@'%';
GRANT INSERT, UPDATE ON reservas_restaurante.mesas TO 'la_mesa_app'@'%';
GRANT INSERT, UPDATE ON reservas_restaurante.reservas TO 'la_mesa_app'@'%';
GRANT INSERT, UPDATE ON reservas_restaurante.notificaciones TO 'la_mesa_app'@'%';
GRANT INSERT, UPDATE ON reservas_restaurante.roles TO 'la_mesa_app'@'%';
GRANT INSERT, UPDATE ON reservas_restaurante.permisos TO 'la_mesa_app'@'%';
GRANT INSERT, UPDATE, DELETE ON reservas_restaurante.roles_permisos TO 'la_mesa_app'@'%';
GRANT UPDATE ON reservas_restaurante.configuraciones_restaurante TO 'la_mesa_app'@'%';
GRANT EXECUTE ON reservas_restaurante.* TO 'la_mesa_app'@'%';
SQL
