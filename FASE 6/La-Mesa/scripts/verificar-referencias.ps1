$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot -Parent
$manifiesto = Get-Content -LiteralPath (Join-Path $raiz 'docs/referencias-manifiesto.json') -Raw -Encoding UTF8 | ConvertFrom-Json
foreach ($archivo in $manifiesto.archivos) {
    $ruta = Join-Path (Join-Path $raiz 'reference') $archivo.archivo
    $hash = (Get-FileHash -LiteralPath $ruta -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($hash -ne $archivo.sha256) { throw "Referencia alterada: $($archivo.archivo)" }
}
$sqlReferencia = Join-Path $raiz 'reference/FASE 4/fase4_reservas_restaurante_mysql_corregido.sql'
$sqlCopia = Join-Path $raiz 'database/original/fase4_reservas_restaurante_mysql_corregido.sql'
if ((Get-FileHash -LiteralPath $sqlReferencia).Hash -ne (Get-FileHash -LiteralPath $sqlCopia).Hash) {
    throw 'La copia SQL difiere de la referencia'
}
Write-Output "OK: $($manifiesto.archivos.Count) referencias y copia SQL intactas; revisión $($manifiesto.revision)"
