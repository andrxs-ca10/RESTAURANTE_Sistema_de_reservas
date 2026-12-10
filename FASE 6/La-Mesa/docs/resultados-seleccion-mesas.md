# Resultados y selección de mesas — B02 / HU-03

## Alcance disponible

Las pantallas 07 (resultados en lista) y 07B (plano) muestran las mesas reales que devuelve `sp_mesas_disponibles` para los criterios consultados. También permiten que un cliente elija una mesa. Consultar o elegir **no crea, reserva ni bloquea** la mesa: la disponibilidad se vuelve a validar en MySQL al confirmar, que corresponde a B03.

| Elemento | Comportamiento |
|---|---|
| Ruta | `GET /disponibilidad/resultados` (B01, Luis). No hay controlador ni endpoint nuevo. |
| Vista | `disponibilidad/resultados` cuando la consulta termina bien, incluido el resultado vacío. Si hay errores de validación o la base de datos no está disponible (503), se sigue mostrando `disponibilidad/formulario` (pantalla 06). |
| Resumen | Fecha con día de la semana, horario y personas tomados de `criterios`. |
| Cambiar búsqueda | Bloque desplegable con el formulario precargado que envía a la misma ruta. Los criterios se conservan, y si hay errores vuelven a la pantalla 06 con los valores escritos. En el estado vacío aparece abierto. |
| Actualizar resultados | Enlace que repite la misma consulta, para ver cambios de disponibilidad. |
| Lista (07) | Una tarjeta por mesa: número, ubicación, capacidad y una ilustración decorativa (redonda hasta 4 personas, rectangular desde 5). |
| Plano (07B) | Las mismas opciones agrupadas en zonas según la `ubicacion` real. No hay coordenadas inventadas ni se guarda nada. Solo se muestran mesas disponibles; mostrar también las no disponibles queda como mejora coordinada aparte, porque requiere otra consulta en el servicio de B01. |
| Estado vacío (V11) | «No hay mesas disponibles…», con el bloque de cambiar búsqueda abierto y un enlace a una nueva búsqueda. |

La referencia visual son los marcos de escritorio `07_Resultados` y `07B_Plano_Mesas` de Figma (consultados en solo lectura el 09/12/2026) y el PDF corregido de Fase 5, §7.07, V10 y V11. La barra de navegación del diseño (Inicio, Disponibilidad, notificaciones…) no se replica, porque `fragments/iam.html` es compartido. No se modificaron `la-mesa.css`, `fragments/iam.html`, `IamConfig` ni el SQL. `disponibilidad.css` se reutiliza para los pasos sin editarse.

## Selección y accesibilidad

- Un único grupo de radios nativos `name="idMesa"` (`value` = `idMesa`) en un `fieldset` con `legend`. Tab entra al grupo, las flechas cambian la mesa y Espacio selecciona. El radio cubre toda la tarjeta, con nombre accesible por `aria-labelledby` (mesa, ubicación y capacidad) y contorno de foco visible en la tarjeta.
- `resultados.js` es una mejora progresiva:
  - muestra el selector Lista/Plano (botones con `aria-pressed`);
  - reorganiza las mismas opciones en zonas sin duplicarlas;
  - actualiza el panel «Mesa seleccionada», que anuncia el cambio con `aria-live`.

  Sin JavaScript se ve la lista y los radios funcionan.
- No se usa `localStorage`, cookies ni peticiones adicionales. El navegador puede restaurar la selección al volver atrás; el panel la refleja sin presentarla como reserva.
- Es compatible con la CSP existente: sin scripts ni estilos en línea.

## Autorización

La ruta conserva la protección de B01: rol CLIENTE, RECEPCIONISTA o ADMINISTRADOR más `CONSULTAR_DISPONIBILIDAD`, tanto en el matcher como en el servicio. Solo cuando `puedeReservar` es verdadero (cliente con `GESTIONAR_RESERVAS_PROPIAS`) se muestran los radios y el panel. Recepción y administración ven los resultados como información. `puedeReservar` es una ayuda de presentación: no autoriza ninguna escritura.

## Integración con B03 (pantalla 08), aplicada en B13

El panel de selección incluye ahora `form#form-continuar` (GET `/cliente/reservas/nueva`) con los cuatro criterios ocultos. Los radios pertenecen a ese formulario mediante el atributo `form` y son `required`, de modo que sin JavaScript el navegador exige una mesa. El botón dice «Continuar con la mesa seleccionada» y el JS lo cambia a «Continuar con Mesa N». Recepción y administración siguen sin formulario. La definición original del contrato (§6) era:

    GET /cliente/reservas/nueva?fecha=…&horaInicio=…&horaFin=…&personas=…&idMesa=…

Los cuatro criterios ya están en el formulario precargado y el `idMesa` lo aporta el radio elegido. La integración consiste en envolver el grupo en un formulario GET hacia esa ruta con los criterios como campos ocultos y añadir «Continuar con Mesa N». B03 debe volver a validar todo en el servidor; la selección no garantiza disponibilidad.

## Cambio coordinado en B01

Con autorización de Daniela, y pendiente de comunicarlo a Luis en el PR:

- `DisponibilidadController.consultar` devuelve `disponibilidad/resultados` cuando la consulta termina bien.
- La ayuda `consultar()` de `DisponibilidadMysqlTest` espera esa vista.

No cambian el modelo, la ruta, el servicio ni la seguridad. El bloque «Consulta completada» de `formulario.html` queda sin uso; Luis decide si lo retira.

## Pruebas

`ResultadosDisponibilidadMysqlTest` (MySQL 3326 mediante `scripts/probar.ps1`, 13 casos) cubre:

- criterios y mesas reales con radio y nombre accesible;
- ausencia de enlaces o envíos a rutas inexistentes;
- criterios conservados en cambiar búsqueda y en actualizar;
- estado vacío, y singular con capacidad real;
- errores de validación y 503 en la pantalla 06 sin resultados;
- cambio de disponibilidad reflejado al actualizar;
- recepción y administración sin controles de selección;
- acceso anónimo y sin permiso;
- escape de la ubicación;
- parámetros `idMesa`/`idCliente` ignorados, sin escrituras en reservas ni en el estado de las mesas.

Resultado del 09/12/2026 en `hu-03_resultados-seleccion-mesas`: 131 pruebas, 0 fallos, 0 errores y 0 omitidas (118 previas, con el ajuste del test de B01, más 13 de B02).

## Verificación en navegador

Guion propio fuera de Git, con Playwright 1.62.1, Chrome y el backend IT en 18082. Datos reales de la base de integración, con consulta a 7 días.

Se revisaron lista, plano y vacío en 320, 390, 480, 768, 1024 y 1440 px, más la vista de recepción en 320 y 1440. Criterios:

- sin desbordamiento horizontal;
- controles visibles con al menos 48 px de alto;
- un solo `h1`;
- campos con nombre accesible;
- sin errores de JavaScript.

También se comprobaron:

- el flujo real 06 → 07;
- Espacio y flechas, con actualización del panel;
- contorno de foco;
- `aria-pressed` y conservación de la selección al cambiar de vista;
- zonas iguales a las ubicaciones reales;
- cambiar búsqueda y actualizar;
- funcionamiento sin JavaScript;
- recepción sin selección.

Límites: no es una auditoría completa de accesibilidad ni de lector de pantalla. En pantallas de menos de 1024 px, el panel de selección aparece después de las mesas; la tarjeta elegida muestra «Seleccionada». Las capturas no se versionan.
