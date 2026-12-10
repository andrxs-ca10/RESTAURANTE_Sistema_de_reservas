# Entrega técnica — preparación del incremento integrado

## Estado vigente tras PR #22–24

Ver [validación definitiva](entrega-validacion-definitiva.md): 365 pruebas sin fallos/errores/omisiones, 37 HTTP, Docker y cuatro contextos verificados; correcciones visuales conservadas, B14 externo documentado y B17 de Laura incorporados. La revisión humana y los límites de accesibilidad/compatibilidad permanecen explícitos. Las notas inferiores describen revisiones anteriores y no sustituyen este estado.


Estado: preparación local, no publicación ni cierre de B17. Consultar [evidencia de estabilización](estabilizacion-integracion-final.md) y [auditoría de fases 1–5](auditoria-cumplimiento-fases-1-5.md) antes de presentar el proyecto como completo.

Después del PR #21, el estado vigente es [cierre B04/B17](cierre-b04-b17.md). La matriz HTTP cruzada y el recorrido integrado se verifican en esa revisión; la entrega externa B14, aceptación visual/accesible y revisión humana siguen pendientes. Los comandos de esta guía se conservan.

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

## Incorporaciones remotas y pendientes de entrega

Antes de publicar se incorporó por merge `origin/dev` en `cd89ddfb5add98b7de2adf1e6cc42b4c8885f58e`: B11 (modificar/cancelar), B12 (notificaciones) y B13 (comprobante/QR) conservan historia y autoría originales. No se reimplementaron. La creación ya redirige al comprobante propio y los enlaces de selección usan el contrato remoto `form-continuar`. Consultar las guías `gestion-reservas.md`, `notificaciones-reserva.md` y `comprobante-qr.md` de sus contribuyentes.

Las nuevas suites se incluyen en la regresión oficial del árbol reconciliado, documentada en [estabilización](estabilizacion-integracion-final.md). Las verificaciones SMTP de laboratorio no acreditan entrega externa: B14 sigue pendiente. LOCAL conserva PENDIENTE; un resultado indeterminado no se reenvía automáticamente, según el contrato original del módulo.

La aceptación final requiere completar la matriz de carreras HTTP cruzadas con B11 y recepción, recorrer T3/T5/T6 sobre la versión integrada, revisar las 17 pantallas y variantes con sus propietarios, completar accesibilidad y la revisión humana. B04/HU-06 y B17 permanecen parciales. El recorrido de navegador previo no se presenta como prueba de los módulos recién incorporados.

La autorización posterior permite commit, push de esta rama y PR borrador a dev. No permite merge remoto, push directo a dev ni modificación de main. La documentación histórica se conserva diferenciada de este estado actualizado.
