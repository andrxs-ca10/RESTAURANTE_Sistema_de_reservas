param([switch]$EnSegundoPlano,[switch]$Pruebas)
. "$PSScriptRoot/entorno.ps1"
Entrar-ProyectoLaMesa
Importar-EntornoLaMesa
$nombreProceso='app-local'
if($Pruebas){$env:DB_URL=[regex]::Replace($env:DB_URL,'^jdbc:mysql://127\.0\.0\.1:[0-9]+/','jdbc:mysql://127.0.0.1:3326/');$env:SERVER_PORT='18082';$nombreProceso='app-it'
    # La app IT nunca usa SMTP real aunque el .env privado lo configure: buzón local y credenciales vacías solo en este proceso.
    $env:MAIL_MODE='local';$env:SMTP_HOST='';$env:SMTP_USER='';$env:SMTP_PASSWORD=''}
if($EnSegundoPlano){
    $jar=Join-Path (Get-Location) 'target/la-mesa-0.1.0-SNAPSHOT.jar'
    if(-not (Test-Path -LiteralPath $jar)){throw 'Primero compilar con Maven Wrapper verify'}
    $jdk=$env:JAVA_HOME
    if(-not $jdk){$jdk=(Get-ChildItem 'C:\Program Files\Java' -Directory -Filter 'jdk-25*' | Sort-Object LastWriteTime -Descending | Select-Object -First 1).FullName}
    $java=Join-Path $jdk 'bin/java.exe'
    if(-not (Test-Path -LiteralPath $java)){throw 'Configurar JAVA_HOME con JDK 25'}
    if(Get-NetTCPConnection -LocalPort ([int]$env:SERVER_PORT) -State Listen -ErrorAction SilentlyContinue){throw 'El puerto de la aplicación está ocupado; no se intervino el proceso existente'}
    New-Item -ItemType Directory -Force tmp | Out-Null
    $p=Start-Process -FilePath $java -ArgumentList @('-jar',('"'+$jar+'"'),'--spring.profiles.active=mysql,dev') -WindowStyle Hidden -PassThru -RedirectStandardOutput "tmp/$nombreProceso.stdout.log" -RedirectStandardError "tmp/$nombreProceso.stderr.log"
    $p.Id | Set-Content "tmp/$nombreProceso.pid"
    Write-Output 'La Mesa iniciada en segundo plano; consultar /estado/listo y tmp/app.stdout.log'
    exit 0
}
$env:MAVEN_USER_HOME=Join-Path (Get-Location) '.tools/wrapper-cache'
& .\mvnw.cmd '-Dmaven.repo.local=.m2' spring-boot:run '-Dspring-boot.run.profiles=mysql,dev'
exit $LASTEXITCODE
