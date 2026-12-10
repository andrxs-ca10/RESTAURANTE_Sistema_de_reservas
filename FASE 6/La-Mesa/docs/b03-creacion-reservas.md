# B03 — Creación y confirmación de reservas

Implementación local de la rama `hu-04_creacion-reservas`. Este incremento cubre el resumen previo a confirmar y el núcleo transaccional de creación. No representa el cierre completo de HU-04.

## Flujo implementado

- `GET /cliente/reservas/nueva` valida la selección recibida y vuelve a consultar disponibilidad para mostrar solo una mesa disponible en ese instante.
- `POST /cliente/reservas` acepta `idMesa`, fecha, horas y personas. La identidad procede de `AuthService.identidad()`; cualquier campo adicional del formulario queda fuera de la lista de binding.
- `ReservaService.crear` valida fecha e intervalo en zona `America/Bogota`, inserta y lee la proyección dentro de una transacción.
- `ReservaRepository` usa JDBC parametrizado, recupera la clave generada y vuelve a leer el código y estado escritos por MySQL. El `INSERT` omite `codigo_unico` y `estado`; el trigger y `sp_validar_reserva` son la autoridad para código, estado inicial, capacidad, horario, anticipación y conflictos.
- Tras el commit, el POST usa PRG y redirige al endpoint acordado `/cliente/reservas/{id}/comprobante`.

## Referencia visual

La composición de `templates/reservas/nueva.html` sigue la descripción y capturas de la pantalla 08 del PDF corregido de Fase 5 (páginas 20–21): progreso, resumen, aviso de revalidación y acción principal adaptable. Es una implementación HTML/CSS basada en esa referencia; no acredita acceso a Figma ni equivalencia pixel a pixel. Se conserva CSS propio y no se cambia `la-mesa.css` ni `fragments/iam.html`.

## Verificación prevista y estado

- Ejecutado `scripts/probar.ps1` con Temurin Java 25.0.5 y MySQL IT 8.4 en el puerto 3326: **128 pruebas, 0 fallidas, 0 errores, 0 omitidas; BUILD SUCCESS**. Las 10 pruebas `ReservaMysqlTest` cubren vista/selección, permisos, CSRF, binding, identidad, validación, código/estado generados por SQL, capacidad y ausencia de filas cuando la regla SQL rechaza el alta.
- Navegador Chrome sobre el backend IT en 18082: login del cliente de prueba, selección disponible y pantalla renderizada; seis anchos (320, 390, 480, 768, 1024 y 1440 px) sin desbordamiento, foco del enlace de salto verificado, fecha numérica y 0 errores JavaScript. No se envió la creación desde el navegador, para no dejar una reserva de prueba persistente.
- La disponibilidad del GET no evita carreras: la inserción vuelve a validar dentro de MySQL.
- La concurrencia HTTP no se probó en esta rama y el contrato de traducción de errores depende de la coordinación B04; no se copian sus clases.
- El destino de comprobante pertenece a B13 y aún no está en `dev`; la notificación RF-06 corresponde a B12. Por ello el flujo poscreación y HU-04 siguen parciales hasta integrar y probar B12/B13 y el manejo coordinado de conflictos B04.
- `IamConfig.java` y `PortalController` son compartidos y no se modificaron. El matcher existente para `/cliente/**` requiere rol `CLIENTE` y `GESTIONAR_RESERVAS_PROPIAS`; la autorización se vuelve a comprobar en `ReservaService`. La seguridad completa del flujo integrado debe revisarse con el endpoint de B13.
- `EstadoReserva` contiene los cuatro valores exactos del ENUM SQL; Luis debe revisar la coordinación del tipo compartido antes de integrar consumidores.

Para repetir la suite se usa `scripts/probar.ps1`, `JAVA_HOME` en Java 25 y MySQL IT en 3326. La revisión de navegador aquí sí cubrió escritorio, tablet y móvil; la referencia estática por sí sola no se considera evidencia responsive.
