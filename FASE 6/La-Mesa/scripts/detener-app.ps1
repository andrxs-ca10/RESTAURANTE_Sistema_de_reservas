param([switch]$Pruebas)
. "$PSScriptRoot/entorno.ps1"
Entrar-ProyectoLaMesa
$archivoPid='tmp/app-local.pid'
if($Pruebas){$archivoPid='tmp/app-it.pid'}
if(-not (Test-Path $archivoPid)){Write-Output 'Sin proceso en segundo plano registrado; usar Ctrl+C si se inició en terminal';exit 0}
$identificador=[int](Get-Content $archivoPid)
$p=Get-CimInstance Win32_Process -Filter "ProcessId=$identificador" -ErrorAction SilentlyContinue
$jar=Join-Path (Get-Location) 'target/la-mesa-0.1.0-SNAPSHOT.jar'
if($p -and $p.CommandLine -match [regex]::Escape($jar)) {Stop-Process -Id $identificador;Write-Output 'Proceso de La Mesa detenido'}
elseif($p){throw 'El PID pertenece a otro proceso: no se intervino'}
