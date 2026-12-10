. "$PSScriptRoot/entorno.ps1"
Entrar-ProyectoLaMesa
Importar-EntornoLaMesa
# Las pruebas nunca usan SMTP real aunque el .env privado lo configure: buzón local y credenciales vacías solo en este proceso.
$env:MAIL_MODE='local';$env:SMTP_HOST='';$env:SMTP_USER='';$env:SMTP_PASSWORD=''
docker compose -f compose.pruebas.yaml up -d --wait --wait-timeout 180 mysql
if ($LASTEXITCODE -ne 0) { throw 'No está saludable la base aislada de integración' }
& "$PSScriptRoot/migrar-bd.ps1" -Pruebas
if ($LASTEXITCODE -ne 0) { throw 'Falló migración de pruebas' }
$env:DB_URL=[regex]::Replace($env:DB_URL,'^jdbc:mysql://127\.0\.0\.1:[0-9]+/','jdbc:mysql://127.0.0.1:3326/')
$env:LA_MESA_MYSQL_IT='true'
$env:LA_MESA_DB_RULES='true'
# Cachés locales para ejecución reproducible en el entorno de desarrollo actual.
$env:MAVEN_USER_HOME=Join-Path (Get-Location) '.tools/wrapper-cache'
& .\mvnw.cmd '-Dmaven.repo.local=.m2' -B clean verify
exit $LASTEXITCODE
