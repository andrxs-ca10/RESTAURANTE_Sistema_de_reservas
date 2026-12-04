param([switch]$Pruebas)
. "$PSScriptRoot/entorno.ps1"
Entrar-ProyectoLaMesa
$compose='compose.yaml'
if($Pruebas){$compose='compose.pruebas.yaml'}
Get-Content 'database/migrations/V001__recuperacion_acceso.sql' -Raw -Encoding UTF8 | docker compose -f $compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot --batch'
exit $LASTEXITCODE
