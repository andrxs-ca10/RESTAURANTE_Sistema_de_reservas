param([ValidateRange(1024,65535)][int]$Puerto = 3306)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot -Parent
$destino = Join-Path $raiz '.env'
if (Test-Path -LiteralPath $destino) {
    Write-Output '.env ya existe: se conserva sin cambios.'
    exit 0
}

# No generar otras claves sobre una instalación persistida cuya configuración se perdió.
docker info --format '{{.ServerVersion}}' 2>$null | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Iniciar Docker Desktop antes de preparar una instalación nueva.' }
$contenedor = docker ps -aq --filter 'name=^/la-mesa-mysql$'
$volumen = docker volume ls -q --filter 'name=^la-mesa-mysql-data$'
if ($contenedor -or $volumen) {
    throw 'Existe una instalación La Mesa sin .env. Recuperar su configuración privada; no se cambian sus claves ni datos.'
}
if (Get-NetTCPConnection -LocalPort $Puerto -State Listen -ErrorAction SilentlyContinue) {
    throw 'Puerto ocupado. Ejecutar de nuevo con -Puerto y un puerto libre; no se detienen otros servicios.'
}

function Nuevo-SecretoHex {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return ([BitConverter]::ToString($bytes)).Replace('-','').ToLowerInvariant()
}
$root = Nuevo-SecretoHex
$app = Nuevo-SecretoHex
$recuperacion = Nuevo-SecretoHex
$admin = 'Aa1!' + (Nuevo-SecretoHex).Substring(0,24)
$recepcion = 'Aa1!' + (Nuevo-SecretoHex).Substring(0,24)
$cliente = 'Aa1!' + (Nuevo-SecretoHex).Substring(0,24)
$lineas = @(
    'MYSQL_IMAGE=mysql:8.4@sha256:8c233bad33d520a7aae1c1e619c3a9775f4a1ba2d463d692fada04ec7f40be00',
    "MYSQL_HOST_PORT=$Puerto", 'MYSQL_TEST_PORT=3326',
    "MYSQL_ROOT_PASSWORD=$root", 'MYSQL_APP_USER=la_mesa_app', "MYSQL_APP_PASSWORD=$app",
    "DB_URL=jdbc:mysql://127.0.0.1:$Puerto/reservas_restaurante?connectionTimeZone=America/Bogota&forceConnectionTimeZoneToSession=true&characterEncoding=UTF-8",
    'DB_USER=la_mesa_app', "DB_PASSWORD=$app", 'SERVER_PORT=8080', 'SESSION_COOKIE_SECURE=false',
    "RECOVERY_SECRET=$recuperacion", 'DEMO_ACCOUNTS_ENABLED=true',
    "DEMO_ADMIN_PASSWORD=$admin", "DEMO_RECEPCION_PASSWORD=$recepcion", "DEMO_CLIENTE_PASSWORD=$cliente",
    'MAIL_MODE=local', 'SMTP_HOST=', 'SMTP_PORT=587', 'SMTP_USER=', 'SMTP_PASSWORD='
)
# CreateNew impide sobrescribir incluso si otra tarea crea .env durante la comprobación.
$stream = [IO.File]::Open($destino,[IO.FileMode]::CreateNew,[IO.FileAccess]::Write,[IO.FileShare]::None)
$writer = [IO.StreamWriter]::new($stream,[Text.UTF8Encoding]::new($false))
try { $writer.Write(($lineas -join "`n") + "`n") } finally { $writer.Dispose() }
Write-Output '.env privado creado con claves nuevas. Consultarlas solo localmente; no compartir ni versionar.'
