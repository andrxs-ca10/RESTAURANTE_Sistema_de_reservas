# Informe verificable — etapas 2 y 3

## Docker y MySQL

| Campo | Resultado |
| --- | --- |
| Contenedor | la-mesa-mysql |
| Imagen | mysql:8.4 fijada por digest; servidor 8.4.13 |
| Estado / healthcheck | Running / healthy |
| Puerto | 127.0.0.1:3306 |
| Base de datos | reservas_restaurante |
| Volumen persistente | la-mesa-mysql-data |
| Original instalado | 10 tablas, 5 procedimientos, 16 triggers, 5 vistas |
| Extensión IAM | 3 tablas auxiliares mediante V001; 13 tablas base en total |
| Roles/permisos | 3 roles, 9 permisos, 17 asignaciones conforme al original |
| Persistencia | Reinicio y consultas reales comprobados; 9 reservas iniciales conservadas |

No se instaló MySQL Server en Windows. No se alteró el SQL original, ni se eliminaron volúmenes o bases, ni se intervinieron otros contenedores. La base de pruebas independiente es la-mesa-mysql-it, puerto 3326 y volumen la-mesa-mysql-it-data.

## Spring Boot

Java 25.0.4.1, Spring Boot 4.2.0, Wrapper 3.9.11. **clean verify: BUILD SUCCESS, 45 aprobadas, 0 fallidas, 0 omitidas.** Conexión JDBC como la_mesa_app y arranque con MySQL real correctos. Página pública, login, registro, recuperación y diagnósticos responden 200 en **http://localhost:8080**.

JAR: target/la-mesa-0.1.0-SNAPSHOT.jar. La aplicación de desarrollo queda iniciada en segundo plano, con PID en tmp/app-local.pid y logs en tmp/app-local.stdout.log / stderr.log. Detenerla antes de otra instancia o clean.

## IAM

Implementados registro CLIENTE, login/logout POST, BCrypt, sesiones, CSRF, redirecciones por rol, permisos JDBC efectivos, propiedad de perfil/reservas, bloqueo temporal, recuperación completa con HMAC/límites/uso único, invalidación de sesiones, cuentas demo protegidas por perfil y auditoría transaccional. Se añadieron controladores, servicios, principal, filtro, DTO y validadores; el detalle de clases está en iam.md y el inventario.

Migración: V001__recuperacion_acceso.sql, independiente y aditiva. Pantallas 01–04 y 04B/04C/04D; paneles iniciales protegidos; perfil y administración IAM iniciales. El PDF fue la fuente visual autorizada; logo extraído del PDF y tipografía provisional documentada.

Chrome aprobó 45 comprobaciones de vistas/anchos y el flujo completo, sin errores JS. Se comprobaron ocho pares de contraste. **SMTP real, fidelidad completa a Figma y WCAG completo continúan pendientes.** Los módulos completos de cliente, recepción, plano, notificaciones de reservas y QR pertenecen a las siguientes etapas.

## MySQL Workbench y claves locales

Connection Name: **La Mesa**. Method: **Standard TCP/IP**. Host: **127.0.0.1**. Port: **3306**. Username: **la_mesa_app**. Default Schema: **reservas_restaurante**. Password: consultar **DB_PASSWORD o MYSQL_APP_PASSWORD en .env local**. No se muestra su valor ni se editó Workbench.

Las cuentas demo admin@restaurante.test, recepcion@restaurante.test y ana.torres@correo.test usan respectivamente DEMO_ADMIN_PASSWORD, DEMO_RECEPCION_PASSWORD y DEMO_CLIENTE_PASSWORD de .env. Son claves generadas localmente; un reinicio no sobrescribe hashes reales. Recuperación en desarrollo: buzón privado .local-mail/, sin envío SMTP real.

## Comandos de operación

Desde PowerShell en La-Mesa:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-bd.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1
```

Ctrl+C detiene el backend en primer plano. La instancia dejada en segundo plano y la BD se detienen con:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-app.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-bd.ps1
```

Para repetir pruebas: powershell -NoProfile -ExecutionPolicy Bypass -File scripts/probar.ps1. La opción de política es solo del proceso, no cambia la configuración persistente. No se usan comandos de borrado de volúmenes.

**Etapa 2 completada. Etapa 3: núcleo IAM implementado y validado localmente, con las limitaciones de correo/diseño/accesibilidad indicadas.** Evidencia estructurada sin secretos en evidencias/etapas-2-3.json. No se hicieron commits ni push.
