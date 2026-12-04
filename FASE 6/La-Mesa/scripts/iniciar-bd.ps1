$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/entorno.ps1"
Entrar-ProyectoLaMesa
docker compose up -d --wait --wait-timeout 180 mysql
if ($LASTEXITCODE -ne 0) { throw 'MySQL no inició: revisar logs; no borrar el volumen' }
docker compose ps
