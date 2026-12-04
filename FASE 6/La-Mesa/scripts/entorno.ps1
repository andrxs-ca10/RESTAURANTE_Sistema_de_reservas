$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
function Importar-EntornoLaMesa {
    $archivo = Join-Path (Split-Path $PSScriptRoot -Parent) '.env'
    if (-not (Test-Path -LiteralPath $archivo)) { throw 'Falta .env privado' }
    foreach ($linea in Get-Content -LiteralPath $archivo -Encoding UTF8) {
        if ($linea -match '^((?:DB_|SMTP_|DEMO_)[A-Z0-9_]+|SERVER_PORT|SESSION_COOKIE_SECURE|RECOVERY_SECRET|MAIL_MODE)=(.*)$') {
            [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
        }
    }
}
function Entrar-ProyectoLaMesa { Set-Location (Split-Path $PSScriptRoot -Parent) }
