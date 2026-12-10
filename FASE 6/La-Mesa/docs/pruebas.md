# Pruebas — evidencia histórica de etapas 2 y 3

La regresión del incremento local de estabilización ejecutó **310 pruebas, 0 fallidas, 0 errores y 0 omitidas**, incluido el empaquetado, con el procedimiento oficial y MySQL aislado. Sus resultados, intentos previos y límites están en [estabilización de integración](estabilizacion-integracion-final.md). Las 45 pruebas de este documento corresponden a la línea base histórica.

Fecha: 2 de diciembre de 2026, America/Bogota. **45 pruebas Java/MySQL aprobadas, 0 fallidas, 0 errores y 0 omitidas.** No se utilizó H2. La integración antes omitida sí se ejecutó contra MySQL real.

## Ejecución reproducible

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/probar.ps1
```

El script carga configuración privada, inicia la-mesa-mysql-it en 3326, aplica V001 allí y ejecuta Maven Wrapper **clean verify**. La base de desarrollo 3306 no recibe escrituras de las pruebas. Resultado final: BUILD SUCCESS; reporte original en target/surefire-reports, log en tmp/iam-tests-final.log. El JAR está en target/la-mesa-0.1.0-SNAPSHOT.jar; tamaño, driver y SHA-256 en evidencias/etapas-2-3.json.

| Suite | Aprobadas | Fallidas | Errores | Omitidas |
| --- | --- | --- | --- | --- |
| ArranqueSinBaseDatosTest | 5 | 0 | 0 | 0 |
| IamMysqlTest | 23 | 0 | 0 | 0 |
| MysqlIntegracionTest | 1 | 0 | 0 | 0 |
| PoliticaContrasenaTest | 2 | 0 | 0 | 0 |
| ReglasMysqlTest | 6 | 0 | 0 | 0 |
| EsquemaRepositoryTest | 5 | 0 | 0 | 0 |
| ComprobacionBaseDatosTest | 3 | 0 | 0 | 0 |

## Qué se comprobó en MySQL

- Importación original y conexión de la_mesa_app; diez tablas originales más tres auxiliares IAM.
- PK, ocho FK originales con columnas/reglas de actualización/borrado cotejadas, siete UNIQUE, diecisiete CHECK activos, cinco ENUM cotejados, índices, cinco procedimientos, dieciséis triggers y cinco vistas.
- Tres roles, nueve permisos y diecisiete asignaciones originales. No había reservas huérfanas; las nueve reservas de desarrollo persistieron tras reiniciar.
- Unicidad de correo/teléfono/número de mesa; capacidad positiva/suficiente; horario y anticipación; mesas inactivas/mantenimiento; conflictos y contigüidad; código único; modificación/reubicación; cancelación, liberación, historial y transiciones; sincronización y auditoría.
- Dos conexiones de reserva: una confirma y otra se rechaza, sin duplicidad. Dos registros con mismo correo: solo una cuenta se crea.
- El usuario web no puede borrar reservas (1142). Se intentó además el borrado con el instalador, dentro de una transacción sin commit en integración: el trigger original lo rechazó con 1644. No se borraron reservas.

## Qué se comprobó en IAM

Registro CLIENTE con BCrypt y rechazo de rol inyectado; campos inválidos, claves débiles/diferentes, límite de 72 bytes UTF-8 y duplicados. Login por tres roles, contraseña incorrecta, cuenta inactiva, cinco fallos, bloqueo temporal, expiración y reinicio de contador. Acceso anónimo y escalamiento rechazados. Perfil actualizado por identidad autenticada, duplicados de perfil rechazados y datos ajenos preservados. Reserva ajena devuelve 404.

Revocación de permiso y cambio externo de estado invalidan sesiones. Logout con POST/CSRF y rechazo sin token. Recuperación válida, incorrecta, vencida, reutilizada y con límites de solicitudes/códigos; correo equivalente por collation comparte límite. Uso único y cambio real de hash con invalidación de sesión. Auditoría de rol/estado y limpieza de @usuario_actual tras éxito y excepción.

Las pruebas que necesitan commits conservan sus cuentas y reservas exclusivamente en el contenedor de integración identificado. Las restantes escrituras se revierten mediante transacciones de prueba. No son datos operativos simulados del portal.

## Navegador, responsive y accesibilidad parcial

Chrome mediante Playwright completó registro → login → logout → solicitud de recuperación → código incorrecto → código válido → nueva clave → confirmación → login con clave nueva. También se comprobaron los tres roles, páginas 403/404 y POST real sin CSRF, además del checklist y Mostrar/Ocultar.

**45 comprobaciones de vistas/anchos**: inicio, login, registro, solicitud, código, nueva contraseña y confirmación en 320, 390, 480, 768, 1024 y 1440 px (42); más tres entradas de panel por rol. Resultado: sin desbordamientos detectados, campos etiquetados, controles medidos de al menos 48 px en esas vistas y cero errores JavaScript. Se comprobó el enlace de salto mediante Tab. Se guardaron catorce capturas y se inspeccionaron visualmente las representativas Desktop/Mobile y las variantes principales. Se conservan seis en evidencias/ui.

Se calcularon ocho pares de contraste de texto, botones, error, checklist, lateral, bordes y foco, con mínimos 4,5:1 para texto y 3:1 para bordes/foco. Esto **no certifica WCAG 2.1 AA completo**: faltan auditoría exhaustiva de todos los estados, lector de pantalla, interacción táctil real y módulos futuros.

El script de navegador es scripts/pruebas-ui.cjs. Requiere Playwright instalado como herramienta y Chrome; no es backend de la aplicación. En este entorno se usó el módulo ya instalado, sin añadir dependencias al pom. Para repetirlo con el backend de integración:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/iniciar-app.ps1 -Pruebas -EnSegundoPlano
$env:PLAYWRIGHT_MODULE = (Read-Host 'Ruta absoluta al modulo playwright instalado como herramienta externa')
node scripts/pruebas-ui.cjs
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/detener-app.ps1 -Pruebas
```

