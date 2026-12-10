# B07 — Panel y acciones de recepción

## Alcance implementado

La rama `hu-05_panel-reservas-dia` agrega el panel de reservas bajo `GET /recepcion/reservas`, el detalle bajo `GET /recepcion/reservas/{id}/detalle` y los POST para confirmar y reubicar. El listado filtra por fecha y por reserva pendiente, confirmada o cancelada; ordena por hora; muestra conteos del día completo que no cambian al aplicar un filtro; y expone nombre y teléfono únicamente al personal que supera la autorización de recepción existente.

La página identifica el estado real leído de MySQL. Confirmar y reubicar son transacciones de servicio; el servicio bloquea la fila de reserva antes de validar el estado. Reubicar actualiza exclusivamente `id_mesa`; los triggers y `sp_validar_reserva` siguen validando estado, capacidad, servicio y cruces. Los errores de persistencia se traducen por el manejo existente a una respuesta genérica 503 y no se presentan como éxito. Los POST usan CSRF y PRG.

La vista de recepción implementa de forma provisional la distribución descrita por la referencia corregida de Fase 5, pantalla 12 (páginas 28–29): tabla en escritorio y tarjetas semánticas en tablet/móvil. La referencia es un prototipo documental; no se ha comprobado Figma ni se afirma equivalencia con un diseño oficial vigente.

## Autorización y privacidad

- La ruta se conserva dentro del matcher `/recepcion/**` ya existente, que exige rol de recepción o administración y `VER_PANEL_RESERVAS`.
- `RecepcionService` repite ese control para lectura y exige además `GESTIONAR_RESERVAS_TODAS` en confirmar/reubicar.
- Las vistas no sustituyen la autorización del servidor. Formularios limitan los campos enlazados.
- La proyección incluye nombre y teléfono porque HU-05 y la pantalla 12 de referencia los requieren para recepción; no incluye correo, hash ni datos de sesión.
- `IamConfig`, `PortalController` y otros componentes compartidos no se modificaron.

## Pruebas

`RecepcionMysqlTest` utiliza el perfil MySQL y exige `LA_MESA_MYSQL_IT=true` y `DB_URL` local en puerto 3326. Sus 15 casos cubren el orden por hora, filtros y conteos completos, datos de recepción, confirmación, idempotencia de confirmación, reubicación, rechazo MySQL por capacidad o cruce, reserva cancelada, rango de identificadores, rol/permisos y CSRF. Los fixtures se ejecutan en transacción y no cambian el SQL académico.

Ejecución completada con `scripts/probar.ps1`, Maven Wrapper 3.9.11, Java 25.0.5 y MySQL IT aislado en puerto 3326: **143 pruebas, 0 fallas, 0 errores, 0 omitidas; `BUILD SUCCESS`**. Las 15 pruebas B07 también se ejecutaron separadamente contra el mismo MySQL IT: **15 aprobadas, 0 fallas, 0 errores, 0 omitidas**.

Chrome real (headless, Playwright) inició sesión con la cuenta local de recepción y verificó el panel y un detalle con reservas sembradas por el SQL original. A 320, 390, 480, 768, 1024 y 1440 px: no hubo overflow, campos sin etiqueta ni acciones/controles bajo 44 px; se observaron tres formularios POST con token CSRF y cero errores JavaScript. No se enviaron confirmaciones ni reubicaciones desde el navegador; esas mutaciones y sus rechazos sí se probaron por MockMvc contra MySQL real. No se hizo una evaluación manual con lector de pantalla.

Una prueba de navegador detectó overflow del código largo en la ficha a 320 px. Se corrigió el ajuste de línea y se repitieron las seis medidas con resultado satisfactorio. Una prueba HTTP concurrente independiente sigue correspondiendo a la coordinación B04 y no se declara aprobada por las pruebas de esta rama.

## Dependencias y límites

- `PortalController` ya atiende `/recepcion` como portal genérico. Para enlazar el panel desde esa pantalla o convertir `/recepcion` en el panel hace falta coordinar una edición compartida; por eso el panel dispone de una subruta propia y no duplica el handler.
- B04 debe integrar el contrato de concurrencia y traducción de conflictos. En esta implementación, la autoridad final de cruces/capacidad continúa siendo MySQL; las reglas SQL rechazadas producen un error seguro, pero la experiencia específica de conflicto aún requiere la integración B04.
- La rama depende de B03 por la capa de estado y DTO de reserva. La notificación (B12) y el comprobante (B13) siguen fuera de esta rama.
- Sin revisión visual de Figma y prueba manual con usuarios, la conformidad visual y de accesibilidad completa permanece pendiente.

Estado: implementación parcial. La regresión MySQL IT y la verificación responsive de navegador están ejecutadas; siguen pendientes la coordinación de la entrada `/recepcion`, el contrato B04 para concurrencia/traducción de conflictos y la conformidad visual/accesible con Figma y usuarios.
