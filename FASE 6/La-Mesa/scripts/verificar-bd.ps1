. "$PSScriptRoot/entorno.ps1"
Entrar-ProyectoLaMesa
docker compose ps
# Contraseña expandida dentro del contenedor, nunca en argumentos o salida del host.
Get-Content -LiteralPath 'database/docker/verificacion.sql' -Raw -Encoding UTF8 | docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot --batch reservas_restaurante'
exit $LASTEXITCODE
