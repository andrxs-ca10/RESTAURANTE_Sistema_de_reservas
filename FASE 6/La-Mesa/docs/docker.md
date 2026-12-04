# Docker y operación local

El entorno usa Docker Desktop y Compose. No se instaló MySQL Server en Windows ni se modificaron contenedores ajenos. Docker Desktop estaba detenido y se inició desde su ejecutable instalado. Diagnóstico real: Docker Engine/CLI 29.7.2, Compose 5.3.1.

## Recursos exclusivos

La aplicación Spring Boot también forma parte de `compose.yaml`: servicio `app`, contenedor `la-mesa-app`, imagen `la-mesa-app:0.1.0` y puerto `127.0.0.1:8081`. Comparte la red interna predeterminada de Compose con MySQL; usa `jdbc:mysql://mysql:3306/reservas_restaurante` con las opciones de conexión existentes. La configuración local de VS Code sigue usando `127.0.0.1:3306` y el puerto HTTP 8080.

| Recurso | Desarrollo | Integración aislada |
| --- | --- | --- |
| Archivo | compose.yaml | compose.pruebas.yaml |
| Proyecto Compose | la-mesa | la-mesa-it |
| Servicio | mysql | mysql |
| Contenedor | la-mesa-mysql | la-mesa-mysql-it |
| Puerto | 127.0.0.1:3306 | 127.0.0.1:3326 |
| Volumen | la-mesa-mysql-data | la-mesa-mysql-it-data |
| Esquema | reservas_restaurante | reservas_restaurante |

Se descargó `mysql:8.4`, resuelta a MySQL 8.4.13 (el log identifica actualización de compilación 8.4.13.1). La referencia reproducible guardada en `.env` y su plantilla es:

```text
mysql:8.4@sha256:8c233bad33d520a7aae1c1e619c3a9775f4a1ba2d463d692fada04ec7f40be00
```

No se usa `latest`. El puerto se publica solo en loopback. El healthcheck autentica al usuario de aplicación y consulta roles: no basta con que el proceso exista. El servicio de desarrollo se reinicia con `unless-stopped`; las pruebas no se reinician automáticamente. Configuración de caracteres utf8mb4, collation utf8mb4_0900_ai_ci, TZ America/Bogota y sesión MySQL -05:00.

## Inicialización

