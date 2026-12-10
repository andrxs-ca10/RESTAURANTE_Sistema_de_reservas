# Entrega técnica — preparación del incremento integrado

Estado: preparación local, no publicación ni cierre de B17. Consultar [evidencia de estabilización](estabilizacion-integracion-final.md) y [auditoría de fases 1–5](auditoria-cumplimiento-fases-1-5.md) antes de presentar el proyecto como completo.

## Plataforma y configuración

Se mantienen Java 25, Spring Boot 4.2.0, Maven Wrapper 3.9.11, MVC/Thymeleaf, Spring Security/IAM existente, JDBC y MySQL 8.4. No hay H2, ORM, servicios alternativos de reserva, nuevas migraciones ni cambios al SQL académico. Zona: America/Bogota; intervalos del mismo día [inicio,fin), con contiguos compatibles.

La aplicación sigue en `FASE 6/La-Mesa`. Cada entorno requiere su configuración privada válida. No copiar credenciales operativas al laboratorio, regenerar claves sobre un volumen existente ni pedir el `.env` de otro integrante. Si el clon no tiene configuración y existen contenedores del entorno original, conservarlos y preparar un laboratorio independiente, como en esta sesión.

Los comandos oficiales están en README, `docs/docker.md` y `docs/pruebas.md`:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/probar.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verificar-referencias.ps1
```

`probar.ps1` activa MySQL IT en 3326, aplica únicamente V001 allí y ejecuta Wrapper `clean verify`. No usar 3306 operativo para fixtures. No ejecutar suites en paralelo sobre la secuencia global ni `clean` mientras el JAR de esa misma carpeta esté retenido por otro proceso. No usar `down -v`, prune, reinicializaciones o borrados para preparar pruebas.

Para ejecutar la aplicación con configuración propia válida, usar `scripts/iniciar-app.ps1` o el Compose oficial conforme al README. Para navegador IT, el procedimiento existente es `scripts/iniciar-app.ps1 -Pruebas -EnSegundoPlano`, puerto 18082; no iniciar otra instancia si ya está ocupado. Si se usa una app Docker IT dedicada como en esta revisión, mantener nombre, puerto, red y credenciales separados del operativo.

`.gitattributes` fija LF en scripts Linux para que un checkout Windows no rompa el inicializador montado en MySQL. El Dockerfile conserva su normalización local del Wrapper. Nunca normalizar el SQL original o las fuentes académicas para corregir un problema de shell.

## Recorrido funcional disponible

- Cliente: registro/login → portal → disponibilidad → resultados lista/plano → selección → revisión B03 → POST con CSRF → detalle propio e historial. La selección no es una reserva ni garantiza disponibilidad final.
- Recepción: login → panel real `/recepcion` → fecha/filtro → detalle → confirmar o reubicar con los permisos exigidos. Gestión de mesas y búsqueda se enlazan según permiso, también en móvil.
- Administración: login → usuarios/permisos/auditoría existentes; cambios conservan responsable, fecha e invalidación/revalidación de sesiones. No se concede acceso a todos los módulos por ser administrador.
- Cuentas con permisos limitados: la entrada elige una función autorizada; enlaces ocultos no reemplazan filtros ni controles de servicio. El acceso directo sin permiso sigue rechazado.

HTTP: validación de formularios mediante BindingResult; reglas/conflictos 409 seguros; infraestructura o error técnico no clasificado 503; recurso propio ajeno/inexistente 404; falta de rol/permiso o CSRF 403; acceso sin sesión conforme al login. No se muestran SQL, stack traces ni causas del proveedor. No hay reintentos automáticos ante una escritura o commit de resultado desconocido.

## Componentes que aún impiden la entrega completa

B11 debe aportar modificación/cancelación propias y sus verificaciones de identidad, estados terminales, liberación de horario y concurrencia. B12/B13/B14 deben aportar notificación transaccional y posterior al commit, bandeja, comprobante/QR propio y evidencia de entrega externa. No se sustituyen por controles provisionales ni se marcan aprobados porque exista una tabla o librería.

Hasta B13, crear redirige temporalmente al detalle propio existente; este ajuste debe reconciliarse con el comprobante real. La función de correo local no acredita SMTP externo. La recuperación de acceso existente conserva su comportamiento y su evidencia separada.

La aceptación final requiere integrar esos incrementos con revisión humana, repetir regresión y carreras B04 contra B11, completar T3/T5/T6, validar las variantes visuales/accesibles pendientes y revisar la entrega con el equipo. B04/HU-06 y B17 permanecen parciales. No se altera main ni se publica esta rama sin autorización posterior de Luis.
