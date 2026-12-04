# Registro histórico de la primera ejecución

# Pruebas y evidencia — etapas 1 y 2

Ejecución: 2 de diciembre de 2026, America/Bogota. No se certifica el sistema completo ni el SQL en MySQL real.

## Entorno comprobado

| Comando / elemento | Resultado observado |
| --- | --- |
| java -version | Java 25.0.4.1 LTS |
| javac -version | javac 25.0.4.1 |
| mvn -version | No disponible en PATH |
| git --version | 2.53.0.windows.1 |
| .\mvnw.cmd -version | Maven 3.9.11 usando JDK 25.0.4.1; descarga y checksum del Wrapper correctos |
| mysql --version | Cliente 8.0.45 de MySQL Workbench; no prueba un servidor |
| Servicio/proceso MySQL y puerto 3306 | No detectados durante la inspección local |
| Docker | CLI disponible; motor no disponible |
| DB_URL, DB_USER, DB_PASSWORD | Ausentes en la inspección inicial; no se imprimieron valores |

## Compilación y pruebas automatizadas

Se ejecutó `verify` con Maven 3.9.11 temporal y después con el Wrapper oficial, Java 25 y repositorio de dependencias local al proyecto. Comando final (después de descargar dependencias):

```powershell
$env:MAVEN_USER_HOME = Join-Path (Get-Location) '.tools/wrapper-cache'
.\mvnw.cmd '-Dmaven.repo.local=.m2' -o -B verify
```

Resultado final: **BUILD SUCCESS** a las 14:59:03 -05:00. Surefire: **14 casos descubiertos, 13 ejecutados y aprobados, 1 omitido, 0 fallos, 0 errores**.

| Suite | Aprobados | Omitidos | Alcance |
| --- | --- | --- | --- |
| ArranqueSinBaseDatosTest | 5 | 0 | Contexto Spring real, ausencia de DataSource, reloj Bogotá, GET vivo 200, preparación 503, acceso protegido 403 y POST sin CSRF 403 |
| EsquemaRepositoryTest | 5 | 0 | Motor sustituto rechazado, MySQL anterior a 8.0.16 rechazado, versión mínima admitida, catálogo incorrecto y tablas ausentes rechazados; conexiones simuladas |
| ComprobacionBaseDatosTest | 3 | 0 | No listo antes de validar; pérdida de conexión detectada; detalle privado de error no propagado; repositorio simulado |
| MysqlIntegracionTest | 0 | 1 | Requiere LA_MESA_MYSQL_IT=true y MySQL de pruebas con el original instalado |

La prueba de servicio con repositorio simulado no demuestra una conexión real, aunque ejercite el mensaje de éxito del servicio. Los reportes XML/texto originales están en `target/surefire-reports/`; el log final está en `tmp/build-wrapper.log`.

JAR ejecutable generado: `target/la-mesa-0.1.0-SNAPSHOT.jar`, 33.765.217 bytes. No se entrega un instalador MySQL ni una base embebida.

## Arranque HTTP real

Se arrancó el JAR final con `sin-bd` y puerto local disponible, se hicieron peticiones HTTP reales y se detuvo el proceso creado para la prueba. Resultado:

| Petición | Respuesta observada |
| --- | --- |
| GET /estado/vivo | 200 |
| GET /estado/listo | 503 |
| GET /admin/usuarios | 403 |
| POST /estado/vivo sin token CSRF | 403 |

Evidencia: `tmp/evidencia-http.json` y `tmp/arranque-http-final.log`. Esta es una prueba de infraestructura; no hay pantalla pública ni flujo de reservas ejecutado.

Además se arrancó el JAR con perfil `mysql` quitando las tres variables DB_* solo del entorno de ese proceso de prueba: terminó con código 1, como se esperaba. Evidencia: `tmp/arranque-sin-credenciales.log`. Esto prueba rechazo de configuración ausente, no conectividad a un servidor.

El resumen persistente, las suites y las sumas de los artefactos están en `evidencias/etapas-1-2.json`. Al cierre se volvieron a verificar los doce SHA-256 de referencia y la igualdad exacta de la copia SQL con su original; no se detectaron cambios.

## Incidencias de verificación

Una repetición de compilación dentro del entorno restringido no pudo leer una dependencia de la caché. Se repitió con permisos de ejecución adecuados y el Wrapper: compilación y pruebas correctas. No fue un fallo de código que se haya ocultado.

El primer diagnóstico HTTP usó un timeout de dos segundos y falló al generarse por primera vez la sesión segura (el log registró inicialización de SecureRandom de unos 2,4 segundos). La ejecución final usó un puerto efímero disponible y timeout de diez segundos; los cuatro resultados fueron correctos. No se cambió el mecanismo criptográfico para hacer pasar la prueba.

PowerShell bloquea archivos `.ps1` por su política de ejecución. Se verificó sintaxis de `ejecutar-local.ps1`, pero no se ejecutó el flujo interactivo de credenciales ni el script de referencias como archivo. El README incluye comandos directos equivalentes, sin cambiar la política. Las referencias se comprobaron con herramientas de lectura/hashing durante la preparación.

## Pendientes obligatorios

- Instalar el original en una instancia MySQL de pruebas nueva y registrar resultado. Ejecutar el arranque `mysql` y `MysqlIntegracionTest`; cotejar definiciones, tipos y datos, además de nombres de objetos.
- Ejecutar dos transacciones simultáneas creando y modificando reservas de la misma mesa; demostrar una sola reserva activa y manejo de conflicto/deadlock sin duplicados. No basta con mocks ni con el texto de los triggers.
- Ejecutar T1–T11 cuando existan los módulos; todos continúan pendientes: registro, login, reserva, conflicto, modificación, cancelación, recepción, alta de mesa, búsqueda, administración/auditoría y logout.
- Seguridad de IAM: contraseñas incorrectas, cuentas inactivas/bloqueadas, escalamiento, reservas/perfiles/notificaciones ajenos, CSRF en operaciones reales, cambios de permisos efectivos y revocación de sesiones.
- Recuperación: expiración, uso único, intentos, abuso, respuesta neutral, SMTP real o mecanismo local explícito y ausencia de códigos en producción.
- QR: generar y decodificar con ZXing, comprobar código único sin datos personales y acceso al comprobante solo del propietario o personal autorizado.
- Responsive: 320, 390, 480, 768, 1024 y 1440 px; ausencia de desbordamientos, controles de 48×48, contraste, etiquetas, teclado y foco. No hay UI implementada que permita estas pruebas aún.
- Rendimiento RNF-01 <= 3 segundos bajo condiciones documentadas; consistencia y sincronización diaria; funcionamiento de SMTP, sesiones HTTPS y despliegue final.

No se utilizó H2 como sustituto de MySQL. Ninguna de las pruebas pendientes cuenta como aprobada.
