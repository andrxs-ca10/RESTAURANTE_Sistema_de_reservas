# Docker y operación local

El entorno usa Docker Desktop y Compose. No se instaló MySQL Server en Windows ni se modificaron contenedores ajenos. Docker Desktop estaba detenido y se inició desde su ejecutable instalado. Diagnóstico real: Docker Engine/CLI 29.7.2, Compose 5.3.1.

## Recursos exclusivos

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

## Comandos desde PowerShell en La-Mesa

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
