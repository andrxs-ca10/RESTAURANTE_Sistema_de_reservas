# Entrega integrada — validación definitiva del 10/12/2026

[Registro sanitizado de pruebas, Docker y recorrido](evidencias/validacion-definitiva.json).

## Cierre técnico tras la integración del PR #25

El 10/12/2026 se actualizó dev por fast-forward a `8357b9880459729b8ad858a628b20cc0dec943eb`. Su árbol completo coincide con `958a14c416b2aa07829139c5a5d71d25386bfdcb`, versión de las **365 pruebas aprobadas y 37 HTTP**. Se conservaron los commits y evidencias de todos los módulos integrados, incluidos B14 y B17 de Laura. Los 205 archivos fuente coinciden con sus hashes registrados; no cambió código, instalación ni scripts respecto al entorno probado, por lo que **no se repitió la regresión**.

Se registra el **cierre técnico de B04** de concurrencia e integridad con B07/B11 y el **cierre técnico de B17** de consolidación de pruebas, matriz y documentación. Esto no declara aceptación humana ni finalización formal de su Definition of Done. Permanecen las limitaciones visuales, de accesibilidad, compatibilidad, SMTP y rendimiento descritas más abajo; no hay un defecto bloqueante técnico reproducido pendiente.

Comprobaciones de cierre: misma imagen Docker saludable y usuario no root, readiness 200, Compose válido mediante `config --quiet`, scripts iguales al laboratorio, doce referencias/SQL intactos, diff sin errores y 291 archivos de texto versionados revisados sin patrones de secretos de alta confianza ni `.env` versionado. La comprobación de instalación reutiliza el build/arranque anteriores y revisa instrucciones/configuración; no afirma una instalación nueva en otro equipo. Los datos y contenedores operativos se conservaron.

La autorización de Luis permite publicar esta nota por PR hacia dev y preparar el PR final **dev hacia main, listo para revisión y sin fusionar**. La nota documental debe incorporarse en dev antes de la entrega definitiva; el PR final seguirá automáticamente la rama dev. Main permanece intacta. Quedan revisión por otro integrante, aceptación humana con los límites documentados y entrega académica; no se inventan aprobaciones.

## Versión, alcance y contribuciones

