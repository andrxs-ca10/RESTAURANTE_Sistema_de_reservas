# B08 — Búsqueda de clientes (HU-12)

## Alcance

`GET /recepcion/clientes` busca clientes por un criterio independiente: nombre, teléfono o correo. `GET /recepcion/clientes/{id}/detalle` muestra la proyección mínima autorizada del cliente. La búsqueda usa parámetros JDBC, restringe resultados al rol `CLIENTE` y no selecciona `contrasena_hash`.

El controlador y el servicio requieren rol de recepción o administración y `BUSCAR_CLIENTES`. El servicio valida el tamaño conforme a los campos del esquema y el repositorio ordena las coincidencias por nombre e ID. La salida Thymeleaf utiliza `th:text`.

## Límites y dependencias

`IamConfig` todavía aplica `VER_PANEL_RESERVAS` al prefijo `/recepcion/**`; el acceso B08 requiere coordinar el matcher exacto con Luis. No se cambió `IamConfig.java` ni el portal compartido, por lo que el acceso puede hacerse por ruta directa, sin enlace desde el panel provisional.

La pantalla 14 y su estilo responsive son una implementación provisional propia; no se declaran conformes al diseño oficial de Figma. Falta enlazarla desde el portal compartido, pendiente de coordinación. La consulta no lista reservas; esa información corresponde a las historias de panel/recepción y no se obtiene por `idCliente` de un formulario.

## Pruebas

`BusquedaClienteMysqlTest` (9 casos) comprueba los tres criterios contra MySQL IT, múltiples resultados, resultado vacío, límites, salida sin hash, detalle mínimo y rechazo del rol cliente, del usuario no-cliente y del recepcionista sin `BUSCAR_CLIENTES`. `BusquedaClienteServiceTest` (7 casos) cubre validación, normalización de espacios, límites, resultados inmutables y detalles inválidos/inexistentes.

Verificación ejecutada el 9 de diciembre de 2026: `scripts/probar.ps1` con Temurin Java 25.0.5, Maven Wrapper 3.9.11 y MySQL IT 8.4 aislado en el puerto 3326 terminó `clean verify` con 134 pruebas, 0 fallos, 0 errores y 0 omitidas. Chrome con Playwright 1.62.1 validó búsqueda con resultados (5 coincidencias sintéticas en IT), estado vacío, detalle mínimo y el enlace de salto por teclado. Resultados y detalle pasaron en 320, 390, 480, 768, 1024 y 1440 px, sin desbordamiento horizontal, con controles de al menos 48 px y 0 errores JavaScript; en móvil se verificaron las etiquetas visibles de datos y en escritorio las cinco cabeceras de columna. La prueba fue una ejecución local sobre backend `18082` y base `3326`; no acredita el diseño oficial de Figma ni la autorización exacta de B08 en `IamConfig`.