El entorno de integración debe estar iniciado por probar.ps1. Resultado de navegador persistido dentro de evidencias/etapas-2-3.json; las capturas completas y log intermedio quedan en tmp/ui.

## Incidencias corregidas

- El JAR estaba retenido por dos procesos de comprobaciones previas. Se identificaron y cerraron únicamente esos procesos de La Mesa; los scripts de segundo plano usan ahora el ejecutable real del JDK y un PID comprobado.
- Un test nuevo tenía un error de tipo Runnable/ThrowingCallable; se corrigió antes de ejecutar la suite.
- Ver TRIGGER requería privilegios excesivos para la cuenta web. Se separó la inspección completa con instalador y se preservaron privilegios mínimos.
- Un POST denegado se reenviaba a una página 403 solo GET y terminaba en 405. La prueba HTTP real lo detectó; el handler ahora admite el forward y devuelve 403.
- El buzón local podía leerse antes de terminar su escritura. Se cambió a publicación atómica y se repitieron las pruebas.
- Se corrigieron símbolos CSS y textos afectados por codificación durante la construcción, y se ajustaron centrado Desktop e inicio Mobile contrastando capturas.

La evidencia final corresponde a los resultados después de esas correcciones, no a los intentos fallidos intermedios. Los doce originales y la copia SQL volvieron a comprobarse por SHA-256 e igualdad de bytes.

## Pendientes

SMTP externo no ejecutado; se comprobó el modo local explícito. Figma no accesible: se usó el PDF autorizado, sin certificar fidelidad completa ni tipografía exacta. T1/T2/T11 y recorridos IAM están comprobados; T3–T10 completos de operación de restaurante siguen pendientes de los módulos correspondientes, aunque las reglas SQL y administración IAM ya tienen pruebas reales. Pendientes carga RNF-01 <= 3 segundos, portal cliente completo, recepción, notificaciones/QR y despliegue público.

El informe inicial de trece aprobadas y una omitida se conserva como histórico en pruebas-etapa1-historico.md y evidencias/etapas-1-2.json. No describe el estado actual.