Rama `hu-06_estabilizacion-integracion-final`, integrada por merge con dev `71d9185aba77ed8acc089aecd24d5a71dae71a1a` (PR #22–24). Se conservan el historial, las contribuciones de B14/B17, el manual y las capturas originales. Las correcciones visuales locales se conservaron en un commit previo al merge; no hubo conflictos. La autorización vigente permite commit, push de esta rama y PR borrador hacia dev; excluye modificar main o realizar merge remoto. No atribuye aprobación a otros integrantes.

Las correcciones acotadas de navegación, fuentes locales, contraste, teclado, formularios, selección móvil y presentación del código de reserva se detallan en [aceptación visual](aceptacion-visual-final.md). En esta revisión final no se añadieron ajustes estéticos ni fue necesario corregir nuevos defectos bloqueantes. Se mantiene la corrección puntual B16 por compatibilidad con B02 y todos sus límites de rendimiento.

## Resultados ejecutados y evidencias reutilizadas

| Verificación | Resultado y procedencia |
|---|---|
| Regresión definitiva | `scripts/probar.ps1`, Wrapper `clean verify`, exclusivamente MySQL IT 3326: **365 aprobadas, 0 fallidas, 0 errores, 0 omitidas; BUILD SUCCESS y empaquetado Spring Boot**. Se conservan las 364 anteriores, incluidas las 349 originales; una prueba adicional cubre navegación actual/permisos. |
| B04 con B07 y B11 | **37 casos HTTP** ejecutados de nuevo dentro de la regresión: creación, confirmación, reubicación, modificación/cancelación, conflictos 409, técnicos 503, rollback e integridad. Sin debilitar reglas ni reintentos automáticos. |
| B16 actual | `B16_METRICA operacion=sincronizacion_mesas duracion_ms=16 mesas=592 persistencia=estable; B16_METRICA ruta=disponibilidad secuencial_n=30 secuencial_p95_ms=172 secuencial_max_ms=196 concurrente_n=10 concurrente_p95_ms=546 concurrente_max_ms=546 hikari_max=5 activos_pico=3 esperando_pico=9`. Disponibilidad local, todas las muestras bajo 3000 ms; no es SLA productivo. |
| Docker actual | Build del Dockerfile existente y arranque Linux saludable en loopback 18082, Java 25, usuario `10001:10001`, MySQL IT separado. Sin `.env` ni buzón local en el JAR; driver MySQL presente. |
| Persistencia | Se reutiliza el reinicio ya verificado de MySQL/app IT, con reservas, notificaciones, mesa y cuenta sintéticas conservadas; no se repite ni se reinicializa ningún volumen. |
| Recorrido breve actual | Visitante: inicio/login y protección de rutas; cliente: portal/historial/notificaciones; recepción: panel/mesas/búsqueda; administración: usuarios/permisos/auditoría; salida y separación de acceso. Solo laboratorio, sin nuevas reservas ni cambios operativos. No sustituye los T1–T11 completos documentados anteriormente. |
| Visual/accesible reutilizada | **132 medidas** (22 estados × 6 anchos), teclado, foco, contraste calculado y recursos públicos de la revisión visual local; las **114 medidas** anteriores son históricas, no casos adicionales. B17 de Laura aporta **66 medidas** y T1–T6/T11 de cliente; no se suman como medidas únicas ni se atribuyen a esta ejecución. |
| Referencias y protección | Doce referencias y copia SQL intactas; diff e índice revisados, `git diff --check` y búsqueda de secretos sin hallazgos en el alcance. Fuentes de aplicación iguales byte a byte al laboratorio probado. Datos y contenedores operativos contrastados contra una línea base nueva posterior a B14, sin cambios. |

## B14 y documentación B17 de Laura

Se revisaron los commits incorporados y [verificación SMTP](verificacion-smtp.md): Gmail aceptó notificación y recuperación, con recepción en bandeja confirmada por el titular. Se documentan los intentos rechazados, el fallo controlado, ausencia de reintentos y conservación de las filas de prueba. No se copiaron credenciales ni se reenviaron mensajes; tampoco se leyeron códigos de recuperación. La recepción corresponde a esa evidencia aportada, no a una nueva observación independiente de este integrador. Los identificadores allí citados no están presentes en la copia operativa local consultada; no se altera esa copia para reproducirlos.

No se mantiene B14 como módulo ausente: RF06/RF20 tienen evidencia externa aportada. ENVIADA significa aceptación SMTP; la app no demuestra lectura, entrega a todos los proveedores ni exactamente una vez. Gmail personal conserva límites de cuota, spam y remitente. La regresión y el navegador IT fuerzan correo local y credenciales SMTP vacías solo en sus procesos.

Se incorporan sin sustituir autoría [validación UI B17](b17-validacion-ui.md), [manual](manual-usuario.md) y ocho capturas ficticias. La observación sobre espaciado de códigos ya está corregida por la revisión visual local. El margen de enlaces administrativos es una diferencia estética menor y queda sin cambios, conforme al alcance final.

## Matriz vigente y límites de aceptación

La matriz de doce HU/veinte RF y T1–T11 en [cierre B04/B17](cierre-b04-b17.md) conserva su cobertura funcional. La auditoría original de fases 1–5 no se repite; las 17 pantallas principales y variantes tienen rutas reales y evidencia referenciada. B07/B11 ya no son dependencias pendientes de pruebas HTTP de B04; B14 ya no está pendiente de evidencia externa. Se conserva arquitectura MVC/JDBC, permisos, CSRF, propiedad, SQL, historial y transacciones de los autores originales.

Pendientes imprescindibles de aceptación: revisión del último PR por otro integrante, conformidad humana de la presentación/variantes y entrega académica. **No se declara B04 ni B17 formalmente terminadas por estos resultados locales.** No hay defecto bloqueante nuevo reproducido en las verificaciones ejecutadas.

Accesibilidad: sin prueba con lector de pantalla real, usuarios reales ni certificación WCAG; contraste calculado y controles de teclado no cubren todos los estados o imágenes. Figma público solo se inspeccionó en los nodos descritos; el resto usa PDF y evidencia B15, sin afirmar equivalencia exhaustiva píxel a píxel. Se conservan desviaciones intencionales de 48 px, detalle propio en lugar de modal y plano agrupado real.

Compatibilidad: ejecución Windows/PowerShell y contenedor Linux comprobadas, incluida la corrección CRLF previa. Navegador Chromium del entorno; Firefox, Safari, dispositivos físicos y un anfitrión Linux nativo no se probaron. Readiness local no demuestra disponibilidad productiva ni carga sostenida. Esas limitaciones se entregan explícitas, sin inventar aprobaciones.
