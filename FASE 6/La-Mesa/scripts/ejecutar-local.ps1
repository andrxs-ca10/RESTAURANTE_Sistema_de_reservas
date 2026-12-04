param(
    [ValidateSet('sin-bd','mysql')]
    [string]$Perfil = 'sin-bd'
)
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
$claveCreada = $false
try {
    if ($Perfil -eq 'mysql') {
        if (-not $env:DB_URL) {
            $env:DB_URL = 'jdbc:mysql://localhost:3306/reservas_restaurante?connectionTimeZone=America/Bogota&forceConnectionTimeZoneToSession=true'
        }
        if (-not $env:DB_USER) { $env:DB_USER = Read-Host 'Usuario MySQL de la aplicación' }
        if (-not $env:DB_PASSWORD) {
            $secreto = Read-Host 'Contraseña MySQL (entrada oculta)' -AsSecureString
            $puntero = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secreto)
            try { $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($puntero) }
            finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($puntero); $secreto.Dispose() }
            $claveCreada = $true
        }
    }
    # Java 25 puede escribir advertencias en stderr; no son errores PowerShell.
    $ErrorActionPreference = 'Continue'
    & .\mvnw.cmd "-Dspring-boot.run.profiles=$Perfil" spring-boot:run
    $codigo = $LASTEXITCODE
} finally {
    if ($claveCreada) { Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue }
    Pop-Location
}
exit $codigo