Se usa el mecanismo de la [imagen oficial MySQL](https://hub.docker.com/_/mysql): los archivos de `/docker-entrypoint-initdb.d` solo se procesan sobre un directorio de datos vacío. No se define MYSQL_DATABASE porque el original ya ejecuta CREATE DATABASE y USE.

1. `10-original.sql`: montaje de solo lectura del SQL académico íntegro. Su orden interno crea tablas, rutinas, triggers, vistas y datos.
2. `90-usuario-app.sh`: crea la_mesa_app, con contraseña hexadecimal generada localmente, y privilegios específicos.
3. `95-recuperacion.sql`: montaje de V001, aditiva, para recuperación y registro de migraciones.

Los volúmenes ya inicializados no vuelven a importar el original. `scripts/migrar-bd.ps1` aplica V001 explícitamente en el entorno existente; `-Pruebas` elige únicamente el contenedor de integración. Si una importación falla, conservar el volumen y revisar logs y objetos; no reinicializar ni eliminar datos automáticamente.

Se comprobaron consultas autenticadas después de reiniciar el servicio: las nueve reservas iniciales seguían presentes. La versión del servidor y el usuario efectivo fueron 8.4.13 y la_mesa_app@%, con zona -05:00.

## Credenciales

`.env` contiene secretos generados criptográficamente y está excluido de Git. MYSQL_ROOT_PASSWORD y MYSQL_APP_PASSWORD son independientes; DB_PASSWORD coincide con MYSQL_APP_PASSWORD. Root se usa dentro del contenedor para instalación/diagnóstico, nunca como conexión habitual de Spring Boot.

No ejecutar `docker compose config` sin `--quiet` en informes compartidos: puede expandir los secretos. `docker inspect` completo también incluye el entorno; los scripts de diagnóstico seleccionan solo metadatos necesarios. No cambiar claves de `.env` pensando que eso cambia automáticamente contraseñas ya persistidas en MySQL.

## Sistema completo con Docker Compose

Requisito: Docker Desktop iniciado, con contenedores Linux y Compose. No se necesita Java ni Maven en Windows para esta modalidad. En una copia nueva, preparar primero el entorno siguiendo [la entrega](entrega-avance.md); `scripts/preparar-entorno.ps1` crea `.env` únicamente cuando no existe. `.env.example` contiene marcadores, no credenciales utilizables. Conservar las claves del `.env` existente cuando MySQL ya tenga datos.

Desde la raíz del proyecto:

```powershell
docker compose config --quiet
docker compose up -d --build --wait --wait-timeout 180
docker compose ps
curl.exe -i http://localhost:8081/estado/vivo
curl.exe -i http://localhost:8081/estado/listo
```

Abrir **http://localhost:8081** y usar las mismas cuentas locales del IAM. El servicio `app` espera el healthcheck autenticado de MySQL. Su propio healthcheck exige HTTP 200 en `/estado/listo`, que comprueba la conexión a la base de datos. Ambos servicios se publican exclusivamente en loopback. `APP_HOST_PORT` cambia el puerto Docker; `SERVER_PORT` sigue disponible para la ejecución desde VS Code.

El `Dockerfile` realiza una [construcción multi-stage](https://docs.docker.com/build/building/multi-stage/): compila con [Eclipse Temurin JDK 25](https://hub.docker.com/_/eclipse-temurin) y Maven Wrapper 3.9.11, y copia solamente el JAR a una etapa con JRE 25. Normaliza los finales de línea del Wrapper únicamente dentro de la construcción Linux. Las pruebas que requieren MySQL se ejecutan separadamente con el script existente; no se ejecutan durante `docker build`.

Las dos imágenes de Java están fijadas por digest en el Dockerfile. La etapa de compilación instala `unzip` para que el Wrapper descargue el ZIP correspondiente a su SHA-256 configurado; esa herramienta no se copia a la imagen final.

`.dockerignore` permite únicamente fuentes, POM y Wrapper, con exclusiones adicionales de secretos, correos y temporales. No se envían `.env`, bases de datos, referencias, cachés Maven, `target` ni `.git` al contexto. Las credenciales se suministran como variables al iniciar el contenedor; no se usan argumentos de construcción ni se entrega la clave root al proceso Java.

La aplicación se ejecuta como usuario 10001, sin capacidades Linux, con sistema de archivos de solo lectura y `/tmp` temporal. La salida local del IAM se conserva exclusivamente en el volumen privado `la-mesa-app-mail-data`, montado en `/app/.local-mail`. Para consultar un correo de recuperación local, sin imprimir su contenido en la terminal:

```powershell
docker compose exec app ls -t /app/.local-mail
# Sustituir NOMBRE.eml por el archivo correspondiente; abrirlo solo localmente.
docker cp la-mesa-app:/app/.local-mail/NOMBRE.eml .local-mail/NOMBRE.eml
```

Crear `.local-mail` si no existe antes de copiar. Esta carpeta ya está excluida de Git y del contexto Docker. Los correos contienen códigos privados; no incluirlos en entregas. El volumen evita perderlos al recrear el contenedor. El modo SMTP conserva las variables existentes; esta corrección no verifica un proveedor externo.

Para reconstruir después de cambiar código y para detener conservando todos los datos:

```powershell
docker compose up -d --build --wait --wait-timeout 180 app
docker compose stop app mysql
```

No eliminar volúmenes. El servicio MySQL y su volumen `la-mesa-mysql-data` conservan su configuración previa. En instalaciones existentes, V001 se sigue aplicando mediante el script de migración cuando corresponda; reconstruir la aplicación no reinicializa la base.

Verificación de esta incorporación: imagen construida con Temurin 25.0.5.1 y Wrapper 3.9.11; ambos servicios saludables; HTTP 200 en inicio, login, registro, recuperación y los dos endpoints de estado; acceso comprobado en Chrome a los paneles de los tres roles. `scripts/probar.ps1` completó 45 pruebas, sin fallos, errores ni omisiones, contra la base aislada. El `.env` original permaneció intacto y el JAR del contenedor se revisó sin encontrar valores privados de ese archivo.

## Comandos desde PowerShell en La-Mesa y VS Code

El equipo tiene restringida la ejecución de `.ps1`. Los comandos siguientes habilitan la ejecución **solo en el proceso invocado**, sin modificar la política persistente:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-bd.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verificar-bd.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1
```

El backend se ejecuta en primer plano; Ctrl+C lo detiene. Para usar el JAR ya generado en segundo plano:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1 -EnSegundoPlano
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-app.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-bd.ps1
```

La detención de base de datos conserva el volumen. No se emplean `down -v`, prune ni eliminación de volúmenes. El archivo PID solo permite detener el JAR de esta carpeta; no se detienen otros procesos Java.

Para pruebas, `scripts/probar.ps1` crea/inicia el entorno independiente 3326, aplica V001 allí y ejecuta `clean verify`. Conserva los datos de integración para inspección: registros de pruebas y una reserva por carrera pueden acumularse en ese entorno identificado. No son datos operativos del contenedor de desarrollo.

## MySQL Workbench

Crear una conexión con estos valores:

| Campo | Valor |
| --- | --- |
| Connection Name | La Mesa |
| Connection Method | Standard TCP/IP |
| Hostname | 127.0.0.1 |
| Port | 3306 |
| Username | la_mesa_app |
| Password | Consultar DB_PASSWORD o MYSQL_APP_PASSWORD en `.env` local |
| Default Schema | reservas_restaurante |

No se guardó la contraseña en una configuración compartida ni se editó Workbench. El usuario web no tiene TRIGGER ni DDL; la inspección completa de triggers se hace con el script de diagnóstico que usa la cuenta instaladora dentro del contenedor.
