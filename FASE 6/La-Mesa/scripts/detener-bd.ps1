. "$PSScriptRoot/entorno.ps1"
Entrar-ProyectoLaMesa
# Solo el servicio de este proyecto; conserva volumen y datos.
docker compose stop mysql
exit $LASTEXITCODE
